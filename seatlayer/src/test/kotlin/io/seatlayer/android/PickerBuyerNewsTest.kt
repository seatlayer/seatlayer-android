package io.seatlayer.android

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the page says of the buyer's access and seats, and the command that renews the access. */
@OptIn(ExperimentalCoroutinesApi::class)
class PickerBuyerNewsTest {
    private val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))

    @Test
    fun anAccessThatRanOutSaysWhyAndWhetherItWasRenewed() = runTest {
        val heard = heard(holder.accessExpirations)

        say("access.expired", """{"reason":"expired","code":"token_expired","refreshed":true}""")

        assertEquals(
            listOf(BuyerAccessExpiredEvent(BuyerAccessRefreshReason("expired"), "token_expired", true)),
            heard,
        )
    }

    @Test
    fun anAccessThatIsRefusedSaysWhy() = runTest {
        val heard = heard(holder.accessUnavailability)

        say("access.unavailable", """{"reason":"revoked","status":403,"retryable":false}""")

        assertEquals(
            listOf(BuyerAccessUnavailableEvent(BuyerAccessUnavailableReason("revoked"), null, 403, false)),
            heard,
        )
    }

    @Test
    fun seatsThatWentToSomeoneElseAreNamedWithTheReason() = runTest {
        val heard = heard(holder.unavailableSelections)

        say("selection.unavailable", """{"labels":["A-1","A-2"],"reason":"booked"}""")
        say("selection.unavailable", """{"labels":[],"reason":"booked"}""")

        assertEquals(
            listOf(
                SelectedObjectUnavailableEvent(
                    listOf("A-1", "A-2"),
                    SelectedObjectUnavailableReason("booked"),
                    null,
                ),
            ),
            heard,
        )
    }

    @Test
    fun anEventThatCannotBeReadTellsNothing() = runTest {
        val expired = heard(holder.accessExpirations)
        val refused = heard(holder.accessUnavailability)

        say("access.expired", """{"reason":"expired"}""")
        say("access.unavailable", "{}")

        assertEquals(emptyList<Any>(), expired + refused)
    }

    @Test
    fun aRenewedAccessReadsTheEventAgain() = runTest {
        val sent = connect(listOf("refreshAccess")) { json("""{"refreshed":true}""") }

        assertTrue(holder.controller.refreshAccess())

        assertEquals(listOf("refreshAccess", "picker.getSnapshot"), sent)
    }

    @Test
    fun anAccessIsRenewedEvenWhenTheEventCannotBeRead() = runTest {
        connect(
            commands = listOf("refreshAccess"),
            read = { throw SeatLayerException.Timeout("picker.getSnapshot", 1_000) },
        ) { json("""{"refreshed":true}""") }

        assertTrue(holder.controller.refreshAccess())
    }

    @Test
    fun anAccessThatStaysRefusedReadsNothing() = runTest {
        val sent = connect(listOf("refreshAccess")) { json("""{"refreshed":false}""") }

        assertFalse(holder.controller.refreshAccess())

        assertEquals(listOf("refreshAccess"), sent)
    }

    @Test
    fun aPageThatCannotRenewTheAccessIsNotAsked() = runTest {
        val sent = connect(emptyList()) { json("{}") }

        assertFalse(holder.controller.refreshAccess())

        assertEquals(emptyList<String>(), sent)
    }

    private fun say(event: String, payload: String) {
        SeatLayerPickerSession(holder).apply {
            beginHandshake(BridgeChannel { })
            ingest(Envelope(kind = "evt", type = event, payload = json(payload)).encode())
        }
    }

    private fun <T> TestScope.heard(flow: Flow<T>): List<T> = mutableListOf<T>().also { heard ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler), CoroutineStart.UNDISPATCHED) {
            flow.collect { heard += it }
        }
    }

    private fun connect(
        commands: List<String>,
        read: () -> JsonElement = { JsonObject(mapOf("snapshot" to snapshot(2))) },
        access: () -> JsonElement,
    ): List<String> {
        val sent = mutableListOf<String>()
        val profile = holder.bridgeProfile
        holder.beginLoading()
        holder.connect(
            SeatLayerPickerCommandTransport { command, _ ->
                sent += command
                when (command) {
                    "refreshAccess" -> access()
                    "picker.getSnapshot" -> read()
                    else -> json("{}")
                }
            },
            BundleInfo(
                bundle = "test",
                protocolRange = profile.protocolRange,
                capabilities = profile.requiredCapabilities.toList(),
                events = profile.requiredEvents.toList(),
                commands = profile.requiredCommands.toList() + commands,
            ),
        )
        holder.acceptSnapshot(snapshot(1))
        holder.markReady(
            ReadyInfo(
                protocolRevision = 2,
                mode = EventMode.Live,
                transport = TransportName.Android,
                eventKey = "ev",
            ),
        )
        return sent
    }

    private fun snapshot(revision: Int): JsonElement = json(
        """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"session-a","revision":$revision,"event":{"key":"ev"}}""",
    )

    private fun json(text: String): JsonElement = bridgeJson.parseToJsonElement(text)
}
