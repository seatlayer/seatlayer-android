package io.seatlayer.android.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerPhase
import io.seatlayer.android.SeatLayerPickerState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What the page hears of the app that goes to the background and comes back. */
@RunWith(AndroidJUnit4::class)
public class PickerLifecycleTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val app = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    private val commands = mutableListOf<String>()
    private val errors = mutableListOf<SeatLayerException>()

    private val scope = pickerEvidenceScope(
        scenario = PickerEvidenceScenario.Overview,
        themeMode = SeatLayerPickerThemeMode.Light,
        callbacks = SeatLayerPickerCallbacks(onError = { errors += it }),
        onCommand = { commands += it },
        extraCommands = listOf("picker.getSnapshot"),
    )

    @Test
    public fun thePageHearsOfTheBackgroundAndOfTheReturn() {
        show()
        assertEquals("on its way in", 1, told())
        moveTo(Lifecycle.State.CREATED)
        assertEquals(2, told())
        moveTo(Lifecycle.State.RESUMED)
        assertEquals(3, told())
        assertEquals(emptyList<SeatLayerException>(), errors)
    }

    /** Nothing is composed in the background, so the scope still says that the page is there. */
    @Test
    public fun aPageThatWentInTheBackgroundIsToldNothing() {
        show()
        moveTo(Lifecycle.State.CREATED)
        val before = told()
        scope.changeEvidence { it.copy(phase = SeatLayerPickerPhase.Loading) }
        moveTo(Lifecycle.State.RESUMED)
        assertEquals(before, told())
        assertEquals(emptyList<SeatLayerException>(), errors)
    }

    /** The scope with the state that it was composed with. */
    private val asComposed = object : SeatLayerPickerScope by scope {
        override val state: SeatLayerPickerState = scope.state
    }

    private fun show() {
        moveTo(Lifecycle.State.RESUMED)
        composeRule.setContent {
            CompositionLocalProvider(
                LocalSeatLayerPickerScope provides asComposed,
                LocalLifecycleOwner provides app,
            ) {
                SeatLayerPickerLifecycle()
            }
        }
        composeRule.settle()
    }

    private fun moveTo(state: Lifecycle.State) {
        composeRule.runOnUiThread { app.lifecycle.currentState = state }
        composeRule.settle()
    }

    private fun told(): Int = commands.count { it == "picker.lifecycle" }
}
