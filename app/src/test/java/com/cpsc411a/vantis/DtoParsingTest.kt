package com.cpsc411a.vantis

import com.cpsc411a.vantis.data.remote.ActionResponse
import com.cpsc411a.vantis.data.remote.HostDto
import com.cpsc411a.vantis.data.remote.ServicesResponse
import com.cpsc411a.vantis.data.remote.vantisJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The JSON here is copied from real vantisd responses (trimmed), so a wire change shows up as a test failure. */
class DtoParsingTest {

    @Test
    fun `services response parses with unknown keys and nullable since`() {
        val json = """
        {"report":{"ok":true,"summary":{"pass":1,"warn":0,"fail":0,"skip":1},"checks":[]},
         "services":[
          {"name":"caddy","unit":"caddy.service","scope":"system","boot":"enabled",
           "actions":["start","stop","restart","logs"],"allowed":["start","stop","restart","logs"],
           "status":"ok","status_text":"running",
           "state":{"active":"active","enabled":"enabled","restarts":0,"since":"2026-10-02T01:26:19-07:00","running":true},
           "health":{"id":"caddy","status":"pass","summary":"port 443 open"},"future_field":123},
          {"name":"qwen","unit":"qwen.service","scope":"system","boot":"on-demand","actions":[],"allowed":[],
           "status":"off","status_text":"stopped","state":{"active":"inactive","enabled":"disabled","restarts":0,"running":false},
           "health":{"id":"qwen","status":"skip","summary":"not running"},"vram_mb":5000}
         ]}
        """.trimIndent()
        val r = vantisJson.decodeFromString(ServicesResponse.serializer(), json)
        assertEquals(2, r.services.size)
        assertEquals("caddy", r.services[0].name)
        assertTrue(r.services[0].state.running)
        assertNull(r.services[1].state.since)
        assertEquals(5000, r.services[1].vramMb)
        assertEquals(1, r.report.summary.pass)
    }

    @Test
    fun `host interfaces use Go capitalised field names and null addrs`() {
        val json = """
        {"interfaces":[{"Name":"wlo1","Up":false,"Addrs":null,"Expect":"192.168.1.0/24","Drift":"down"}],
         "disks":[{"path":"/","total_gb":456.2,"free_gb":79.0,"used_pct":82,"unreachable":false}],
         "exports":[],"firewall":{"readable":true,"stale":false,"default_known":true,"default_incoming":"deny","drift":[],"rules":41},
         "gpu":{"present":true,"name":"RTX 2080","temp_c":39,"total_mb":8192,"used_mb":217,"free_mb":7567,"used_pct":2,"holders":[],"unattributed_mb":103,"at":"2026-10-20T18:31:56-07:00"},
         "problems":1}
        """.trimIndent()
        val h = vantisJson.decodeFromString(HostDto.serializer(), json)
        assertEquals("wlo1", h.interfaces[0].name)
        assertFalse(h.interfaces[0].up)
        assertNull(h.interfaces[0].addrs)
        assertEquals(82, h.disks[0].usedPct)
        assertEquals(41, h.firewall.rules)
        assertEquals(8192, h.gpu.totalMb)
    }

    @Test
    fun `blocked action response carries the admission verdict`() {
        val json = """{"blocked":true,"message":"GPU admission blocked","admit":{"blocked":true,"unknown":false,"reason":"needs 5000 MB","required_mb":5000,"free_mb":1200,"holders":["steno-worker (3000 MB)"]}}"""
        val a = vantisJson.decodeFromString(ActionResponse.serializer(), json)
        assertTrue(a.blocked)
        assertEquals(5000, a.admit?.requiredMb)
        assertEquals(listOf("steno-worker (3000 MB)"), a.admit?.holders)
    }
}
