package io.seatlayer.android.compose

import io.seatlayer.android.BridgeErrorDetails
import io.seatlayer.android.HoldConflict
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerActionFailure
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerErrorWordsTest {
    private val strings = SeatLayerPickerStrings()

    @Test
    fun `the sentence the page wrote comes before the words for the code`() {
        assertEquals(
            "Only 4 tickets per person.",
            say(
                "hold_quantity_exceeded",
                "picker.continue",
                """{"limit":4,"buyerMessage":" Only 4 tickets per person. "}""",
            ),
        )
        assertEquals(
            "Only 4 tickets per person.",
            pickerErrorWords(
                refusal("x", """{"buyerMessage":"Only 4 tickets per person."}"""),
                strings,
            ).message,
        )
    }

    @Test
    fun `a hold outside the turn says so and never that seats were taken`() {
        val sentence = "It's not your turn yet."
        listOf("picker.continue", "picker.holdSelection", "picker.holdGA", "picker.bestAvailable")
            .forEach { command ->
                assertEquals(sentence, say("line_waiting", command, message = sentence))
                assertEquals(
                    strings.takingLonger,
                    say("line_waiting", command, message = "  "),
                )
            }
    }

    @Test
    fun `a limit is said with its number whichever name it came under`() {
        assertEquals(
            strings.maxTicketsForOrder(4),
            say("hold_quantity_exceeded", "picker.continue", """{"limit":4}"""),
        )
        assertEquals(
            strings.maxTicketsForOrder(6),
            say("hold_quantity_exceeded", "picker.continue", """{"max":6,"limit":4}"""),
        )
        assertEquals(
            strings.maxOneTicketForOrder,
            say("hold_quantity_exceeded", "picker.continue", """{"limit":1}"""),
        )
        assertEquals(
            strings.seatsJustTaken,
            say("hold_quantity_exceeded", "picker.continue", """{"limit":0}"""),
        )
    }

    @Test
    fun `codes with a sentence of their own keep it for every action`() {
        val own = mapOf(
            "rate_limited" to strings.tooManyAttempts,
            "guests_only" to strings.guestsOnly,
            "guest_choice_closed" to strings.guestChoiceClosed,
            "event_closed" to strings.salesClosedToast,
            "companion_pair_required" to strings.companionPairRequired,
            "ticket_option_not_applicable" to strings.ticketOptionNotApplicable,
            "sl_timeout" to strings.checkConnection,
            "channel_paused" to strings.accessPausedTitle,
            "buyer_access_revoked" to strings.accessRevokedTitle,
            "buyer_access_expired" to strings.accessExpiredTitle,
            "buyer_access_event_mismatch" to strings.accessUnverifiedTitle,
            "access_provider_unavailable" to strings.accessUnverifiedTitle,
        )
        own.forEach { (code, words) ->
            assertEquals(code, words, say(code, "picker.continue"))
            assertEquals(code, words, say(code, "picker.removeCartLine"))
            assertEquals(code, words, say(code, null))
        }
        assertEquals(
            PickerErrorWords(strings.accessPausedTitle, strings.accessPausedCopy),
            pickerErrorWords(refusal("channel_paused"), strings),
        )
    }

    @Test
    fun `a pause for maintenance says the notice or the minutes`() {
        assertEquals(
            "Back at 10.",
            say("maintenance_mode", null, """{"notice":"Back at 10.","retryAfterS":61}"""),
        )
        assertEquals(
            strings.maintenancePaused(2),
            say("maintenance_mode", null, """{"retryAfterS":61}"""),
        )
        assertEquals(
            strings.maintenancePaused(1),
            say("maintenance_mode", null, """{"retryAfterS":0}"""),
        )
        assertEquals(
            strings.maintenancePausedShortly,
            say("maintenance_mode", null, """{"retryAfterS":"soon"}"""),
        )
    }

    @Test
    fun `best available answers for the search it was`() {
        fun search(code: String) = say(code, "picker.bestAvailable", quantity = 3)

        assertEquals(strings.couldNotFindSeatsTogether(3), search("not_enough_together"))
        assertEquals(strings.ticketTypeSoldOut, search("sold_out"))
        assertEquals(strings.seatsNoLongerAvailableTryAnother, search("conflict"))
        assertEquals(strings.eventUnavailable, search("not_found"))
        assertEquals(strings.checkConnection, search("not_ready"))
    }

    @Test
    fun `a removal names what stayed in the cart`() {
        fun removal(code: String, label: String?) =
            say(code, "picker.removeCartLine", label = label)

        assertEquals(strings.couldNotRemoveLabel("A-1"), removal("conflict", "A-1"))
        assertEquals(strings.couldNotRemoveLabel("A-1"), removal("hold_not_active", "A-1"))
        assertEquals(
            strings.couldNotRemoveLabel(strings.generalAdmission),
            removal("conflict", "__sl_ga__lawn"),
        )
        assertEquals(strings.checkConnection, removal("conflict", null))
        assertEquals(strings.checkConnection, removal("internal_error", "A-1"))
    }

    @Test
    fun `a refused hold names the seats that went`() {
        fun held(vararg labels: String) = say(
            "conflict",
            "picker.continue",
            conflicts = labels.map { HoldConflict(it, "held") },
        )

        assertEquals(strings.labelNoLongerAvailable("A-1"), held("A-1"))
        assertEquals(
            strings.labelsNoLongerAvailable("A-1, A-2, A-3"),
            held("A-1", "A-2", "A-3", "A-4"),
        )
        assertEquals(strings.seatsJustTaken, held("__sl_ga__lawn"))
        assertEquals(strings.seatsJustTaken, held())
        assertEquals(strings.seatUnavailable, say("not_for_sale", "picker.selectObjects"))
        assertEquals(strings.holdExpired, say("hold_not_active", "picker.continue"))
        assertEquals(strings.savedSeatsNotRestored, say("hold_not_found", "picker.resumeHold"))
    }

    @Test
    fun `a request that reached nobody is about the connection`() {
        assertEquals(
            strings.checkConnection,
            say("command_failed", "picker.continue", message = "TypeError: Failed to fetch"),
        )
        assertEquals(
            strings.checkConnection,
            say("conflict", "picker.continue", """{"status":503}"""),
        )
        assertEquals(
            strings.seatsJustTaken,
            say("command_failed", "picker.continue", """{"status":409}"""),
        )
        assertEquals(
            strings.salesClosedToast,
            say("command_failed", "picker.continue", message = "seat sales are closed"),
        )
    }

    @Test
    fun `no code and no text of an error is ever the sentence`() {
        val secret = "stack trace: E_77 at line 12"
        val errors = listOf(
            SeatLayerException.Transport(secret),
            SeatLayerException.Timeout("picker.continue", 1_000),
            SeatLayerException.Destroyed(),
            refusal("brand_new_code", message = secret),
            refusal("unsupported_command", message = secret),
        )
        val commands = listOf(
            null,
            "picker.continue",
            "picker.bestAvailable",
            "picker.removeCartLine",
            "picker.extendHold",
            "picker.selectObjects",
            "picker.joinLine",
        )
        errors.forEach { error ->
            commands.forEach { command ->
                val words = pickerErrorWords(
                    error,
                    strings,
                    command?.let { SeatLayerPickerActionFailure(it) },
                )
                val said = words.message + words.detail.orEmpty()
                assertFalse(said, secret in said || error.code in said || "sl_" in said)
                assertTrue(said.isNotBlank())
            }
        }
        assertEquals(
            strings.eventUnavailable,
            pickerErrorWords(SeatLayerException.Destroyed(), strings).message,
        )
    }

    @Test
    fun `a refused offer of more time stays silent unless the page wrote a sentence`() {
        assertNull(pickerExtendRefusal(strings, refusal("cannot_extend")).announcement)
        val written = pickerExtendRefusal(
            strings,
            refusal("maintenance_mode", """{"buyerMessage":"Back in five minutes."}"""),
        )
        assertEquals("Back in five minutes.", written.announcement)
        assertTrue(written.retires)
        val lost = pickerExtendRefusal(strings, SeatLayerException.Transport("socket closed"))
        assertEquals(strings.couldNotAddMoreTime, lost.announcement)
        assertFalse(lost.retires)
    }

    @Test
    fun `a press is told apart by what kept it from its answer`() {
        fun kind(code: String, details: String? = null, message: String = "raw server words") =
            pickerFailureKind(refusal(code, details, message))

        assertEquals(
            PickerFailureKind.Connection,
            pickerFailureKind(SeatLayerException.Timeout("picker.continue", 45_000)),
        )
        assertEquals(PickerFailureKind.Connection, kind("picker_error", message = "Failed to fetch"))
        assertEquals(PickerFailureKind.ServerFault, kind("command_failed", """{"status":500}"""))
        assertEquals(
            PickerFailureKind.ServerFault,
            kind("unknown_code", """{"status":502}""", "request_failed: 502"),
        )
        // Each of these has a sentence of its own.
        assertEquals(PickerFailureKind.Refusal, kind("conflict", """{"status":409}"""))
        assertEquals(PickerFailureKind.Refusal, kind("maintenance_mode", """{"status":503}"""))
        assertEquals(
            PickerFailureKind.Refusal,
            kind("command_failed", """{"status":500,"buyerMessage":"Please call us."}"""),
        )
    }

    @Test
    fun `a server's fault speaks of checkout only where seats were to be held`() {
        val fault = refusal("command_failed", """{"status":500}""")
        assertEquals(
            strings.couldNotReachCheckout,
            pickerPressWords(fault, "picker.continue", strings),
        )
        assertEquals(
            strings.checkConnection,
            pickerPressWords(fault, "picker.removeCartLine", strings),
        )
        assertNull(pickerPressWords(refusal("sold_out"), "picker.continue", strings))
    }

    @Test
    fun `a press waits until its answer and is counted once`() {
        val presses = PickerPresses()
        val first = presses.begin()
        val second = presses.begin()
        first()
        first()
        assertTrue(presses.waiting)
        second()
        assertFalse(presses.waiting)
    }

    @Suppress("LongParameterList")
    private fun say(
        code: String,
        command: String?,
        details: String? = null,
        message: String = "raw server words",
        quantity: Int? = null,
        label: String? = null,
        conflicts: List<HoldConflict> = emptyList(),
    ): String = pickerErrorWords(
        refusal(code, details, message, conflicts),
        strings,
        command?.let { SeatLayerPickerActionFailure(it, quantity, label) },
    ).message

    private fun refusal(
        code: String,
        details: String? = null,
        message: String = "raw server words",
        conflicts: List<HoldConflict> = emptyList(),
    ) = SeatLayerException.Bridge(
        BridgeErrorDetails(
            code = code,
            message = message,
            retryable = false,
            conflicts = conflicts,
            metadata = details?.let(Json::parseToJsonElement),
        ),
    )
}
