package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * Every part an app may replace is brought on screen in the ready-made picker, on
 * a phone and in the wide layout: as it is, replaced, and wrapped.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerReplacedPartsTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private var shown by mutableStateOf<Shown?>(null)

    private val commands = mutableListOf<String>()

    @Test
    public fun everyPartHasItsOwnBuilder() {
        assertEquals(
            SeatLayerPickerPart.entries.map(SeatLayerPickerPart::property).toSet(),
            SeatLayerPickerBuilders::class.java.declaredFields
                .filter { it.type == Function4::class.java }
                .map { it.name }
                .toSet(),
        )
        SeatLayerPickerPart.entries.forEach { part ->
            val own: SeatLayerPickerPartBuilder = { _, _ -> }
            val builders = only(part, own)
            SeatLayerPickerPart.entries.forEach { other ->
                assertSame("$part for $other", own.takeIf { other == part }, builders[other])
            }
        }
    }

    @Test
    public fun aPhoneDrawsEveryPartOfTheAppsOwn() {
        everyPart(wide = false)
    }

    @Test
    public fun aTabletDrawsEveryPartOfTheAppsOwn() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        everyPart(wide = true)
    }

    @Test
    public fun aPhoneAsksForNoPartThatHasNothingToShow() {
        assertEquals(ALWAYS_ASKED, askedWithNothingToShow())
    }

    @Test
    public fun aTabletAsksForNoPartThatHasNothingToShow() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        assertEquals(ALWAYS_ASKED, askedWithNothingToShow())
    }

    @Test
    public fun onAPhoneTheWrappedButtonOpensTheBestSeatsFormAndTheCheckout() {
        val words = SeatLayerPickerStrings.localized("en-US")
        pressTheWrappedButton(PickerEvidenceScenario.Overview, words.findBestSeatsCta)
        composeRule.onNodeWithText(words.findSeatsTogether).assertIsDisplayed()
        assertEquals(0, commands.count { it == CHECKOUT })

        pressTheWrappedButton(PickerEvidenceScenario.Cart, words.continueToCheckout)
        assertEquals(1, commands.count { it == CHECKOUT })
    }

    @Test
    public fun onATabletTheWrappedButtonOpensTheCheckout() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        pressTheWrappedButton(
            PickerEvidenceScenario.Cart,
            SeatLayerPickerStrings.localized("en-US").continueToCheckout,
        )
        assertEquals(1, commands.count { it == CHECKOUT })
    }

    private fun everyPart(wide: Boolean) {
        val faults = SeatLayerPickerPart.entries.flatMap { part ->
            val moment = momentOf(part, wide)
            val faults = if (moment != null) {
                faultsOf(part, moment)
            } else {
                strayOf(part, requireNotNull(momentOf(part, !wide)))
            }
            faults.map { "$part: $it" }
        }
        assertEquals("", faults.joinToString("\n"))
    }

    private fun faultsOf(part: SeatLayerPickerPart, moment: PartMoment): List<String> = buildList {
        show(moment, SeatLayerPickerBuilders())
        val place = onScreen(moment.readyMade)
        if (place == null) add("the ready-made one is not on screen")

        show(moment, only(part) { _, _ -> Text("The app's own", Modifier.testTag(OWN)) })
        if (onScreen(hasTestTag(OWN)) == null) add("the app's own is not on screen")
        if (onScreen(moment.readyMade) != null) add("the ready-made one stands beside the app's own")

        if (part == SeatLayerPickerPart.Map) return@buildList
        show(moment, only(part) { _, readyMade -> Box(Modifier.testTag(OWN)) { readyMade() } })
        val wrapped = onScreen(moment.readyMade)
        if (wrapped != place) add("wrapped it stands at $wrapped, and was at $place")
    }

    /** A part of the other layout, whose builder this one never asks. */
    private fun strayOf(part: SeatLayerPickerPart, elsewhere: PartMoment): List<String> = buildList {
        show(elsewhere, only(part) { _, _ -> Text("The app's own", Modifier.testTag(OWN)) })
        if (onScreen(hasTestTag(OWN)) != null) add("it stands in a layout that has no such part")
    }

    private fun show(moment: PartMoment, builders: SeatLayerPickerBuilders) {
        val scope = moment.scope()
        show(Shown(scope, moment.scenario, builders))
        moment.then?.let {
            it(scope)
            stand()
        }
    }

    private fun show(next: Shown) {
        if (shown == null) composeRule.setContent {
            shown?.let { key(it) { WholePicker(it.scope, it.scenario, builders = it.builders) } }
        }
        composeRule.runOnUiThread { shown = next }
        stand()
    }

    /** The parts of a picker at rest whose builders are called and whose ready-made ones draw nothing. */
    private fun askedWithNothingToShow(): Set<SeatLayerPickerPart> {
        val asked = mutableSetOf<SeatLayerPickerPart>()
        val sizes = mutableMapOf<SeatLayerPickerPart, IntSize>()
        val listening: SeatLayerPickerPartBuilder = { context, readyMade ->
            asked += context.part
            Box(Modifier.onSizeChanged { sizes[context.part] = it }) { readyMade() }
        }
        val scenario = PickerEvidenceScenario.Overview
        // The still picture stands where a test has no map of its own.
        show(Shown(evidence(scenario), scenario, all(listening).copy(map = null)))
        assertTrue("$asked", SeatLayerPickerPart.CheckoutBar in asked)
        return asked.filterTo(mutableSetOf()) { sizes[it] == null || sizes[it] == IntSize.Zero }
    }

    /** Presses [words] in a checkout bar that the app has wrapped. */
    private fun pressTheWrappedButton(scenario: PickerEvidenceScenario, words: String) {
        val wrapper: SeatLayerPickerPartBuilder = { _, readyMade ->
            Column(Modifier.testTag(OWN)) {
                Text("The app's own line")
                readyMade()
            }
        }
        show(Shown(evidence(scenario), scenario, only(SeatLayerPickerPart.CheckoutBar, wrapper)))
        composeRule.onNode(hasText(words) and hasAnyAncestor(hasTestTag(OWN))).performClick()
        stand()
    }

    private fun evidence(scenario: PickerEvidenceScenario): SeatLayerPickerScope = pickerEvidenceScope(
        scenario = scenario,
        themeMode = SeatLayerPickerThemeMode.Light,
        onCommand = { commands += it },
    )

    /** The still picker is in place by now, and a short clock keeps the many turns quick. */
    private fun stand() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
    }

    /** Where the first node that [matcher] knows can be seen, or null. */
    private fun onScreen(matcher: SemanticsMatcher): Rect? =
        composeRule.onAllNodes(matcher, useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .map(SemanticsNode::boundsInRoot)
            .firstOrNull { it.width > 0f && it.height > 0f }

    private class Shown(
        val scope: SeatLayerPickerScope,
        val scenario: PickerEvidenceScenario,
        val builders: SeatLayerPickerBuilders,
    )

    private companion object {
        const val OWN = "app-own"
        const val CHECKOUT = "picker.continue"

        /** The parts that find out themselves if there is something to show, as documented. */
        val ALWAYS_ASKED = setOf(
            SeatLayerPickerPart.GeneralAdmissionPrompt,
            SeatLayerPickerPart.TablePrompt,
            SeatLayerPickerPart.Venue3D,
            SeatLayerPickerPart.SeatViewChrome,
            SeatLayerPickerPart.HoldCountdown,
        )
    }
}

/** The name of the builder of this part. */
private val SeatLayerPickerPart.property: String get() = name.replaceFirstChar(Char::lowercase)

/** Builders with [builder] for every part. */
private fun all(builder: SeatLayerPickerPartBuilder): SeatLayerPickerBuilders =
    SeatLayerPickerBuilders().also { builders ->
        SeatLayerPickerPart.entries.forEach { builders.put(it, builder) }
    }

/** Builders with one for [part] and no other. */
internal fun only(
    part: SeatLayerPickerPart,
    builder: SeatLayerPickerPartBuilder,
): SeatLayerPickerBuilders = SeatLayerPickerBuilders().also { it.put(part, builder) }

private fun SeatLayerPickerBuilders.put(
    part: SeatLayerPickerPart,
    builder: SeatLayerPickerPartBuilder,
) = javaClass.getDeclaredField(part.property).run {
    isAccessible = true
    set(this@put, builder)
}
