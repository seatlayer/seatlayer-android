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

class SeatLayerRunTest {
    @Test
    fun theConfigurationRefusesWhatThePageWould() {
        assertThrows(IllegalArgumentException::class.java) { SeatLayerRunConfiguration(run = "") }
        assertThrows(IllegalArgumentException::class.java) {
            SeatLayerRunConfiguration(run = "pg_1", selectionMode = SeatLayerRunSelectionMode.PerPerformance)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SeatLayerRunConfiguration(run = "pg_1", allowSelectionModeSwitch = true)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SeatLayerRunConfiguration(run = "pg_1", initialHoldId = "h_1")
        }
        SeatLayerRunConfiguration(
            run = "pg_1",
            selectionMode = SeatLayerRunSelectionMode.PerPerformance,
            numberOfPlacesToSelect = 2,
        )
    }

    @Test
    fun theInitNamesTheRunAndHandsCheckoutToTheApp() {
        val payload = SeatLayerRunConfiguration(
            run = "pg_1",
            selectionMode = SeatLayerRunSelectionMode.SameSeat,
            numberOfPlacesToSelect = 2,
            initialHoldId = "h_1",
            initialOperationId = "op_1",
        ).appShellSpec().initPayload()
        val config = payload.objectValue("config")!!
        assertEquals("group", payload.objectValue("surface")?.string("kind"))
        assertEquals("pg_1", config.string("performanceGroup"))
        assertEquals("same_seat", config.string("selectionMode"))
        assertEquals(false, config.boolean("header"))
        assertEquals(true, config.boolean("appBar"))
        assertEquals("handoff", config.string("checkout"))
        assertEquals("h_1", config.string("initialHoldId"))
        assertFalse(config.containsKey("publicKey"))
    }

    @Test
    fun theReadyEventNamesTheRunAndItsMode() = runTest {
        val controller = readyRun { _, _ -> json("{}") }
        controller.accept(
            "group.ready",
            json(
                """
                {"selectionMode":"per_performance","performanceGroup":{"key":"pg_1","name":"Spring run",
                 "performances":[{"position":1,"eventKey":"ev_1","name":"Fri","startsAt":1900000000000}]}}
                """.trimIndent(),
            ),
        )
        assertEquals("Spring run", controller.descriptor.value?.name)
        assertEquals(listOf("ev_1"), controller.descriptor.value?.performances?.map { it.eventKey })
        assertEquals(SeatLayerRunSelectionMode.PerPerformance, controller.selectionMode.value)
        controller.accept("group.selectionMode.changed", json("""{"selectionMode":"same_seat"}"""))
        assertEquals(SeatLayerRunSelectionMode.SameSeat, controller.selectionMode.value)
    }

    @Test
    fun checkoutAndBookingReachTheAppOncePerOperation() = runTest {
        val controller = readyRun { _, _ -> json("{}") }
        val continues = mutableListOf<String>()
        val bookings = mutableListOf<String>()
        val a = async { controller.continues.collect { continues += it.operationId } }
        val b = async { controller.bookings.collect { bookings += it.operationId } }
        testScheduler.runCurrent()
        repeat(2) { controller.accept("group.checkout", json("""{"handoff":${runHandoff("op_1")}}""")) }
        repeat(2) { controller.accept("group.booked", json("""{"handoff":${runHandoff("op_1", booked = true)}}""")) }
        testScheduler.runCurrent()
        assertEquals(listOf("op_1"), continues)
        assertEquals(listOf("op_1"), bookings)
        a.cancel()
        b.cancel()
    }

    @Test
    fun commandsSendTheirNamesAndDecodeTheAnswers() = runTest {
        val sent = mutableListOf<Pair<String, JsonObject>>()
        val controller = readyRun { name, payload ->
            sent += name to (payload as JsonObject)
            when (name) {
                "group.continue" -> json("""{"handoff":${runHandoff("op_1")}}""")
                "group.setSelectionMode" -> json("""{"changed":true}""")
                "group.markBooked" -> json("""{"status":"booked"}""")
                "group.release" -> json("""{"released":true}""")
                "group.lifecycle" -> json("""{"held":false}""")
                else -> json("{}")
            }
        }
        val handoff = controller.continueToCheckout()
        assertEquals(listOf("A-1", "A-2"), handoff.seatLabels)
        assertEquals(listOf("ev_1", "ev_2"), handoff.performanceKeys)
        assertTrue(controller.setSelectionMode(SeatLayerRunSelectionMode.SameSeat))
        assertEquals("same_seat", sent.last().second.string("mode"))
        assertEquals(SeatLayerRunBookedStatus.Booked, controller.markBooked("op_1"))
        assertTrue(controller.release())
        assertEquals(false, controller.setForeground(false))
        assertEquals("background", sent.last().second.string("state"))
    }

    @Test
    fun aPageThatOpensOnAHoldIsAskedForIt() = runTest {
        val asked = kotlinx.coroutines.CompletableDeferred<Unit>()
        val controller = SeatLayerRunController()
        controller.readsHeldOrderOnReady = true
        controller.shellTarget.shellBeginLoading()
        controller.shellTarget.shellConnect(
            SeatLayerPickerCommandTransport { name, _ ->
                assertEquals("group.getHeldOrder", name)
                asked.complete(Unit)
                json("""{"heldOrder":${runHandoff("op_9")}}""")
            },
            decodeBundle(json("""{"protocol":{"min":2,"max":2}}""")),
        )
        controller.shellTarget.shellReady(decodeReady(json("""{"protocol":2}""")))
        asked.await()
        val held = controller.hold.first { it != null }
        assertEquals("op_9", held?.operationId)
    }

    @Test
    fun aLostPageKeepsTheLastHoldForTheNextOne() = runTest {
        val controller = readyRun { _, _ -> json("{}") }
        controller.accept("group.hold", json("""{"handoff":${runHandoff("op_1")}}"""))
        controller.shellTarget.shellFailed(SeatLayerException.Transport("renderer exited"))
        assertNull(controller.hold.value)
        assertEquals("op_1", controller.lastHold?.operationId)
        assertTrue(controller.phase.value is SeatLayerPickerPhase.Failed)
    }

    @Test
    fun anUnknownEventIsIgnoredAndAPageErrorIsReported() = runTest {
        val controller = readyRun { _, _ -> json("{}") }
        controller.accept("group.somethingNew", json("{}"))
        val error = async { controller.errors.first() }
        testScheduler.runCurrent()
        controller.accept("group.error", json("""{"code":"hold_unavailable","message":"x"}"""))
        assertEquals("hold_unavailable", error.await().code)
    }

    private fun readyRun(answer: suspend (String, JsonElement?) -> JsonElement?): SeatLayerRunController {
        val controller = SeatLayerRunController()
        controller.shellTarget.shellBeginLoading()
        controller.shellTarget.shellConnect(
            SeatLayerPickerCommandTransport { name, payload -> answer(name, payload) },
            decodeBundle(json("""{"protocol":{"min":2,"max":2}}""")),
        )
        controller.shellTarget.shellReady(decodeReady(json("""{"protocol":2}""")))
        return controller
    }
}

private fun runHandoff(operationId: String, booked: Boolean = false): String =
    """{"operationId":"$operationId","holdId":"h_1","expiresAt":1900000000000,
        "performanceKeys":["ev_1","ev_2"],"seatLabels":["A-1","A-2"],"selectionMode":"same_seat"
        ${if (booked) ",\"bookingState\":\"booked\"" else ""}}"""
