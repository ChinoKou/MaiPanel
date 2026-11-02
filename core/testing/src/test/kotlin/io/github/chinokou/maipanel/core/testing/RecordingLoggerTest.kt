package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.testing.RecordingLogger.Level
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [RecordingLogger] 的用例。 */
class RecordingLoggerTest {
    @Test
    fun recordsEntries() {
        val logger: RecordingLogger = RecordingLogger()

        logger.debug("调试")
        logger.info("信息")
        logger.warn("警告")
        logger.error("错误")

        val entries = logger.entries
        assertEquals(4, entries.size)
        assertEquals(Level.Debug, entries[0].level)
        assertEquals("调试", entries[0].message)
        assertEquals(Level.Info, entries[1].level)
        assertEquals("信息", entries[1].message)
        assertEquals(Level.Warn, entries[2].level)
        assertEquals("警告", entries[2].message)
        assertEquals(Level.Error, entries[3].level)
        assertEquals("错误", entries[3].message)
        entries.forEach { entry -> assertNull(entry.error) }
    }
}
