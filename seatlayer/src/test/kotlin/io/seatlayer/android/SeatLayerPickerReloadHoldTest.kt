package io.seatlayer.android

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a page loaded again does with the hold the buyer had on the page before. */
@OptIn(ExperimentalCoroutinesApi::class)
class SeatLayerPickerReloadHoldTest {
    private val asked = mutableListOf<String?>()
    private var answer: (JsonElement?) -> JsonElement? = { null }

    @Test
    fun aPageLoadedAgainTakesUpTheHoldAtTheCheckout() = runTest {
        val holder = pickerWithHold()
        holder.setCheckoutHandoff(handoff("h1"))
        answer = { page(ACTIVE, revision = 2) }

        holder.open(hold = NONE)
        holder.takeUpHold()

        assertEquals(listOf<String?>("h1"), asked)
        assertTrue(holder.state.value.snapshot?.hold?.active == true)
        assertNull(holder.reloadHold.waiting)
    }

    @Test
    fun aPageLoadedAgainTakesUpTheHoldTheAppOpenedOn() = runTest {
        val holder = pickerWithHold(initialHoldId = "mine")
        answer = { page(ACTIVE, revision = 2) }

        repeat(2) {
            holder.open(hold = NONE)
            holder.takeUpHold()
        }

        assertEquals(listOf<String?>("mine", "mine"), asked)
    }

    @Test
    fun onlyTheFirstPageStartsOnTheHoldOfTheApp() {
        val holder = picker(initialHoldId = "mine")
        fun starts() = holder.reloadHold.starting(
            jsonObject("config" to jsonObject("event" to jsonString("ev"), "initialHoldId" to jsonString("mine"))),
        ).objectValue("config")

        assertEquals("mine", starts()?.string("initialHoldId"))
        // It did not get ready: the page after it is still the first.
        holder.fail(SeatLayerException.Transport("no network"))
        holder.beginLoading()
        assertEquals("mine", starts()?.string("initialHoldId"))

        holder.open(hold = ACTIVE)
        holder.beginLoading()
        assertFalse("initialHoldId" in requireNotNull(starts()))
        assertEquals("ev", starts()?.string("event"))
    }

    @Test
    fun aBuyerWithoutAHoldIsAskedNothing() = runTest {
        val holder = picker(initialHoldId = "mine")
        holder.open(hold = NONE)
        holder.open(hold = NONE)
        holder.takeUpHold()

        assertEquals(emptyList<String?>(), asked)
    }

    @Test
    fun aHoldThatIsGoneIsNoError() = runTest {
        val holder = pickerWithHold(initialHoldId = "mine")
        answer = { throw refusal("hold_expired", status = 410) }

        holder.open(hold = NONE)
        holder.takeUpHold()

        assertEquals(1, asked.size)
        assertNull(holder.reloadHold.waiting)
        assertNull(holder.state.value.presentation.lastActionError)
        assertNull(holder.state.value.lastError)
    }

    @Test
    fun aRequestThatGotNoAnswerIsMadeOnceMore() = runTest {
        val holder = pickerWithHold(initialHoldId = "mine")
        answer = {
            if (asked.size == 1) throw refusal("command_failed", status = null)
            page(ACTIVE, revision = 2)
        }

        holder.open(hold = NONE)
        holder.takeUpHold()

        assertEquals(2, asked.size)
        assertEquals(2_000L, currentTime)
        assertTrue(holder.state.value.snapshot?.hold?.active == true)
    }

    @Test
    fun aHoldNobodyAnsweredForIsLeftToTheNextPage() = runTest {
        val holder = pickerWithHold(initialHoldId = "mine")
        answer = { throw SeatLayerException.Destroyed() }
        holder.open(hold = NONE)
        holder.takeUpHold()

        answer = { page(ACTIVE, revision = 2) }
        holder.open(hold = NONE)
        holder.takeUpHold()

        assertEquals(listOf<String?>("mine", "mine"), asked)
        assertTrue(holder.state.value.snapshot?.hold?.active == true)
    }

    @Test
    fun aHoldTheBuyerMadeMeanwhileStays() = runTest {
        val holder = pickerWithHold(initialHoldId = "mine")
        holder.open(hold = ACTIVE)
        holder.takeUpHold()

        assertEquals(emptyList<String?>(), asked)
        assertNull(holder.reloadHold.waiting)
    }

    private suspend fun SeatLayerPickerStateHolder.takeUpHold() = controller.takeUpHold(reloadHold)

    private fun picker(initialHoldId: String? = null) = SeatLayerPickerStateHolder(
        SeatLayerConfiguration(event = "ev"),
        SeatLayerPickerBehavior(initialHoldId = initialHoldId),
    )

    private fun pickerWithHold(initialHoldId: String? = null) =
        picker(initialHoldId).apply { open(hold = ACTIVE) }

    /** A page, from its first script to ready. */
    private fun SeatLayerPickerStateHolder.open(hold: String) {
        beginLoading()
        connect(
            SeatLayerPickerCommandTransport { command, payload ->
                assertEquals("picker.resumeHold", command)
                asked += (payload as? JsonObject)?.string("holdId")
                answer(payload)
            },
            BundleInfo(
                bundle = "test",
                protocolRange = bridgeProfile.protocolRange,
                capabilities = bridgeProfile.requiredCapabilities.toList(),
                events = bridgeProfile.requiredEvents.toList(),
                commands = bridgeProfile.requiredCommands.toList(),
            ),
        )
        assertTrue(acceptSnapshot(page(hold)) != null)
        markReady(
            ReadyInfo(
                protocolRevision = 2,
                mode = EventMode.Live,
                transport = TransportName.Android,
                eventKey = "ev",
            ),
        )
    }

    private fun page(hold: String, revision: Int = 1): JsonElement = bridgeJson.parseToJsonElement(
        """
        {"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"session-a",
         "revision":$revision,"event":{"key":"ev"},"hold":$hold}
        """.trimIndent(),
    )

    private fun handoff(holdId: String) = requireNotNull(
        decodeSeatLayerPickerCheckoutHandoff(
            bridgeJson.parseToJsonElement("""{"holdId":"$holdId","expiresAt":99,"lineItems":[]}"""),
        ),
    )

    private fun refusal(code: String, status: Int?) = SeatLayerException.Bridge(
        BridgeErrorDetails(
            code = code,
            message = "refused",
            retryable = null,
            conflicts = emptyList(),
            metadata = status?.let { bridgeJson.parseToJsonElement("""{"status":$it}""") },
        ),
    )

    private companion object {
        const val ACTIVE = """{"active":true,"expiresAt":99,"ownership":"picker"}"""
        const val NONE = """{"active":false}"""
    }
}
