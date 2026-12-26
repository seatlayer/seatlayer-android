package io.seatlayer.android

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatLayerSeasonTest {
    @Test
    fun theConfigurationRefusesWhatThePageWould() {
        assertThrows(IllegalArgumentException::class.java) { SeatLayerSeasonConfiguration(season = " ") }
        assertThrows(IllegalArgumentException::class.java) {
            SeatLayerSeasonConfiguration(season = "sea_1", maxSelection = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SeatLayerSeasonConfiguration(season = "sea_1", buyerAccessToken = BuyerAccessToken(" "))
        }
    }

    @Test
    fun theInitCarriesTheSeasonsKeysAndTheAppBar() {
        val config = SeatLayerSeasonConfiguration(
            season = "sea_1",
            apiBase = "https://api.example",
            publicKey = "pk_test",
            packageKey = "full",
            priceTypes = listOf("adult", "child"),
            ticketsByEmail = true,
            maxSelection = 4,
            buyerAccessTokenProvider = { BuyerAccessToken("t") },
            initialOperationId = "sop_1",
            locale = "de",
            hostInfo = mapOf("app" to "sample"),
        ).appShellSpec().initPayload()
        val fields = config.objectValue("config")!!
        assertEquals("sea_1", fields.string("season"))
        assertEquals("full", fields.string("package"))
        assertEquals(listOf("adult", "child"), fields.array("priceTypes")!!.map { (it as kotlinx.serialization.json.JsonPrimitive).content })
        assertEquals(true, fields.boolean("ticketsByEmail"))
        assertEquals(4, fields.int("maxSelection"))
        assertEquals(true, fields.boolean("nativeAccessProvider"))
        assertEquals("sop_1", fields.string("initialOperationId"))
        assertEquals(true, fields.boolean("appBar"))
        assertFalse(fields.containsKey("buyerAccessToken"))
        assertFalse(fields.containsKey("enable3D"))
        assertEquals("sample", config.objectValue("host")?.string("app"))
        assertEquals(SEATLAYER_ANDROID_VERSION, config.objectValue("host")?.string("sdk"))
    }

    @Test
    fun theSideThePagePaintedIsKeptForThePageAfterIt() = runTest {
        var refuses = false
        val controller = readyController { _, _ ->
            if (refuses) throw SeatLayerException.Transport("gone")
            json("{}")
        }
        assertNull(controller.paintedSide)
        controller.setThemeMode(SeatLayerPickerThemeMode.Dark)
        assertEquals(SeatLayerPickerThemeMode.Dark, controller.paintedSide)

        refuses = true
        runCatching { controller.setThemeMode(SeatLayerPickerThemeMode.Light) }
        controller.dropPage()
        assertEquals(SeatLayerPickerThemeMode.Dark, controller.paintedSide)
    }

    @Test
    fun commandsSendTheirNamesAndDecodeTheAnswers() = runTest {
        val sent = mutableListOf<Pair<String, JsonObject>>()
        val controller = readyController { name, payload ->
            sent += name to (payload as JsonObject)
            when (name) {
                "season.holdSameSeat", "season.holdBestAvailable" ->
                    json("""{"handoff":${handoff("sop_a")}}""")
                "season.markBooked" -> json("""{"status":"booked"}""")
                "season.requestClose" -> json("""{"outcome":"kept","operationId":"sop_a"}""")
                "season.release" -> json("""{"released":true}""")
                "season.getHeldOrder" -> json(
                    """{"heldOrder":{"operationId":"sop_a","expiresAt":1900000000000,"currency":"EUR","seats":[{}],"totalMinor":4200}}""",
                )
                else -> json("{}")
            }
        }

        val held = controller.holdSameSeat(listOf("A-1"), operationId = "sop_a", priceTypes = mapOf("A-1" to "child"))
        assertEquals("sop_a", held.operationId)
        assertEquals("season.holdSameSeat", sent.last().first)
        assertEquals("sop_a", sent.last().second.string("operationId"))
        assertEquals("child", sent.last().second.objectValue("priceTypes")?.string("A-1"))

        assertEquals(SeatLayerSeasonBookedStatus.Booked, controller.markBooked("sop_a"))
        assertEquals(
            SeatLayerSeasonClose(SeatLayerSeasonCloseOutcome.Kept, "sop_a"),
            controller.requestClose(),
        )
        assertTrue(controller.release())
        assertTrue(sent.last().second.string("releaseActionId")!!.startsWith("sra_"))
        assertEquals(4200L, controller.getHeldOrder()?.totalMinor)

        controller.holdBestAvailable(2)
        assertEquals(2, sent.last().second.int("qty"))
        assertTrue(sent.last().second.string("operationId")!!.startsWith("sop_"))
    }

    @Test
    fun aContinueReachesTheAppOncePerOperation() = runTest {
        val controller = readyController { _, _ -> json("{}") }
        val continues = mutableListOf<String>()
        val collector = async { controller.continues.collect { continues += it.operationId } }
        testScheduler.runCurrent()
        controller.accept("season.continue", json("""{"handoff":${handoff("sop_a")}}"""))
        controller.accept("season.continue", json("""{"handoff":${handoff("sop_a")}}"""))
        controller.accept("season.continue", json("""{"handoff":${handoff("sop_b")}}"""))
        testScheduler.runCurrent()
        assertEquals(listOf("sop_a", "sop_b"), continues)
        collector.cancel()
    }

    @Test
    fun aBookedStatusNamesTheHoldItBooksOnce() = runTest {
        val controller = readyController { _, _ -> json("{}") }
        val bookings = mutableListOf<SeatLayerSeasonHandoff>()
        val collector = async { controller.bookings.collect { bookings += it } }
        testScheduler.runCurrent()
        controller.accept("season.hold", json("""{"handoff":${handoff("sop_a")}}"""))
        controller.accept("season.status", json("""{"kind":"booked","message":"Booked","operationId":"sop_a"}"""))
        controller.accept("season.status", json("""{"kind":"booked","message":"Booked","operationId":"sop_a"}"""))
        testScheduler.runCurrent()
        assertEquals(listOf("sop_a"), bookings.map { it.operationId })
        collector.cancel()
    }

    @Test
    fun theHoldFollowsThePageAndAnExpiryClearsIt() = runTest {
        val controller = readyController { _, _ -> json("{}") }
        controller.accept("season.hold", json("""{"handoff":${handoff("sop_a")}}"""))
        assertEquals("sop_a", controller.hold.value?.operationId)
        // A plain "season.hold" without a handoff is not a release.
        controller.accept("season.hold", json("{}"))
        assertEquals("sop_a", controller.hold.value?.operationId)
        controller.accept("season.holdChanged", json("{}"))
        assertNull(controller.hold.value)
        controller.accept("season.hold", json("""{"handoff":${handoff("sop_b")}}"""))
        controller.accept("season.holdExpired", json("{}"))
        assertNull(controller.hold.value)
    }

    @Test
    fun theStatusLineCarriesTheDatesNameAndBrand() = runTest {
        val controller = readyController { _, _ -> json("{}") }
        controller.accept(
            "season.status",
            json(
                """
                {"kind":"ready","message":"Choose seats","season":{"name":"Season 26"},
                 "branding":{"brandName":"Club","accent":"#123456"},
                 "dates":[{"position":1,"eventKey":"ev_1","name":"Opening","startsAt":1900000000000,"past":true},
                          {"position":"x","eventKey":"ev_2","name":"Bad"}]}
                """.trimIndent(),
            ),
        )
        val status = controller.status.value!!
        assertEquals(SeatLayerSeasonStatusKind.Ready, status.kind)
        assertEquals("Season 26", status.seasonName)
        assertEquals("Club", status.branding?.brandName)
        assertEquals(listOf("ev_1"), status.dates?.map { it.eventKey })
        assertTrue(status.dates!!.single().past)
    }

    @Test
    fun withNoPageACloseKeepsWhatIsHeld() = runTest {
        val controller = SeatLayerSeasonController()
        assertEquals(SeatLayerSeasonClose(SeatLayerSeasonCloseOutcome.Closed), controller.requestClose())

        connect(controller) { _, _ -> json("{}") }
        controller.accept("season.hold", json("""{"handoff":${handoff("sop_a")}}"""))
        controller.shellTarget.shellFailed(SeatLayerException.Transport("renderer exited"))
        assertNull(controller.hold.value)
        assertEquals(
            SeatLayerSeasonClose(SeatLayerSeasonCloseOutcome.Kept, "sop_a"),
            controller.requestClose(),
        )
        assertTrue(controller.phase.value is SeatLayerPickerPhase.Failed)
    }

    @Test
    fun commandsBeforeReadyFailNotReady() = runTest {
        val error = runCatching { SeatLayerSeasonController().chooseSeats() }.exceptionOrNull()
        assertEquals(SeatLayerPickerErrorCodes.NOT_READY, (error as SeatLayerException).code)
    }

    @Test
    fun anUnknownEventIsIgnoredAndAPageErrorIsReported() = runTest {
        val controller = readyController { _, _ -> json("{}") }
        controller.accept("season.somethingNew", json("""{"x":1}"""))
        val error = async { controller.errors.first() }
        testScheduler.runCurrent()
        controller.accept("season.error", json("""{"code":"season_operation_not_found","message":"gone"}"""))
        assertEquals("season_operation_not_found", error.await().code)
    }

    @Test
    fun destroyAsksThePageThenEndsTheController() = runTest {
        val sent = mutableListOf<String>()
        val controller = readyController { name, _ -> sent += name; json("{}") }
        controller.destroy()
        assertEquals(listOf("season.destroy"), sent)
        assertEquals(SeatLayerPickerPhase.Destroyed, controller.phase.value)
        assertFalse(controller.isReady)
    }

    private fun readyController(
        answer: suspend (String, JsonElement?) -> JsonElement?,
    ): SeatLayerSeasonController {
        val controller = SeatLayerSeasonController()
        connect(controller, answer)
        return controller
    }

    private fun connect(
        controller: SeatLayerSeasonController,
        answer: suspend (String, JsonElement?) -> JsonElement?,
    ) {
        controller.shellTarget.shellBeginLoading()
        controller.shellTarget.shellConnect(
            SeatLayerPickerCommandTransport { name, payload -> answer(name, payload) },
            decodeBundle(json("""{"bundle":"1.7.16","protocol":{"min":2,"max":2},"capabilities":[],"events":[],"commands":[]}""")),
        )
        controller.shellTarget.shellReady(decodeReady(json("""{"protocol":2}""")))
    }
}

internal fun json(text: String): JsonElement = bridgeJson.parseToJsonElement(text)

private fun handoff(operationId: String): String =
    """{"seasonKey":"sea_1","planActivationId":"pa_1","operationId":"$operationId","holdId":"h_1","expiresAt":1900000000000}"""
