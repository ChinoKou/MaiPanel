package io.github.chinokou.maipanel.core.data.panel.settings

import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [RoomUpdateMirrorStore] 与更新偏好持久化测试。 */
class UpdateMirrorStoreTest {
    @Test
    fun seedsBuiltInMirrorsAndSupportsCustomCrudAndReset(): Unit =
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                val store = RoomUpdateMirrorStore(db)
                val initial: List<UpdateMirror> = store.mirrors.first()
                assertEquals(DefaultUpdateMirrors.BUILT_IN, initial)

                store.upsert(
                    UpdateMirror(
                        id = "custom-1",
                        name = "自建镜像",
                        urlPrefix = "https://gh.example.com",
                        enabled = true,
                        sortOrder = 99,
                        builtIn = false,
                    ),
                )
                val afterInsert: List<UpdateMirror> = store.list()
                val custom: UpdateMirror = afterInsert.single { it.id == "custom-1" }
                assertEquals("https://gh.example.com/", custom.urlPrefix)

                store.setEnabled("custom-1", false)
                assertFalse(store.list().single { it.id == "custom-1" }.enabled)

                assertFailsWith<IllegalArgumentException> {
                    store.delete(UpdateMirror.OFFICIAL_ID)
                }

                store.delete("custom-1")
                assertTrue(store.list().none { it.id == "custom-1" })

                store.resetToDefaults()
                assertEquals(DefaultUpdateMirrors.BUILT_IN, store.list())
            }
        }

    @Test
    fun persistsUpdatePreferencesInGeneralTable(): Unit =
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                val prefStore = RoomPreferencesStore(db)
                prefStore.update { current ->
                    current.copy(
                        autoCheckUpdatesEnabled = false,
                        updateChannel = AppUpdateChannel.Nightly,
                        ignoredUpdateVersion = "0.2.0",
                        lastUpdateCheckEpochMillis = 123_456L,
                    )
                }
                val loaded: AppPreferences = prefStore.preferences.first()
                assertFalse(loaded.autoCheckUpdatesEnabled)
                assertEquals(AppUpdateChannel.Nightly, loaded.updateChannel)
                assertEquals("0.2.0", loaded.ignoredUpdateVersion)
                assertEquals(123_456L, loaded.lastUpdateCheckEpochMillis)
            }
        }
}
