package io.github.chinokou.maipanel.core.network.realtime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 实时帧信封的解析（docs/ARCHITECTURE.md §6.5 第 1、8 条）。 */
class RealtimeFrameTest {
    @Test
    fun eventFrameKeepsEnvelopeFields() {
        val frame: RealtimeFrame =
            requireNotNull(
                parseRealtimeFrame(
                    """{"op":"event","domain":"chat","event":"user_message","session":"s-1","topic":"main","data":{"content":"hi"}}""",
                ),
            )

        val event = assertIs<RealtimeFrame.Event>(frame)
        assertEquals("chat", event.domain)
        assertEquals("user_message", event.event)
        assertEquals("s-1", event.session)
        assertEquals("main", event.topic)
        assertEquals("""{"content":"hi"}""", event.data)
    }

    @Test
    fun eventFrameWithoutOptionalFields() {
        val frame =
            requireNotNull(
                parseRealtimeFrame("""{"op":"event","domain":"logs","event":"entry","data":{}}"""),
            )

        val event = assertIs<RealtimeFrame.Event>(frame)
        assertNull(event.session)
        assertNull(event.topic)
        assertEquals("{}", event.data)
    }

    @Test
    fun responseFrameSuccess() {
        val frame =
            requireNotNull(
                parseRealtimeFrame("""{"op":"response","id":"1","ok":true,"data":{"session":"s-1"}}"""),
            )

        val response = assertIs<RealtimeFrame.Response>(frame)
        assertEquals("1", response.id)
        assertTrue(response.ok)
        assertEquals("""{"session":"s-1"}""", response.data)
        assertNull(response.error)
    }

    @Test
    fun responseFrameError() {
        val frame =
            requireNotNull(
                parseRealtimeFrame(
                    """{"op":"response","id":"2","ok":false,"error":{"code":"missing_session","message":"缺少 session"}}""",
                ),
            )

        val response = assertIs<RealtimeFrame.Response>(frame)
        assertEquals(false, response.ok)
        assertNull(response.data)
        assertEquals("missing_session", response.error?.code)
        assertEquals("缺少 session", response.error?.message)
    }

    @Test
    fun pongFrame() {
        val frame = requireNotNull(parseRealtimeFrame("""{"op":"pong","ts":1234.5}"""))

        assertIs<RealtimeFrame.Pong>(frame)
    }

    @Test
    fun unknownOpKeepsRawFrame() {
        val raw = """{"op":"future_operation","data":{}}"""
        val frame = requireNotNull(parseRealtimeFrame(raw))

        val unknown = assertIs<RealtimeFrame.Unknown>(frame)
        assertEquals("future_operation", unknown.op)
        assertEquals(raw, unknown.raw)
    }

    @Test
    fun malformedTextIsNotAFrame() {
        assertNull(parseRealtimeFrame("not json"))
        assertNull(parseRealtimeFrame("""["event"]"""))
        assertNull(parseRealtimeFrame("""{"data":{}}"""))
        assertNull(parseRealtimeFrame("""{"op":"event","domain":"logs","data":{}}"""))
        assertNull(parseRealtimeFrame("""{"op":"response","id":"1","data":{}}"""))
    }

    @Test
    fun domainDecoderReturnsPayload() {
        val domain = realtimeDomain<String>("logs") { event, data -> "$event:$data" }

        assertEquals("entry:{}", domain.decode(event = "entry", data = "{}"))
    }

    @Test
    fun domainDecoderNullMeansUndecodable() {
        val domain = realtimeDomain<String>("maisaka_monitor") { _, _ -> null }

        assertNull(domain.decode(event = "planner.delta", data = "{}"))
    }
}
