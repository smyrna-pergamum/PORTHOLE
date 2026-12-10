package com.davidsakbulut.porthole

import com.davidsakbulut.porthole.model.InputEvent
import com.davidsakbulut.porthole.model.ServerMessage
import com.davidsakbulut.porthole.model.toNotice
import com.davidsakbulut.porthole.model.toSnapshot
import com.davidsakbulut.porthole.model.toStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The desktop agent reads the `type` field and the snake_case payload keys. */
class ProtocolTest {
    private val json = Json { encodeDefaults = true }
    private val lenient = Json { ignoreUnknownKeys = true }

    private fun encode(event: InputEvent) =
        Json.parseToJsonElement(json.encodeToString(InputEvent.serializer(), event)).jsonObject

    @Test
    fun mouseMoveUsesAgentDiscriminator() {
        val obj = encode(InputEvent.MouseMove(3f, -2f))
        assertEquals("mouse_move", obj["type"]!!.jsonPrimitive.content)
        assertEquals(3f, obj["x"]!!.jsonPrimitive.content.toFloat())
    }

    @Test
    fun keyComboCarriesVirtualKeys() {
        val obj = encode(InputEvent.KeyCombo(listOf(0xA0, 0x41)))
        assertEquals("key_combo", obj["type"]!!.jsonPrimitive.content)
        assertEquals(listOf("160", "65"), obj["vks"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun objectEventsSerializeWithType() {
        assertEquals("display_stop", encode(InputEvent.DisplayStop)["type"]!!.jsonPrimitive.content)
        val start = encode(InputEvent.DisplayStart("extend"))
        assertEquals("extend", start["mode"]!!.jsonPrimitive.content)
    }

    @Test
    fun clickDefaultsAreSerialized() {
        val obj = encode(InputEvent.MouseClick())
        assertEquals("left", obj["button"]!!.jsonPrimitive.content)
        assertEquals("false", obj["double_click"]!!.jsonPrimitive.content)
    }

    @Test
    fun agentSnapshotParses() {
        val raw = """{"msg_type":"snapshot","cpu_usage":12.5,"cpu_per_core":[10.0,15.0],
            "mem_used_mb":4096,"mem_total_mb":16384,"processes":[{"pid":1,"name":"a","cpu":1.0,"mem_mb":5}],
            "extra_field":true}"""
        val msg = lenient.decodeFromString(ServerMessage.serializer(), raw)
        val snap = msg.toSnapshot()
        assertEquals(2, snap.cpu_per_core.size)
        assertEquals("a", snap.processes.single().name)
    }

    @Test
    fun statusAndNoticeParse() {
        val status = lenient.decodeFromString(
            ServerMessage.serializer(),
            """{"msg_type":"status","volume":56,"muted":false,"brightness":null,"monitors":1,"host":"PC"}""",
        ).toStatus()
        assertEquals(56, status.volume)
        assertNull(status.brightness)
        val notice = lenient.decodeFromString(ServerMessage.serializer(), """{"msg_type":"notice","ok":false,"text":"x"}""").toNotice()
        assertEquals(false, notice.ok)
        assertEquals("x", notice.text)
    }
}
