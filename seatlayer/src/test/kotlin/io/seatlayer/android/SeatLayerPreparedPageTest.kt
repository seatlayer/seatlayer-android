package io.seatlayer.android

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a page is told that is loaded before its picker opens. */
class SeatLayerPreparedPageTest {
    private val event = event("ev")

    @Test
    fun thePageIsAskedForTheEventWhileItsScriptsLoadAndAgainOnceItIsUp() {
        val talk = SeatLayerPreparedPageTalk(event)

        val first = requireNotNull(talk.hear(OPENING))
        assertEquals("cmd", first.kind)
        assertEquals("page.prepare", first.type)
        assertEquals(event, first.payload)
        assertFalse(talk.greeted)

        assertEquals(event, talk.hear(hello("page-prepare-v1"))?.payload)
        assertTrue(talk.greeted)
    }

    @Test
    fun aPageWithoutAnEventIsToldToWaitAllTheSame() {
        val talk = SeatLayerPreparedPageTalk(event = null)

        assertNull(talk.hear(OPENING))
        assertEquals(JsonObject(emptyMap()), talk.hear(hello("page-prepare-v1"))?.payload)
        assertTrue(talk.canAnswer(ageMillis = 200_000))
    }

    @Test
    fun aPageThatCannotWaitIsTakenWithinSixSeconds() {
        val talk = SeatLayerPreparedPageTalk(event)
        assertNull(talk.hear(hello()))

        assertTrue(talk.canAnswer(ageMillis = 5_999))
        assertFalse(talk.canAnswer(ageMillis = 6_000))
    }

    @Test
    fun thePickerHearsWhatThePageSaidButNotItsOpening() {
        val talk = SeatLayerPreparedPageTalk(event)
        talk.hear(OPENING)
        talk.hear(hello())
        talk.hear("no envelope")

        assertEquals(listOf(hello()), talk.said())
    }

    @Test
    fun anotherEventIsAskedForOnceThePageIsUp() {
        val talk = SeatLayerPreparedPageTalk(event)
        assertNull("the page asks by itself", talk.name(event("other")))
        assertEquals(event("other"), talk.hear(OPENING)?.payload)
        talk.hear(hello("page-prepare-v1"))

        assertNull(talk.name(event("other")))
        assertNull(talk.name(null))
        assertEquals(event, talk.name(event)?.payload)
    }

    private fun event(key: String) = jsonObject("event" to JsonPrimitive(key))

    private fun hello(vararg capabilities: String): String = Envelope(
        kind = "hello",
        type = "hello",
        payload = jsonObject(
            "bundle" to JsonPrimitive("test"),
            "protocol" to ProtocolRange.Native.toJson(),
            "capabilities" to JsonArray(capabilities.map(::JsonPrimitive)),
        ),
    ).encode()

    private companion object {
        val OPENING: String = Envelope(kind = "evt", type = "page.opening").encode()
    }
}
