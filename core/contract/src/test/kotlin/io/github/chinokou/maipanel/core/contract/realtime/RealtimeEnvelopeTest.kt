package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 实时帧信封的解析与上行帧编码（契约快照 `websocket.md` 第 0 节）。 */
class RealtimeEnvelopeTest {
    @Test
    fun eventFrameKeepsEnvelopeFields() {
        val envelope: RealtimeEnvelope = requireNotNull(parseRealtimeEnvelope(Fixtures.read("realtime", "frame-event")))

        val event = assertIs<RealtimeEnvelope.Event>(envelope)
        assertEquals("event", event.op)
        assertEquals("logs", event.domain)
        assertEquals("entry", event.event)
        assertEquals("main", event.topic)
        assertNull(event.session, "logs 域的事件不带 session")
        val data = assertIs<JsonObject>(event.data)
        val entry = assertIs<JsonObject>(data["entry"])
        assertEquals("20261108100000-1", (entry["id"] as JsonPrimitive).content)
    }

    @Test
    fun responseFrameWithoutErrorSucceeds() {
        val envelope: RealtimeEnvelope =
            requireNotNull(parseRealtimeEnvelope(Fixtures.read("realtime", "frame-response-ok")))

        val response = assertIs<RealtimeEnvelope.Response>(envelope)
        assertEquals("c2", response.id)
        assertTrue(response.ok)
        assertNull(response.error)
        val data = assertIs<JsonObject>(response.data)
        assertEquals("logs", (data["domain"] as JsonPrimitive).content)
    }

    @Test
    fun responseFrameKeepsErrorObject() {
        val envelope: RealtimeEnvelope =
            requireNotNull(parseRealtimeEnvelope(Fixtures.read("realtime", "frame-response-error")))

        val response = assertIs<RealtimeEnvelope.Response>(envelope)
        assertEquals("c1", response.id)
        assertEquals(false, response.ok)
        assertNull(response.data)
        val error: RealtimeError = requireNotNull(response.error)
        assertEquals("missing_session", error.code)
        assertEquals("缺少 session 参数", error.message)
    }

    @Test
    fun pongFrameKeepsServerTimestamp() {
        val envelope: RealtimeEnvelope = requireNotNull(parseRealtimeEnvelope(Fixtures.read("realtime", "frame-pong")))

        assertEquals(1762576800.25, assertIs<RealtimeEnvelope.Pong>(envelope).timestamp)
    }

    @Test
    fun unknownOperationKeepsRawFrame() {
        val raw: String = Fixtures.read("realtime", "frame-unknown-op")

        val unknown = assertIs<RealtimeEnvelope.Unknown>(parseRealtimeEnvelope(raw))
        assertEquals("future_operation", unknown.op)
        assertEquals(raw, unknown.raw)
    }

    @Test
    fun invalidInputIsNotAFrame() {
        assertNull(parseRealtimeEnvelope("not json"), "坏 JSON")
        assertNull(parseRealtimeEnvelope(Fixtures.read("realtime", "frame-array")), "外层不是对象")
        assertNull(parseRealtimeEnvelope("""{"data":{}}"""), "缺少 op")
        assertNull(
            parseRealtimeEnvelope(Fixtures.read("realtime", "frame-missing-domain")),
            "事件帧缺少 domain",
        )
        assertNull(parseRealtimeEnvelope("""{"op":"event","domain":"logs","data":{}}"""), "事件帧缺少 event")
        assertNull(parseRealtimeEnvelope("""{"op":"response","id":"1","data":{}}"""), "应答帧缺少 ok")
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val envelope: RealtimeEnvelope =
            requireNotNull(
                parseRealtimeEnvelope(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","future":{"a":1},"data":{}}""",
                ),
            )

        assertEquals("entry", assertIs<RealtimeEnvelope.Event>(envelope).event)
    }

    @Test
    fun pingRequestEncodesAsProtocolFrame() {
        assertEquals("""{"op":"ping"}""", encodeRealtimeRequest(RealtimeRequest.Ping))
    }

    @Test
    fun subscribeRequestEncodesDataPayload() {
        val frame: String =
            encodeRealtimeRequest(
                RealtimeRequest.Subscribe(
                    id = "s1",
                    domain = "logs",
                    topic = "main",
                    data = buildJsonObject { put("replay", 10) },
                ),
            )

        assertEquals("""{"op":"subscribe","id":"s1","domain":"logs","topic":"main","data":{"replay":10}}""", frame)
    }

    @Test
    fun unsubscribeRequestOmitsData() {
        val frame: String =
            encodeRealtimeRequest(
                RealtimeRequest.Unsubscribe(id = "s1", domain = "logs", topic = "main"),
            )

        assertEquals("""{"op":"unsubscribe","id":"s1","domain":"logs","topic":"main"}""", frame)
    }

    @Test
    fun callRequestKeepsSessionAndData() {
        val frame: String =
            encodeRealtimeRequest(
                RealtimeRequest.Call(
                    id = "c1",
                    domain = "chat",
                    method = "session.open",
                    session = "s-1",
                    data = buildJsonObject { put("restore", true) },
                ),
            )

        assertEquals(
            """{"op":"call","id":"c1","domain":"chat","method":"session.open","session":"s-1","data":{"restore":true}}""",
            frame,
        )
    }

    @Test
    fun encodedRequestIsValidJson() {
        val frame: JsonObject = assertIs<JsonObject>(ContractJson.parseToJsonElement(encodeRealtimeRequest(RealtimeRequest.Ping)))

        assertEquals("ping", (frame["op"] as JsonPrimitive).content)
    }
}
