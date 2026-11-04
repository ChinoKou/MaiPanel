package io.github.chinokou.maipanel.core.data.preferences

import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 应用设置的持久化行为（docs/ARCHITECTURE.md §8）。 */
@OptIn(ExperimentalCoroutinesApi::class) // StandardTestDispatcher 是协程库的实验 API，测试注入它以使用虚拟时间。
class PreferencesStoreTest {
    @get:Rule
    val temporaryFolder: TemporaryFolder = TemporaryFolder()

    private val openedStores: MutableList<DataStorePreferencesStore> = mutableListOf()

    @After
    fun tearDown() {
        openedStores.forEach { store -> store.close() }
    }

    @Test
    fun emptyFileGivesDefaults() =
        runTest {
            val store: DataStorePreferencesStore = newStore(settingsFile("defaults"))

            val preferences: AppPreferences = store.preferences.first()
            assertEquals(AppPreferences(), preferences, "新文件的设置应与默认值一致")
            assertEquals(AppLockTimeouts.default, preferences.appLockTimeout, "空文件的超时与内存默认值同源")
            assertEquals(ThemeMode.System, preferences.themeMode, "空文件的主题与内存默认值同源")
        }

    @Test
    fun updateWritesAndEmits() =
        runTest {
            val store: DataStorePreferencesStore = newStore(settingsFile("update"))
            val updated: AppPreferences =
                AppPreferences(
                    themeMode = ThemeMode.Dark,
                    dynamicColor = false,
                    appLockEnabled = true,
                    appLockTimeout = AppLockTimeouts.fiveMinutes,
                    pinnedAreaIds = listOf("system", "monitor"),
                )

            store.update { updated }

            assertEquals(updated, store.preferences.first(), "写入后的设置应与写入值一致")
        }

    @Test
    fun valuesPersistAcrossInstances() =
        runTest {
            val file: File = settingsFile("persists")
            val updated: AppPreferences =
                AppPreferences(themeMode = ThemeMode.Light, pinnedAreaIds = listOf("statistics"))
            val firstStore: DataStorePreferencesStore = newStore(file)
            firstStore.update { updated }
            firstStore.close()
            testScheduler.advanceUntilIdle()

            val reopened: DataStorePreferencesStore = newStore(file)

            assertEquals(updated, reopened.preferences.first(), "重新打开后的设置应与写入值一致")
        }

    @Test
    fun corruptFileResetsToDefaults() =
        runTest {
            val file: File = settingsFile("corrupt")
            file.writeText("not json")
            val logger: RecordingLogger = RecordingLogger()
            val store: DataStorePreferencesStore = newStore(file = file, logger = logger)

            assertEquals(AppPreferences(), store.preferences.first(), "无法解析的文件应重置为默认设置")
            assertTrue(
                logger.entries.any { entry -> entry.level == RecordingLogger.Level.Error },
                "无法解析的文件应记录一条错误日志",
            )
        }

    @Test
    fun higherVersionResetsToDefaults() =
        runTest {
            val file: File = settingsFile("higher-version")
            writeDocument(file = file, document = PreferencesDocument(version = PREFERENCES_DOCUMENT_VERSION + 1))
            val logger: RecordingLogger = RecordingLogger()
            val store: DataStorePreferencesStore = newStore(file = file, logger = logger)

            assertEquals(AppPreferences(), store.preferences.first(), "版本高于当前版本的文件应重置")
            assertTrue(
                logger.entries.any { entry -> entry.level == RecordingLogger.Level.Error },
                "版本不一致应记录一条错误日志",
            )
        }

    @Test
    fun invalidTimeoutKeepsOtherFieldsAndDoesNotRewriteTheFile() =
        runTest {
            val file: File = settingsFile("invalid-timeout")
            writeDocument(
                file = file,
                document =
                    PreferencesDocument(
                        themeMode = "dark",
                        dynamicColor = false,
                        appLockEnabled = true,
                        appLockTimeoutSeconds = INVALID_TIMEOUT_SECONDS,
                        pinnedAreaIds = listOf("system"),
                    ),
            )
            val written: String = file.readText()
            val logger: RecordingLogger = RecordingLogger()
            val store: DataStorePreferencesStore = newStore(file = file, logger = logger)

            val preferences: AppPreferences = store.preferences.first()

            assertEquals(ThemeMode.Dark, preferences.themeMode, "主题应照常读取")
            assertEquals(false, preferences.dynamicColor, "动态色彩应照常读取")
            assertEquals(true, preferences.appLockEnabled, "应用锁开关应照常读取")
            assertEquals(listOf("system"), preferences.pinnedAreaIds, "固定入口应照常读取")
            assertEquals(
                AppLockTimeouts.default,
                preferences.appLockTimeout,
                "非法超时只让该字段取默认值",
            )
            assertTrue(
                logger.entries.any { entry ->
                    entry.level == RecordingLogger.Level.Warn && entry.message.contains("appLockTimeout")
                },
                "非法超时应记录一条警告日志",
            )
            assertEquals(written, file.readText(), "读到非法超时不应改写文件")
        }

    @Test
    fun writingDisallowedTimeoutIsAProgrammingError() =
        runTest {
            val store: DataStorePreferencesStore = newStore(settingsFile("disallowed-timeout"))

            assertFailsWith<IllegalArgumentException> {
                store.update { current -> current.copy(appLockTimeout = Duration.ofSeconds(45)) }
            }
        }

    private fun TestScope.newStore(
        file: File,
        logger: RecordingLogger = RecordingLogger(),
    ): DataStorePreferencesStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store: DataStorePreferencesStore =
            DataStorePreferencesStore(file, FakeAppDispatchers(io = dispatcher, default = dispatcher), logger)
        openedStores += store
        return store
    }

    private fun writeDocument(
        file: File,
        document: PreferencesDocument,
    ) {
        file.writeText(LocalJson.encodeToString(PreferencesDocument.serializer(), document))
    }

    private fun settingsFile(name: String): File = File(temporaryFolder.newFolder(name), "preferences.json")

    private companion object {
        private const val INVALID_TIMEOUT_SECONDS: Long = 45L
    }
}
