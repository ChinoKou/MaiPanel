package io.github.chinokou.maipanel.core.data.apps

import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfig
import io.github.chinokou.maipanel.core.data.apps.learning.RoomAppLearningConfigStore
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfig
import io.github.chinokou.maipanel.core.data.apps.memory.RoomAppMemoryConfigStore
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoomAppLearningAndMemoryConfigStoreTest {
    @Test
    fun learningConfigStorePersistsDefaultsAndUpdates() =
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                val store = RoomAppLearningConfigStore(db)
                val initial = store.config.first()
                assertEquals(AppLearningConfig.DEFAULT_SECTION, initial.lastSection)
                assertTrue(initial.expressionIncludeLegacy)

                store.update { current ->
                    current.copy(
                        lastSection = "emoji",
                        expressionIncludeLegacy = false,
                        emojiStatusFilter = "known",
                        emojiPageSize = 48,
                    )
                }
                val updated = store.config.first()
                assertEquals("emoji", updated.lastSection)
                assertFalse(updated.expressionIncludeLegacy)
                assertEquals("known", updated.emojiStatusFilter)
                assertEquals(48, updated.emojiPageSize)
            }
        }

    @Test
    fun memoryConfigStorePersistsDefaultsAndUpdates() =
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                val store = RoomAppMemoryConfigStore(db)
                val initial = store.config.first()
                assertEquals(AppMemoryConfig.DEFAULT_SECTION, initial.lastSection)
                assertEquals(120, initial.graphNodeLimit)

                store.update { current ->
                    current.copy(
                        lastSection = "explore",
                        recordIncludeInactive = true,
                        graphNodeLimit = 240,
                        graphViewMode = "evidence",
                        imageSearchThreshold = 0.85,
                        showTuningRawToml = true,
                    )
                }
                val updated = store.config.first()
                assertEquals("explore", updated.lastSection)
                assertTrue(updated.recordIncludeInactive)
                assertEquals(240, updated.graphNodeLimit)
                assertEquals("evidence", updated.graphViewMode)
                assertEquals(0.85, updated.imageSearchThreshold)
                assertTrue(updated.showTuningRawToml)
            }
        }
}
