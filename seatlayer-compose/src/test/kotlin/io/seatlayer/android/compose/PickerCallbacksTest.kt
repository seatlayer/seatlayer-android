package io.seatlayer.android.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.BuyerAccessRefreshReason
import io.seatlayer.android.BuyerAccessUnavailableReason
import io.seatlayer.android.SeatLayerPickerStateHolder
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** What an app hears of the buyer's access, of seats that are gone and of the checkout. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerCallbacksTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val page = pickerEvidenceScope(
        PickerEvidenceScenario.Overview,
        SeatLayerPickerThemeMode.Light,
        answer = { command, _ -> if (command == "picker.continue") HANDED_OVER else null },
    )

    @Test
    public fun theAppHearsThePagesOwnWordsInTheCallbacksItHasNow() {
        val told = mutableListOf<Any>()
        var callbacks by mutableStateOf(SeatLayerPickerCallbacks())
        composeRule.setContent {
            SeatLayerPickerScope(
                configuration = page.stateHolder.configuration,
                stateHolder = page.stateHolder,
                callbacks = callbacks,
            ) {}
        }
        composeRule.waitForIdle()
        callbacks = SeatLayerPickerCallbacks(
            onAccessExpired = { told.add(it.reason to it.refreshed) },
            onAccessUnavailable = { told.add(it.reason to it.status) },
            onSelectedObjectUnavailable = { told.add(it.labels) },
        )
        composeRule.waitForIdle()

        page.stateHolder.hears("access.expired", """{"reason":"expired","refreshed":false}""")
        page.stateHolder.hears("access.unavailable", """{"reason":"revoked","status":403,"retryable":false}""")
        page.stateHolder.hears("selection.unavailable", """{"labels":["A-1"],"reason":"booked"}""")
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                BuyerAccessRefreshReason("expired") to false,
                BuyerAccessUnavailableReason("revoked") to 403,
                listOf("A-1"),
            ),
            told,
        )
    }

    @Test
    public fun theHoldIsToldOnceTheAppsCheckoutHasTakenIt() {
        val told = mutableListOf<String>()
        val scope = object : SeatLayerPickerScope by page {
            override val callbacks = SeatLayerPickerCallbacks(
                onCheckout = { told += "checkout ${it.holdId}" },
                onContinue = { told += "continue ${it.holdId}" },
            )
        }

        runBlocking { PickerPresses().checkout(scope) }

        assertEquals(listOf("checkout hold-1", "continue hold-1"), told)
    }

    @Test
    public fun aCheckoutThatTheAppRefusesIsNotToldAsOne() {
        val told = mutableListOf<String>()
        val scope = object : SeatLayerPickerScope by page {
            override val callbacks = SeatLayerPickerCallbacks(
                onCheckout = { error("no route to the checkout") },
                onContinue = { told += "continue" },
            )
        }

        runBlocking { PickerPresses().checkout(scope) }

        assertEquals(emptyList<String>(), told)
    }

    /** As the page says it. */
    private fun SeatLayerPickerStateHolder.hears(event: String, payload: String) {
        val news = javaClass.declaredFields.single { it.name == "buyerNews" }
            .apply { isAccessible = true }
            .get(this)
        news.javaClass.getMethod("accept", String::class.java, JsonElement::class.java)
            .invoke(news, event, Json.parseToJsonElement(payload))
    }

    private companion object {
        val HANDED_OVER = Json.parseToJsonElement(
            """{"handoff":{"holdId":"hold-1","expiresAt":1800000000,"currency":"EUR","lineItems":[],"total":0}}""",
        )
    }
}
