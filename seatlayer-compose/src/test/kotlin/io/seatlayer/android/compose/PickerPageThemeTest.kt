package io.seatlayer.android.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What an open page hears of the picker's mode and colours, and when. */
@RunWith(AndroidJUnit4::class)
public class PickerPageThemeTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private var mode by mutableStateOf(SeatLayerPickerThemeMode.Light)

    /** The mode and the mark's colour of each `picker.setThemeMode`. */
    private val told = mutableListOf<Pair<String?, String?>>()
    private val page = pickerEvidenceScope(
        scenario = PickerEvidenceScenario.Loading,
        themeMode = SeatLayerPickerThemeMode.Light,
        answer = { command, payload ->
            if (command == "picker.setThemeMode") {
                val theme = payload as? JsonObject
                told += theme.word("mode") to (theme?.get("mapTheme") as? JsonObject).word("selectionColor")
            }
            null
        },
    )

    @Test
    public fun theAccentOfTheOrganizerWaitsWhileTheVenueStandsIn3D() {
        opensIn(view = "venue3d", accent = BRAND)
        assertEquals(emptyList<Any>(), told)

        show(view = "map", accent = BRAND)

        assertEquals(listOf("light" to BRAND), told)
    }

    @Test
    public fun theMapTakesTheAccentAtOnce() {
        opensIn(view = "map", accent = BRAND)

        assertEquals(listOf("light" to BRAND), told)
    }

    @Test
    public fun anotherModeNeverWaits() {
        opensIn(view = "venue3d", accent = BRAND)

        mode = SeatLayerPickerThemeMode.Dark
        composeRule.waitForIdle()

        assertEquals(listOf("dark" to BRAND), told)
    }

    private fun opensIn(view: String, accent: String) {
        composeRule.setContent {
            SeatLayerPickerScope(
                configuration = page.stateHolder.configuration,
                stateHolder = page.stateHolder,
                themeMode = mode,
                callbacks = SeatLayerPickerCallbacks(onError = { throw AssertionError(it) }),
            ) {}
        }
        composeRule.waitForIdle()
        val ready = pickerEvidenceScope(
            PickerEvidenceScenario.SectionFocus,
            SeatLayerPickerThemeMode.Light,
        ).state
        page.changeEvidence { it.copy(phase = ready.phase, snapshot = ready.snapshot?.seen(view, accent)) }
        composeRule.waitForIdle()
    }

    private fun show(view: String, accent: String) {
        page.changeEvidence { it.copy(snapshot = it.snapshot?.seen(view, accent)) }
        composeRule.waitForIdle()
    }

    private fun SeatLayerPickerSnapshot.seen(view: String, accent: String) =
        copy(map = map.copy(buyerView = view), branding = branding.copy(accent = accent))

    private fun JsonObject?.word(name: String): String? =
        this?.get(name)?.jsonPrimitive?.contentOrNull

    private companion object {
        const val BRAND = "#C4122F"
    }
}
