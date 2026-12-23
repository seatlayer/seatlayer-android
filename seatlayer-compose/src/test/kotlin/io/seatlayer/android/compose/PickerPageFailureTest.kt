package io.seatlayer.android.compose

import io.seatlayer.android.BridgeErrorDetails
import io.seatlayer.android.SeatLayerException
import java.io.IOException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PickerPageFailureTest {
    private fun refusal(code: String, message: String = "", details: String? = null) =
        SeatLayerException.Bridge(
            BridgeErrorDetails(
                code = code,
                message = message,
                retryable = null,
                conflicts = emptyList(),
                metadata = details?.let(Json::parseToJsonElement),
            ),
        )

    @Test
    fun `a page that nothing answered is a missing connection`() {
        listOf(
            SeatLayerException.Transport("page load failed", IOException("net::ERR")),
            SeatLayerException.Timeout("picker.getSnapshot", 1_000),
            refusal("picker_error", "TypeError: Failed to fetch"),
            refusal("host_timeout"),
        ).forEach { assertEquals(it.code, PickerPageFailure.Unreached, pickerPageFailure(it)) }
    }

    @Test
    fun `a server that failed is not the buyer's connection`() {
        assertEquals(
            PickerPageFailure.Server,
            pickerPageFailure(refusal("picker_error", "request_failed", """{"status":502}""")),
        )
        assertEquals(
            PickerPageFailure.Server,
            pickerPageFailure(refusal("command_failed", "", """{"status":500}""")),
        )
    }

    @Test
    fun `a slow page and a refusal keep the panel they had`() {
        listOf(
            null,
            SeatLayerException.Transport("did not become ready within 15000ms."),
            refusal("event_not_found", "", """{"status":404}"""),
            refusal(
                "picker_error",
                "Failed to fetch",
                """{"buyerMessage":"This event moved to another day."}""",
            ),
        ).forEach { assertEquals(PickerPageFailure.Other, pickerPageFailure(it)) }
    }

    @Test
    fun `the page is opened again after ten and twenty seconds and then every thirty`() {
        var now = 0L
        val tries = PickerOfflineTries { now }

        val waits = List(4) {
            tries.nextWait().also { wait ->
                now += wait
                tries.tried()
            }
        }
        assertEquals(listOf(10_000L, 20_000L, 30_000L, 30_000L), waits)

        // Fine for a while, and out again.
        now += 121_000
        assertEquals(10_000L, tries.nextWait())
    }
}
