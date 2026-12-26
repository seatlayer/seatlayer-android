package io.seatlayer.android

import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** A suite without a price: what the page sends, who hears it, and how it leaves. */
class SeatLayerPickerSuiteRequestTest {
    private val start = RecordedPayloads["snapshot-line-before"]
    private val seat = """{"id":"s-9","label":"A-9","objectType":"seat"}"""

    private fun page(
        capability: String = SUITE_ASK_CAPABILITY,
        behavior: SeatLayerPickerBehavior = SeatLayerPickerBehavior(suiteRequests = true),
        layoutAsksForSuites: Boolean = false,
        answer: String = """{"sent":true}""",
    ) = RecordedPage(setOf(capability, WAITING_LINE_CAPABILITY), behavior, layoutAsksForSuites) { command, _ ->
        when (command) {
            REQUEST_SUITE_COMMAND -> RecordedPage.Answer.Res(json(answer))
            else -> RecordedPage.Answer.Res()
        }
    }.ready(start)

    private fun RecordedPage.ask(id: String = "sec4", seatId: String = "s4-2") =
        event(SUITE_ASK_EVENT, suiteAsk(id, seatId))

    private fun RecordedPage.select(revision: Int, vararg seats: String) = snapshot(
        start.revised(
            revision,
            "selection" to json("""{"seats":[${seats.joinToString()}]}"""),
        ),
    )

    private val RecordedPage.givenBack: List<String>
        get() = synchronized(commands) { commands.toList() }
            .filter { it.first == "picker.deselectObjects" }
            .flatMap { (_, payload) -> payload?.get("objects") as JsonArray }
            .map { (it as JsonPrimitive).content }

    /** A press on another place gives the suite back beside the event it came with. */
    private fun RecordedPage.waitForGivenBack(vararg seats: String) {
        val until = System.nanoTime() + 5_000_000_000
        while (givenBack != seats.toList() && System.nanoTime() < until) Thread.sleep(5)
        assertEquals(seats.toList(), givenBack)
    }

    @Test
    fun readsEveryWordOfTheCardAndTheForm() {
        val asked = requireNotNull(decodeSeatLayerSuiteRequest(suiteAsk()))

        assertEquals("sec4", asked.id)
        assertEquals("Suite 4", asked.name)
        assertEquals(12, asked.guests)
        assertEquals("12 guests", asked.guestsText)
        assertEquals("Whole suite", asked.kindText)
        assertEquals("Rows A–B, seats 1–6", asked.placeText)
        assertEquals("Private bar and parking", asked.includedText)
        assertEquals("Price on request", asked.priceText)
        assertEquals("Ask for this suite", asked.askText)
        assertEquals("standard", asked.categoryKey)
        assertEquals("s4-2", asked.seatId)
        assertEquals(listOf("s4-1", "s4-2"), asked.seatIds)
        with(asked.form) {
            assertEquals("Ask for Suite 4", title)
            assertEquals("12 guests · Suite level", about)
            assertEquals(
                listOf("Name", "Email", "Phone (optional)", "Message (optional)"),
                listOf(name, email, phone, message),
            )
            assertEquals(listOf("Back", "Send request", "Done"), listOf(back, send, done))
            assertEquals("Your request is sent. The organizer answers by email.", sent)
            assertEquals(12, nameLimit)
            assertEquals(254, emailLimit)
            assertEquals(40, phoneLimit)
            // The page said nothing of this one.
            assertEquals(1_000, messageLimit)
        }
    }

    @Test
    fun notesThatAreNotThereAreNull() {
        val asked = requireNotNull(
            decodeSeatLayerSuiteRequest(
                suiteAsk(fields = mapOf("placeText" to "null", "includedText" to "\"  \"")),
            ),
        )

        assertNull(asked.placeText)
        assertNull(asked.includedText)
    }

    @Test
    fun anEventWithoutWhatTheCardNeedsIsIgnored() {
        assertNull(decodeSeatLayerSuiteRequest(null))
        assertNull(decodeSeatLayerSuiteRequest(json("""{"suite":null}""")))
        for (field in listOf("id", "name", "seatId", "form")) {
            assertNull(field, decodeSeatLayerSuiteRequest(suiteAsk(fields = mapOf(field to "null"))))
        }
        for (form in listOf("""{"title":"Ask"}""", """{"send":"Send"}""", """{"title":" ","send":"Send"}""")) {
            assertNull(form, decodeSeatLayerSuiteRequest(suiteAsk(fields = mapOf("form" to form))))
        }
    }

    @Test
    fun aLimitThatIsNoNumberKeepsTheUsualOne() {
        val form = """{"title":"Ask","send":"Send","limits":{"name":0,"email":"x","phone":-3}}"""

        val asked = requireNotNull(decodeSeatLayerSuiteRequest(suiteAsk(fields = mapOf("form" to form))))

        assertEquals(120, asked.form.nameLimit)
        assertEquals(254, asked.form.emailLimit)
        assertEquals(40, asked.form.phoneLimit)
    }

    @Test
    fun readsWhatBecameOfARequest() {
        assertEquals(
            SeatLayerSuiteRequestAnswer(sent = true),
            decodeSuiteRequestAnswer(json("""{"sent":true}""")),
        )
        assertEquals(
            SeatLayerSuiteRequestAnswer(
                sent = false,
                nameText = "This is required.",
                emailText = "Enter a valid email address.",
                messageText = "Try again.",
            ),
            decodeSuiteRequestAnswer(
                json(
                    """{"sent":false,"messageText":"Try again.","fields":
                    {"name":"This is required.","email":"Enter a valid email address."}}""",
                ),
            ),
        )
        assertEquals(SeatLayerSuiteRequestAnswer(sent = false), decodeSuiteRequestAnswer(null))
    }

    @Test
    fun onlyAPickerThatDrawsTheCardAsksForSuites() {
        fun asks(behavior: SeatLayerPickerBehavior, layout: Boolean) =
            page(behavior = behavior, layoutAsksForSuites = layout)
                .opened?.objectValue("config")?.get("askForSuites")

        val yes = JsonPrimitive(true)
        assertNull(asks(SeatLayerPickerBehavior(), layout = false))
        assertEquals(yes, asks(SeatLayerPickerBehavior(), layout = true))
        assertEquals(yes, asks(SeatLayerPickerBehavior(suiteRequests = true), layout = false))
        assertNull(asks(SeatLayerPickerBehavior(suiteRequests = false), layout = true))
        assertNull(asks(SeatLayerPickerBehavior(readOnly = true, suiteRequests = true), layout = true))
    }

    @Test
    fun aPressRaisesTheSuiteAndTouchesNoCart() {
        val page = page()
        assertTrue(page.controller.supportsSuiteRequests)

        page.ask()

        assertEquals("Suite 4", page.controller.suiteRequest?.name)
        assertNull(page.presentation.candidateSeat)
        assertEquals(SeatLayerPickerBackStep.SuiteRequest, page.controller.nextBackStep)
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun aReadOnlyPickerAndAPageWithoutTheCapabilityRaiseNothing() {
        val quiet = page(behavior = SeatLayerPickerBehavior(readOnly = true, suiteRequests = true))
        val older = page(capability = WHOLE_SUITES_CAPABILITY)

        quiet.ask()
        older.ask()

        assertNull(quiet.controller.suiteRequest)
        assertNull(older.controller.suiteRequest)
        assertFalse(older.controller.supportsSuiteRequests)
    }

    @Test
    fun sendsWhatWasTypedAndReadsTheAnswer() = runTest {
        val page = page(answer = """{"sent":false,"fields":{"email":"Enter a valid email address."}}""")
        page.ask()

        val answer = page.controller.sendSuiteRequest("Robin", "robin", message = "For ten")

        assertFalse(answer.sent)
        assertEquals("Enter a valid email address.", answer.emailText)
        assertNull(answer.nameText)
        assertEquals(
            REQUEST_SUITE_COMMAND to json(
                """{"suiteId":"sec4","name":"Robin","email":"robin","phone":"","message":"For ten"}""",
            ),
            page.commands.single(),
        )
        // Sending is no way out of the card.
        assertNotNull(page.controller.suiteRequest)
        assertTrue(page.givenBack.isEmpty())
    }

    @Test
    fun aRequestWithoutASuiteIsRefusedHere() = runTest {
        val page = page()

        try {
            page.controller.sendSuiteRequest("Robin", "robin@example.com")
            fail("There is no suite to ask for")
        } catch (error: SeatLayerException.Bridge) {
            assertEquals("bad_payload", error.details.code)
        }
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun aRequestOnItsWayKeepsNoOtherCommandWaiting() = runTest {
        val page = RecordedPage(setOf(SUITE_ASK_CAPABILITY)) { command, _ ->
            RecordedPage.Answer.Res().takeIf { command != REQUEST_SUITE_COMMAND }
        }.ready(start)
        page.ask()

        val request = async { runCatching { page.controller.sendSuiteRequest("Robin", "r@example.com") } }
        runCurrent()
        page.controller.dismissSuiteRequest()

        assertFalse(request.isCompleted)
        assertEquals(listOf("s4-2"), page.givenBack)
        request.cancel()
    }

    @Test
    fun dismissingGivesTheSuiteBackOnce() = runTest {
        val page = page()
        page.ask()

        page.controller.dismissSuiteRequest()
        page.controller.dismissSuiteRequest()

        assertNull(page.controller.suiteRequest)
        assertEquals(listOf("s4-2"), page.givenBack)
    }

    @Test
    fun backTakesTheCardDown() = runTest {
        val page = page()
        page.ask()

        assertEquals(SeatLayerPickerBackStep.SuiteRequest, page.controller.back())

        assertNull(page.controller.suiteRequest)
        assertEquals(listOf("s4-2"), page.givenBack)
    }

    @Test
    fun aPressOnASeatMakesRoomForItsCardInTheSameGo() {
        val page = page()
        page.select(8, """{"id":"s-1","label":"A-1","objectType":"seat"}""")
        page.controller.confirmPending()
        page.ask()

        page.select(9, """{"id":"s-1","label":"A-1","objectType":"seat"}""", seat)

        assertNull(page.controller.suiteRequest)
        assertEquals("s-9", page.presentation.candidateSeat?.id)
        page.waitForGivenBack("s4-2")
    }

    @Test
    fun aSnapshotAboutNothingNewLeavesTheCard() {
        val page = page()
        page.select(8, seat)
        page.ask()

        page.select(9, seat)
        page.select(10, """{"id":"s4-1","label":"S4-1","objectType":"seat"}""")
        page.select(11)

        assertNotNull(page.controller.suiteRequest)
        assertTrue(page.givenBack.isEmpty())
    }

    @Test
    fun aSecondPressOnAChosenSeatMakesRoomToo() {
        val page = page()
        page.select(8, seat)
        page.controller.confirmPending()
        page.ask()

        page.event("seat.retap", json("""{"seat":$seat}"""))

        assertNull(page.controller.suiteRequest)
        assertEquals(SeatLayerPickerCardIntent.Remove, page.presentation.cardIntent)
        page.waitForGivenBack("s4-2")
    }

    @Test
    fun aStandingAreaAndASuiteTakeTurns() {
        val page = page()
        val area = json("""{"area":{"id":"ga-1","label":"Floor","available":10}}""")
        page.ask()

        page.event("ga.click", area)

        assertNull(page.controller.suiteRequest)
        assertTrue(page.presentation.activePrompt is SeatLayerPickerPrompt.GeneralAdmission)
        page.waitForGivenBack("s4-2")

        page.ask()

        assertNotNull(page.controller.suiteRequest)
        assertNull(page.presentation.activePrompt)
    }

    @Test
    fun anotherSuiteReplacesTheFirstWithNoWordToThePage() {
        val page = page()
        page.ask()

        page.ask(id = "sec5", seatId = "s5-1")

        assertEquals("sec5", page.controller.suiteRequest?.id)
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun aPressBesideTheCardTakesItDownAMomentLater() = runTest {
        val page = page()
        page.ask()

        launch { page.controller.leaveSuiteRequest() }
        advanceTimeBy(SeatLayerSuiteAsking.PRESS_ANSWER_MILLIS - 1)
        assertNotNull(page.controller.suiteRequest)
        advanceUntilIdle()

        assertNull(page.controller.suiteRequest)
        assertEquals(listOf("s4-2"), page.givenBack)
    }

    @Test
    fun aPressBesideThatThePageAnswersWithASuiteKeepsTheCard() = runTest {
        for (next in listOf("sec4" to "s4-2", "sec5" to "s5-1")) {
            val page = page()
            page.ask()

            launch { page.controller.leaveSuiteRequest() }
            runCurrent()
            page.ask(id = next.first, seatId = next.second)
            advanceUntilIdle()

            assertEquals(next.first, page.controller.suiteRequest?.id)
            assertTrue(page.givenBack.isEmpty())
        }
    }

    @Test
    fun aNewPageStartsWithoutTheSuite() {
        val page = page()
        page.ask()

        page.holder.beginLoading()

        assertNull(page.controller.suiteRequest)
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun aPickerThatFailedHasNoSuite() {
        val page = page()
        page.ask()

        page.holder.fail(SeatLayerException.Transport("gone"))

        assertNull(page.controller.suiteRequest)
    }
}

/** `evt suite.ask`, as a page sends it; [fields] replaces what the suite says, as JSON. */
internal fun suiteAsk(
    id: String = "sec4",
    seatId: String = "s4-2",
    fields: Map<String, String> = emptyMap(),
): JsonElement {
    val suite = json(
        """{"id":"$id","name":"Suite 4","guests":12,"guestsText":"12 guests",
        "kindText":"Whole suite","placeText":"Rows A–B, seats 1–6",
        "includedText":"Private bar and parking","priceText":"Price on request",
        "askText":"Ask for this suite","categoryKey":"standard","seatId":"$seatId",
        "seatIds":["s4-1","s4-2"],
        "form":{"title":"Ask for Suite 4","about":"12 guests · Suite level","name":"Name",
        "email":"Email","phone":"Phone (optional)","message":"Message (optional)",
        "back":"Back","send":"Send request",
        "sent":"Your request is sent. The organizer answers by email.","done":"Done",
        "limits":{"name":12,"email":254,"phone":40}}}""",
    ) as JsonObject
    return jsonObject("suite" to JsonObject(suite + fields.mapValues { json(it.value) }))
}
