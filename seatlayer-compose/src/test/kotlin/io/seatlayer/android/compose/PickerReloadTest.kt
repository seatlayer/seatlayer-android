package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** One request to load the map again is one load, from every part that can ask for it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerReloadTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    private val loads = mutableListOf<Any>()

    /** What the page was asked since the last press. */
    private val commands = mutableListOf<String>()

    @Test
    public fun theMapLoadsOnceItHasAPageAndOnceForEachRequest() {
        val scope = scope(PickerEvidenceScenario.Overview)
        var page by mutableStateOf<String?>(null)
        composeRule.setContent { InScope(scope) { Loads(page) } }
        composeRule.settle()
        scope.controller.retry()
        composeRule.settle()
        assertEquals("nothing to load yet", emptyList<Any>(), loads)

        page = "first"
        composeRule.settle()
        assertEquals(listOf("first"), loads)

        repeat(2) {
            scope.controller.retry()
            composeRule.settle()
        }
        assertEquals(listOf("first", "first", "first"), loads)

        page = "second"
        composeRule.settle()
        assertEquals(listOf("first", "first", "first", "second"), loads)
    }

    @Test
    public fun anotherKeyLoadsThePageAgain() {
        val scope = scope(PickerEvidenceScenario.Overview)
        var reloadKey by mutableIntStateOf(0)
        composeRule.setContent { InScope(scope) { Loads(PAGE, reloadKey) } }
        composeRule.settle()
        reloadKey += 1
        composeRule.settle()
        assertEquals(2, loads.size)
    }

    /** Without a size the map listens and opens no page. */
    @Test
    public fun theMapForALayoutOfTheAppHearsTheRequest() {
        val scope = scope(PickerEvidenceScenario.Overview)
        var known by mutableStateOf(true)
        composeRule.setContent {
            InScope(scope) {
                if (known) {
                    SeatLayerPickerMap(Modifier.size(0.dp))
                } else {
                    SeatLayerPickerMap(showVenueWhileLoading = true, Modifier.size(0.dp))
                }
            }
        }
        composeRule.settle()
        assertEquals(1, scope.stateHolder.reloadListeners())

        known = false
        composeRule.settle()
        assertEquals(1, scope.stateHolder.reloadListeners())
    }

    /** As an app does whose `SeatLayerPickerMap` did not hear the request itself. */
    @Test
    public fun aRequestThatTheAppAnswersWithAnotherKeyIsStillOneLoad() {
        val scope = scope(PickerEvidenceScenario.Overview)
        composeRule.setContent {
            InScope(scope) {
                var reloadKey by remember { mutableIntStateOf(0) }
                LaunchedEffect(Unit) {
                    scope.stateHolder.reloadRequests.collect { reloadKey += 1 }
                }
                Loads(PAGE, reloadKey)
            }
        }
        composeRule.settle()
        assertEquals(1, loads.size)
        repeat(3) { press ->
            scope.controller.retry()
            composeRule.settle()
            assertEquals("after ${press + 1}", 2 + press, loads.size)
        }
    }

    @Test
    public fun onAPhoneTheErrorViewLoadsTheMapAgain() {
        theErrorViewLoadsTheMapAgain()
    }

    @Test
    public fun onATabletTheErrorViewLoadsTheMapAgain() {
        wide()
        theErrorViewLoadsTheMapAgain()
    }

    @Test
    public fun onAPhoneAnErrorViewOfTheAppLoadsTheMapAgain() {
        anErrorViewOfTheAppLoadsTheMapAgain()
    }

    @Test
    public fun onATabletAnErrorViewOfTheAppLoadsTheMapAgain() {
        wide()
        anErrorViewOfTheAppLoadsTheMapAgain()
    }

    @Test
    public fun onAPhoneThePausedPanelLoadsTheMapAgain() {
        thePausedPanelLoadsTheMapAgain()
    }

    @Test
    public fun onATabletThePausedPanelLoadsTheMapAgain() {
        wide()
        thePausedPanelLoadsTheMapAgain()
    }

    @Test
    public fun accessThatCouldNotBeRefreshedLoadsTheMapAgain() {
        press(strings.accessRefresh, accessGone { throw refusal() })
        assertEquals(1, commands.count { it == REFRESH })
        assertEquals("the first load, and one for the press", 2, loads.size)
    }

    @Test
    public fun accessThatIsStillRefusedLoadsTheMapAgain() {
        press(strings.accessRefresh, accessGone { refreshed(false) })
        assertEquals("the first load, and one for the press", 2, loads.size)
    }

    @Test
    public fun accessThatWasRefreshedInPlaceKeepsTheMap() {
        press(strings.accessRefresh, accessGone { refreshed(true) })
        assertEquals(1, commands.count { it == REFRESH })
        assertEquals(1, loads.size)
    }

    @Test
    public fun anAppThatRecoversAccessItselfKeepsItsMap() {
        val callbacks = SeatLayerPickerCallbacks(onAccessUnavailable = { })
        press(strings.accessRefresh, accessGone(callbacks) { throw refusal() })
        assertEquals(1, loads.size)
    }

    @Test
    public fun anotherBuilderKeepsTheMap() {
        val scope = scope(PickerEvidenceScenario.Overview)
        var builders by mutableStateOf(ownMap)
        composeRule.setContent {
            WholePicker(scope, PickerEvidenceScenario.Overview, builders = builders)
        }
        composeRule.settle()
        builders = ownMap.copy(header = { _, _ -> Text("The app's own header") })
        composeRule.settle()
        composeRule.onNodeWithText("The app's own header").assertExists()
        assertEquals(1, loads.size)
    }

    private fun theErrorViewLoadsTheMapAgain() {
        press(strings.retry, scope(PickerEvidenceScenario.Error), PickerEvidenceScenario.Error)
        assertEquals("the first load, and one for the press", 2, loads.size)
    }

    private fun anErrorViewOfTheAppLoadsTheMapAgain() {
        press(
            words = "Load it again",
            scope = scope(PickerEvidenceScenario.Error),
            scenario = PickerEvidenceScenario.Error,
            builders = ownMap.copy(
                error = { context, _ ->
                    Button(onClick = context.controller::retry) {
                        Text("Load it again")
                    }
                },
            ),
        )
        assertEquals("the first load, and one for the press", 2, loads.size)
    }

    private fun thePausedPanelLoadsTheMapAgain() {
        press(
            strings.retry,
            requireNotNull(momentOf(SeatLayerPickerPart.AccessPanel, wide = false)).scope(),
        )
        assertEquals("the first load, and one for the press", 2, loads.size)
    }

    private fun press(
        words: String,
        scope: SeatLayerPickerScope,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.Overview,
        builders: SeatLayerPickerBuilders = ownMap,
    ) {
        composeRule.showWholePicker(scope, scenario, builders = builders)
        assertEquals("the first load", 1, loads.size)
        commands.clear()
        composeRule.onNodeWithText(words).performClick()
        composeRule.settle()
    }

    private fun wide() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
    }

    private fun scope(scenario: PickerEvidenceScenario): SeatLayerPickerScope =
        pickerEvidenceScope(scenario, SeatLayerPickerThemeMode.Light)

    private fun accessGone(
        callbacks: SeatLayerPickerCallbacks? = null,
        answer: () -> JsonObject,
    ): SeatLayerPickerScope = pickerEvidenceScope(
        scenario = PickerEvidenceScenario.Overview,
        themeMode = SeatLayerPickerThemeMode.Light,
        callbacks = callbacks,
        extraCapabilities = listOf("availability-refresh-v1"),
        extraCommands = listOf(REFRESH),
        onCommand = { commands += it },
        answer = { command, _ -> if (command == REFRESH) answer() else null },
        snapshotEdit = { it.copy(accessStatus = "unavailable", accessReason = "expired") },
    )

    private fun refreshed(refreshed: Boolean): JsonObject = buildJsonObject {
        put("refreshed", refreshed)
        putJsonArray("lost") { }
    }

    /** The map's place in the picker, where a load is counted and opens no page. */
    private val ownMap = SeatLayerPickerBuilders(map = { _, _ -> Loads(PAGE) })

    @Composable
    private fun Loads(page: String?, reloadKey: Any? = null) {
        PickerMapLoads(page, reloadKey) { loads += it }
        Box(Modifier)
    }

    @Composable
    private fun InScope(scope: SeatLayerPickerScope, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalSeatLayerPickerScope provides scope, content = content)
    }

    private companion object {
        const val PAGE = "the page"
        const val REFRESH = "picker.refreshAvailability"
    }
}
