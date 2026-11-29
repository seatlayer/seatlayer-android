package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `picker.focusPoint`: where the focused seat is on screen, every camera frame,
 * on a runtime with `seat-focus-point-v1`. The glass behind the seat card cuts
 * its hole there, because the page moves its map without building a snapshot
 * and `screenPoint` can only say where the seat was.
 */
class PickerFocusPointTest {
    @Test
    fun theDecoderReadsTheSeatAndItsPoint() {
        assertEquals(
            SeatLayerPickerFocusPoint("s1", SeatLayerPickerScreenPoint(10.0, 20.5)),
            decodeSeatLayerPickerFocusPoint(json("""{"seatId":"s1","x":10,"y":20.5}""")),
        )
    }

    @Test
    fun theDecoderRefusesAnythingButASeatAndAWholePoint() {
        listOf(
            """{"x":10,"y":20}""",
            """{"seatId":"","x":10,"y":20}""",
            """{"seatId":"s1","y":20}""",
            """{"seatId":"s1","x":"10","y":20}""",
            """{"seatId":"s1","x":10,"y":null}""",
            """"picker.focusPoint"""",
            "null",
        ).forEach { payload ->
            assertNull(payload, decodeSeatLayerPickerFocusPoint(json(payload)))
        }
    }

    @Test
    fun onlyTheFocusedSeatsNewestPointIsKept() {
        val points = SeatLayerPickerFocusPoints()
        // Nothing is focused yet, so there is no seat a point could be for.
        points.hear(point("s1", 1.0, 1.0))
        assertNull(points.point.value)

        points.focus("s1")
        points.hear(point("s1", 100.0, 300.0))
        assertEquals(at("s1", 100.0, 300.0), points.point.value)

        // Another seat's point is not this card's.
        points.hear(point("s2", 5.0, 5.0))
        assertEquals(at("s1", 100.0, 300.0), points.point.value)

        points.hear(point("s1", 100.0, 262.5))
        assertEquals(at("s1", 100.0, 262.5), points.point.value)
    }

    @Test
    fun theSameSeatAskedForAgainKeepsItsPoint() {
        val points = SeatLayerPickerFocusPoints()
        points.focus("s1")
        points.hear(point("s1", 100.0, 300.0))

        // The card names its seat more than once while it is up.
        points.focus("s1")

        assertEquals(at("s1", 100.0, 300.0), points.point.value)
    }

    @Test
    fun aClearKeepsTheLastPointAndTheNextCardStartsWithout() {
        val points = SeatLayerPickerFocusPoints()
        points.focus("s1")
        points.hear(point("s1", 100.0, 300.0))

        // The glass leaving with its card stays where it was.
        points.focus(null)
        assertEquals(at("s1", 100.0, 300.0), points.point.value)
        points.hear(point("s1", 100.0, 120.0))
        assertEquals(at("s1", 100.0, 300.0), points.point.value)

        // The same seat asked about again after the map moved: the old point is
        // where it was, not where it is.
        points.focus("s1")
        assertNull(points.point.value)
        points.hear(point("s1", 100.0, 410.0))
        assertEquals(at("s1", 100.0, 410.0), points.point.value)
    }

    @Test
    fun aCardRaisedOverASeatStartsWithoutTheEarlierCardsPoint() {
        val points = SeatLayerPickerFocusPoints()
        points.focus("s1")
        points.hear(point("s1", 100.0, 300.0))

        // Raised before the old card's clear has run, over the same seat.
        points.present("s1")
        assertNull(points.point.value)

        // The new card's own focus keeps what has been heard since.
        points.hear(point("s1", 100.0, 410.0))
        points.focus("s1")
        assertEquals(at("s1", 100.0, 410.0), points.point.value)
    }

    @Test
    fun aSecondTapOnTheSeatJustAskedAboutDropsThatCardsPoint() {
        val holder = holder(
            capabilities = setOf(SEAT_FOCUS_POINT_CAPABILITY),
            events = setOf("seat.retap"),
        )
        holder.focusSeat("s1")
        holder.acceptFocusPoint(point("s1", 100.0, 300.0))
        // The add card was answered and has gone; its glass keeps the point.
        holder.focusSeat(null)
        assertEquals(at("s1", 100.0, 300.0), holder.focusPoint.value)

        // The remove card is drawn before it names its seat to the runtime,
        // and the map has moved since the add card's last point.
        holder.acceptSeatRetap(json("""{"seat":{"id":"s1","label":"A-1"}}"""))

        assertEquals("s1", holder.state.value.presentation.candidateSeat?.id)
        assertNull(holder.focusPoint.value)
        holder.acceptFocusPoint(point("s1", 100.0, 410.0))
        assertEquals(at("s1", 100.0, 410.0), holder.focusPoint.value)
    }

    @Test
    fun theHolderHearsThePointOnlyWithTheCapability() {
        val without = holder(capabilities = emptySet())
        without.focusSeat("s1")
        without.acceptFocusPoint(point("s1", 100.0, 300.0))
        assertNull(without.focusPoint.value)

        val with = holder(capabilities = setOf(SEAT_FOCUS_POINT_CAPABILITY))
        with.focusSeat("s1")
        with.acceptFocusPoint(point("s1", 100.0, 300.0))
        assertEquals(at("s1", 100.0, 300.0), with.focusPoint.value)
    }

    @Test
    fun setSelectionFocusNamesTheSeatBeforeThePageReportsIt() = runTest {
        lateinit var holder: SeatLayerPickerStateHolder
        var reportOnFocus = true
        holder = holder(
            capabilities = setOf(SEAT_FOCUS_POINT_CAPABILITY),
            commands = setOf("picker.setSelectionFocus"),
        ) { command, payload ->
            // The page reports the seat as soon as its focus is set, before
            // the command's answer arrives.
            val seatId = (payload as? kotlinx.serialization.json.JsonObject)?.string("seatId")
            if (command == "picker.setSelectionFocus" && seatId != null && reportOnFocus) {
                holder.acceptFocusPoint(point(seatId, 100.0, 300.0))
            }
            json("{}")
        }

        holder.controller.setSelectionFocus("s1")
        assertEquals(at("s1", 100.0, 300.0), holder.focusPoint.value)

        holder.controller.forgetSelectionFocus()
        assertEquals(at("s1", 100.0, 300.0), holder.focusPoint.value)

        reportOnFocus = false
        holder.controller.setSelectionFocus("s1")
        assertNull(holder.focusPoint.value)
    }

    @Test
    fun aNewPageForgetsThePoint() {
        val holder = holder(capabilities = setOf(SEAT_FOCUS_POINT_CAPABILITY))
        holder.focusSeat("s1")
        holder.acceptFocusPoint(point("s1", 100.0, 300.0))

        holder.beginLoading()

        assertNull(holder.focusPoint.value)
        holder.acceptFocusPoint(point("s1", 100.0, 300.0))
        assertNull(holder.focusPoint.value)
    }

    private fun point(seatId: String, x: Double, y: Double): JsonElement =
        json("""{"seatId":"$seatId","x":$x,"y":$y}""")

    private fun at(seatId: String, x: Double, y: Double) =
        SeatLayerPickerFocusPoint(seatId, SeatLayerPickerScreenPoint(x, y))

    private fun holder(
        capabilities: Set<String>,
        commands: Set<String> = emptySet(),
        events: Set<String> = emptySet(),
        handler: suspend (String, JsonElement?) -> JsonElement? = { _, _ -> json("{}") },
    ): SeatLayerPickerStateHolder {
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val profile = holder.bridgeProfile
        holder.beginLoading()
        holder.connect(
            SeatLayerPickerCommandTransport { command, payload -> handler(command, payload) },
            BundleInfo(
                bundle = "test",
                protocolRange = profile.protocolRange,
                capabilities = (profile.requiredCapabilities + capabilities).toList(),
                events = (profile.requiredEvents + FOCUS_POINT_EVENT + events).toList(),
                commands = (profile.requiredCommands + commands).toList(),
            ),
        )
        holder.acceptSnapshot(
            json(
                """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"session-a",""" +
                    """"revision":1,"event":{"key":"ev"}}""",
            ),
        )
        holder.markReady(
            ReadyInfo(
                protocolRevision = 2,
                mode = EventMode.Live,
                transport = TransportName.Android,
                eventKey = "ev",
            ),
        )
        return holder
    }

    private fun json(value: String): JsonElement = bridgeJson.parseToJsonElement(value)
}
