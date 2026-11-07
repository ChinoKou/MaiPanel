package io.github.chinokou.maipanel.diagnostics

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PackagedBenchmarkWorkloadSourceTest {
    private val source = PackagedBenchmarkWorkloadSource()

    @Test
    fun packagedContentLoadsThroughSharedReader() {
        assertTrue(source.available)
        assertTrue(source.contentId.matches(Regex("[a-f0-9]{64}")))
        val status = source.read("system/system-status")
        assertTrue(status.isNotBlank())
        assertEquals(status, source.read("system/system-status.json"))
    }

    @Test
    fun onlyFixtureDomainAndNameAreAccepted() {
        listOf("../system/system-status", "/system/system-status", "system/../auth", "system\\system-status").forEach { path ->
            assertFailsWith<IllegalArgumentException> { source.read(path) }
        }
        assertFailsWith<IllegalArgumentException> { source.read("system/absent") }
    }
}
