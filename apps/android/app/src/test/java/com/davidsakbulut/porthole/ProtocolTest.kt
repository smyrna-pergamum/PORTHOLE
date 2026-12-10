package com.davidsakbulut.porthole

import com.davidsakbulut.porthole.data.WorkflowStatus
import com.davidsakbulut.porthole.model.InputEvent
import com.davidsakbulut.porthole.model.ServerMessage
import com.davidsakbulut.porthole.model.toSnapshot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** The desktop agent reads the `type` field and the snake_case payload keys. */
class ProtocolTest {
    private val json = Json { encodeDefaults = true }

    private fun encode(event: InputEvent) =
        Json.parseToJsonElement(json.encodeToString(InputEvent.serializer(), event)).jsonObject

    @Test
    fun mouseMoveUsesAgentDiscriminator() {
        val obj = encode(InputEvent.MouseMove(3f, -2f))
        assertEquals("mouse_move", obj["type"]!!.jsonPrimitive.content)
        assertEquals(3f, obj["x"]!!.jsonPrimitive.content.toFloat())
    }

    @Test
    fun typeTextCarriesText() {
        val obj = encode(InputEvent.TypeText("merhaba"))
        assertEquals("type_text", obj["type"]!!.jsonPrimitive.content)
        assertEquals("merhaba", obj["text"]!!.jsonPrimitive.content)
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
        val msg = Json { ignoreUnknownKeys = true }.decodeFromString(ServerMessage.serializer(), raw)
        val snap = msg.toSnapshot()
        assertEquals("snapshot", msg.msg_type)
        assertEquals(2, snap.cpu_per_core.size)
        assertEquals("a", snap.processes.single().name)
    }

    @Test
    fun workflowLabels() {
        fun run(status: String, conclusion: String?) = WorkflowStatus("w", "f.yml", status, conclusion, "main", "1s")
        assertEquals("PASS", run("completed", "success").label)
        assertEquals("FAIL", run("completed", "failure").label)
        assertEquals("RUN", run("in_progress", null).label)
    }
}
