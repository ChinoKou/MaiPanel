package io.github.chinokou.maipanel.core.data.preferences

import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 应用设置文件的版本迁移（docs/ARCHITECTURE.md §8）。 */
@OptIn(ExperimentalCoroutinesApi::class) // StandardTestDispatcher 是协程库的实验 API，测试注入它以使用虚拟时间。
class PreferencesMigrationTest {
    @get:Rule
    val temporaryFolder: TemporaryFolder = TemporaryFolder()

    private val openedStores: MutableList<DataStorePreferencesStore> = mutableListOf()

    @After
    fun tearDown() {
        openedStores.forEach { store -> store.close() }
    }

    @Test
    fun versionOneFileIsMigratedToTheCurrentVersion() =
        runTest {
            val file: File = settingsFile("version-one")
            file.writeText(VERSION_ONE_DOCUMENT)
            val store: DataStorePreferencesStore = newStore(file)

            val preferences: AppPreferences = store.preferences.first()

            assertEquals(ThemeMode.Dark, preferences.themeMode, "旧文件的其他字段应照常读取")
            assertEquals(false, preferences.dynamicColor, "旧文件的其他字段应照常读取")
            assertEquals(true, preferences.appLockEnabled, "旧文件的其他字段应照常读取")
            assertEquals(AppLockTimeouts.fiveMinutes, preferences.appLockTimeout, "旧文件的超时应照常读取")
            assertEquals(emptyList(), preferences.homeModuleIds, "新增字段取默认值")
            assertEquals(emptySet(), preferences.hiddenModuleIds, "新增字段取默认值")
            assertEquals(emptyList(), preferences.homeCardIds, "新增字段取默认值")
            assertEquals(emptySet(), preferences.hiddenCardIds, "新增字段取默认值")
            assertEquals(DefaultNavModuleIds, preferences.navModuleIds, "版本 2 到 3 写入底栏挂载的默认值")
        }

    @Test
    fun versionTwoFileKeepsThemeAndHomeLayoutAndGainsDefaultNavModules() =
        runTest {
            val file: File = settingsFile("version-two")
            file.writeText(VERSION_TWO_DOCUMENT)
            val store: DataStorePreferencesStore = newStore(file)

            val preferences: AppPreferences = store.preferences.first()

            assertEquals(ThemeMode.Dark, preferences.themeMode, "版本 2 的主题应保留")
            assertEquals(listOf("plugins", "system"), preferences.homeModuleIds, "版本 2 的首页顺序应保留")
            assertEquals(setOf("config"), preferences.hiddenModuleIds, "版本 2 的隐藏模块应保留")
            assertEquals(listOf("news"), preferences.homeCardIds, "版本 2 的卡片顺序应保留")
            assertEquals(DefaultNavModuleIds, preferences.navModuleIds, "新增的底栏字段取默认值")

            store.update { current -> current.copy(dynamicColor = true) }
            val written: String = file.readText()
            assertTrue(written.contains("\"version\":$PREFERENCES_DOCUMENT_VERSION"), "写入的文件应为当前版本")
            assertTrue(written.contains("\"navModuleIds\""), "写入的文件应包含底栏字段")
        }

    @Test
    fun migrationDropsPinnedAreasFromTheWrittenFile() =
        runTest {
            val file: File = settingsFile("pinned-dropped")
            file.writeText(VERSION_ONE_DOCUMENT)
            val store: DataStorePreferencesStore = newStore(file)
            store.preferences.first()

            store.update { current -> current.copy(dynamicColor = true) }

            val written: String = file.readText()
            assertFalse(written.contains("\"pinnedAreaIds\""), "版本 1 的固定入口字段不应写入新文件")
            assertTrue(written.contains("\"version\":$PREFERENCES_DOCUMENT_VERSION"), "写入的文件应为当前版本")
        }

    @Test
    fun versionOneMigrationChainEndsAtTheCurrentVersion() {
        val migrated: JsonObject = migratePreferences(LocalJson.parseToJsonElement(VERSION_ONE_DOCUMENT).jsonObject)

        assertEquals(PREFERENCES_DOCUMENT_VERSION, migrated["version"]?.jsonPrimitive?.intOrNull, "迁移链升到当前版本")
        val navModuleIds: List<String> =
            (migrated["navModuleIds"] as? JsonArray)?.map { element -> element.jsonPrimitive.content } ?: emptyList()
        assertEquals(DefaultNavModuleIds, navModuleIds, "迁移链写入底栏挂载的默认值")
        assertFalse(migrated.containsKey("pinnedAreaIds"), "迁移链删除版本 1 的固定入口字段")
    }

    @Test
    fun negativeVersionResetsToDefaults() =
        runTest {
            val logger: RecordingLogger = RecordingLogger()
            val file: File = settingsFile("negative-version")
            file.writeText("{\"version\":-1}")
            val store: DataStorePreferencesStore = newStore(file = file, logger = logger)

            assertEquals(AppPreferences(), store.preferences.first(), "低于 1 的版本应重置为默认设置")
            assertTrue(
                logger.entries.any { entry -> entry.level == RecordingLogger.Level.Error },
                "版本不在可迁移范围应记录一条错误日志",
            )
        }

    @Test
    fun versionZeroResetsToDefaults() =
        runTest {
            val logger: RecordingLogger = RecordingLogger()
            val file: File = settingsFile("version-zero")
            file.writeText("{\"version\":0}")
            val store: DataStorePreferencesStore = newStore(file = file, logger = logger)

            assertEquals(AppPreferences(), store.preferences.first(), "版本 0 的文件应重置为默认设置")
            assertTrue(
                logger.entries.any { entry -> entry.level == RecordingLogger.Level.Error },
                "版本不在可迁移范围应记录一条错误日志",
            )
        }

    @Test
    fun higherVersionResetsToDefaults() =
        runTest {
            val logger: RecordingLogger = RecordingLogger()
            val file: File = settingsFile("higher-version")
            file.writeText("{\"version\":${PREFERENCES_DOCUMENT_VERSION + 1}}")
            val store: DataStorePreferencesStore = newStore(file = file, logger = logger)

            assertEquals(AppPreferences(), store.preferences.first(), "降级安装留下的高版本文件应重置")
            assertTrue(
                logger.entries.any { entry -> entry.level == RecordingLogger.Level.Error },
                "版本高于当前版本应记录一条错误日志",
            )
        }

    @Test
    fun missingVersionResetsToDefaults() =
        runTest {
            val file: File = settingsFile("missing-version")
            file.writeText("{\"themeMode\":\"dark\"}")
            val store: DataStorePreferencesStore = newStore(file)

            assertEquals(AppPreferences(), store.preferences.first(), "没有版本字段的文件应重置为默认设置")
        }

    @Test
    fun unparsableJsonResetsToDefaults() =
        runTest {
            val logger: RecordingLogger = RecordingLogger()
            val file: File = settingsFile("unparsable")
            file.writeText("not json")
            val store: DataStorePreferencesStore = newStore(file = file, logger = logger)

            assertEquals(AppPreferences(), store.preferences.first(), "无法解析的文件应重置为默认设置")
            assertTrue(
                logger.entries.any { entry -> entry.level == RecordingLogger.Level.Error },
                "无法解析的文件应记录一条错误日志",
            )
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

    private fun settingsFile(name: String): File = File(temporaryFolder.newFolder(name), "preferences.json")

    private companion object {
        /** 版本 1 的文件：包含已删除的固定入口字段。 */
        private val VERSION_ONE_DOCUMENT: String =
            """
            {
              "version": 1,
              "themeMode": "dark",
              "dynamicColor": false,
              "appLockEnabled": true,
              "appLockTimeoutSeconds": 300,
              "pinnedAreaIds": ["system", "monitor"]
            }
            """.trimIndent()

        /** 版本 2 的文件：保留主题与首页布局，没有底栏字段。 */
        private val VERSION_TWO_DOCUMENT: String =
            """
            {
              "version": 2,
              "themeMode": "dark",
              "dynamicColor": false,
              "appLockEnabled": true,
              "appLockTimeoutSeconds": 300,
              "homeModuleIds": ["plugins", "system"],
              "hiddenModuleIds": ["config"],
              "homeCardIds": ["news"],
              "hiddenCardIds": ["instance-status"]
            }
            """.trimIndent()
    }
}
