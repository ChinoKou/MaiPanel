package io.github.chinokou.maipanel.core.data.database

import androidx.room3.migration.Migration
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntity
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventBadges
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntity
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTab
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTabEntity
import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfig
import io.github.chinokou.maipanel.core.data.apps.learning.RoomAppLearningConfigStore
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogEntity
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogEntry
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfig
import io.github.chinokou.maipanel.core.data.apps.memory.RoomAppMemoryConfigStore
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.RoomProfileStore
import io.github.chinokou.maipanel.core.data.panel.home.NotificationEntity
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import io.github.chinokou.maipanel.core.data.panel.settings.DefaultUpdateMirrors
import io.github.chinokou.maipanel.core.data.panel.settings.RoomPreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.RoomUpdateMirrorStore
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Room 3 单库 Schema、外键级联、WAL 并发池、崩溃短超时、VACUUM 与迁移链校验测试（docs/ARCHITECTURE.md §8）。 */
class MaiPanelDatabaseTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun migrationChainValidationAcceptsContinuousChainAndRejectsGapsOrSkips() {
        MaiPanelMigrations.validateChain()
        val m1To2 =
            object : Migration(1, 2) {
                override suspend fun migrate(connection: SQLiteConnection) = Unit
            }
        val m2To3 =
            object : Migration(2, 3) {
                override suspend fun migrate(connection: SQLiteConnection) = Unit
            }
        val m1To3 =
            object : Migration(1, 3) {
                override suspend fun migrate(connection: SQLiteConnection) = Unit
            }
        MaiPanelMigrations.validateChain(currentVersion = 3, migrations = listOf(m2To3, m1To2))

        assertFailsWith<IllegalArgumentException> {
            MaiPanelMigrations.validateChain(currentVersion = 3, migrations = listOf(m1To2))
        }
        assertFailsWith<IllegalArgumentException> {
            MaiPanelMigrations.validateChain(currentVersion = 3, migrations = listOf(m1To3, m2To3))
        }
        assertFailsWith<IllegalArgumentException> {
            MaiPanelMigrations.validateChain(currentVersion = 0, migrations = emptyList())
        }
    }

    @Test
    fun freshInitializationCreatesAllEighteenTablesAndForeignKeyCascadesWork(): Unit =
        runBlocking {
            val dir: Path = tempFolder.newFolder("fresh").toPath()
            TestMaiPanelDatabase.create(dir).use { db ->
                assertEquals(MaiPanelMigrations.CURRENT_VERSION, db.schemaVersion())
                assertEquals("ok", readSingleText(db, "PRAGMA integrity_check"))
                assertTrue(readForeignKeyViolations(db).isEmpty())

                val tables: Set<String> = readUserTables(db)
                val expectedTables: Set<String> =
                    setOf(
                        DatabaseTables.PANEL_CONNECTION_PROFILES,
                        DatabaseTables.PANEL_SETTINGS_GENERAL,
                        DatabaseTables.PANEL_HOME_LAYOUT,
                        DatabaseTables.PANEL_SETTINGS_STORAGE_POLICIES,
                        DatabaseTables.PANEL_SETTINGS_NOTIFICATION_CHANNELS,
                        DatabaseTables.PANEL_SETTINGS_BACKGROUND_SUBSCRIPTIONS,
                        DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS,
                        DatabaseTables.PANEL_HOME_NOTIFICATIONS,
                        DatabaseTables.PANEL_LOGS_ENTRIES,
                        DatabaseTables.PANEL_LOGS_CONFIG,
                        DatabaseTables.APP_LOGS_ENTRIES,
                        DatabaseTables.APP_LOGS_CONFIG,
                        DatabaseTables.APP_CHAT_MESSAGES,
                        DatabaseTables.APP_CHAT_VIRTUAL_TABS,
                        DatabaseTables.APP_CHAT_OBSERVE_EVENTS,
                        DatabaseTables.APP_CHAT_CONFIG,
                        DatabaseTables.APP_REASONING_CONFIG,
                        DatabaseTables.APP_LEARNING_CONFIG,
                        DatabaseTables.APP_MEMORY_CONFIG,
                    )
                assertTrue(expectedTables.all { table -> table in tables }, "缺少预期表：$tables")

                val profileStore = RoomProfileStore(db)
                val profile =
                    BackendProfile(
                        id = ProfileId("p1"),
                        displayName = "Alpha",
                        endpoint = ServerEndpoint(Scheme.Https, "alpha.local", 8001, ""),
                        trustPolicy = TrustPolicy.PinnedCertificate(ByteArray(32) { idx -> idx.toByte() }),
                        cleartextAcknowledged = false,
                        accessToken = Secret.of("tok-1"),
                        autoLogin = true,
                    )
                profileStore.upsert(profile)
                profileStore.setCurrent(profile.id)

                db.room.appLogDao().insertAll(
                    listOf(
                        AppLogEntity.fromEntry(
                            profileId = "p1",
                            entry =
                                AppLogEntry(
                                    id = "l1",
                                    timestamp = "2026-11-25 12:00:00",
                                    level = "INFO",
                                    module = "core",
                                    message = "hello",
                                    recordedAtEpochMillis = 2_000L,
                                ),
                        ),
                    ),
                )
                db.room.appChatMessageDao().insertAll(
                    listOf(
                        AppChatMessageEntity.fromEntry(
                            profileId = "p1",
                            entry =
                                AppChatMessageEntry(
                                    tabId = "webui-default",
                                    serverMessageId = "m-1",
                                    role = AppChatMessageRoles.BOT,
                                    senderName = "麦麦",
                                    content = "你好",
                                    eventTimeEpochMillis = 2_500L,
                                ),
                        ),
                    ),
                )
                db.room.appChatVirtualTabDao().upsert(
                    AppChatVirtualTabEntity.fromDomain(
                        profileId = "p1",
                        tab =
                            AppChatVirtualTab(
                                id = "vt-1",
                                label = "测试群",
                                platform = "qq",
                                personId = "person-1",
                                userId = "1001",
                                userName = "路人",
                                groupName = "测试群",
                            ),
                    ),
                )
                db.room.appChatObserveEventDao().insertAll(
                    listOf(
                        AppChatObserveEventEntity.fromEntry(
                            profileId = "p1",
                            entry =
                                AppChatObserveEventEntry(
                                    sessionId = "s-1",
                                    sessionName = "测试群",
                                    serverEventId = 10L,
                                    eventType = "planner.finalized",
                                    runId = "r-1",
                                    cycleId = 1,
                                    badge = AppChatObserveEventBadges.PLANNER,
                                    summary = "完成规划",
                                    eventTimeEpochMillis = 2_800L,
                                ),
                        ),
                    ),
                )
                db.room.notificationDao().upsert(
                    NotificationEntity(
                        id = "n-profile",
                        channelId = "logs_error",
                        profileId = "p1",
                        title = "Profile alert",
                        body = "Body",
                        timestampMillis = 3_000L,
                    ),
                )
                db.room.notificationDao().upsert(
                    NotificationEntity(
                        id = "n-device",
                        channelId = "system_crash",
                        profileId = null,
                        title = "Device alert",
                        body = "Body",
                        timestampMillis = 4_000L,
                    ),
                )

                profileStore.delete(ProfileId("p1"))

                assertEquals(0, db.room.appLogDao().countAll("p1"))
                assertEquals(0, db.room.appChatMessageDao().countAll("p1"))
                assertTrue(
                    db.room
                        .appChatVirtualTabDao()
                        .listForProfile("p1")
                        .isEmpty(),
                )
                assertEquals(0, db.room.appChatObserveEventDao().countAll("p1"))
                assertEquals(1, db.room.notificationDao().countAll())
                assertNull(db.room.panelSettingsDao().getCurrentProfileId())
                assertTrue(readForeignKeyViolations(db).isEmpty())
            }
        }

    @Test
    fun migratesFromV1ToV2PreservingProfilesAndSeedingAppConfigs(): Unit =
        runBlocking {
            val dir: Path = tempFolder.newFolder("migrate-v1-v2").toPath()
            val dbFile: Path = dir.resolve(MaiPanelDatabase.DEFAULT_FILE_NAME)
            val schemaV1Path: Path =
                Path.of(
                    "schemas",
                    "io.github.chinokou.maipanel.core.data.database.MaiPanelRoomDatabase",
                    "1.json",
                )
            assertTrue(Files.exists(schemaV1Path), "缺少 v1 schema 文件：$schemaV1Path")
            val schemaRoot = Json.parseToJsonElement(Files.readString(schemaV1Path)).jsonObject
            val dbSpec = requireNotNull(schemaRoot["database"]).jsonObject

            BundledSQLiteDriver().open(dbFile.toAbsolutePath().toString()).use { conn ->
                val entities = requireNotNull(dbSpec["entities"]).jsonArray
                for (entityElement in entities) {
                    val entityObj = entityElement.jsonObject
                    val tableName: String = requireNotNull(entityObj["tableName"]).jsonPrimitive.content
                    val createSql: String =
                        requireNotNull(entityObj["createSql"]).jsonPrimitive.content.replace("\${TABLE_NAME}", tableName)
                    conn.execSQL(createSql)
                    val indices = entityObj["indices"]?.jsonArray.orEmpty()
                    for (indexElement in indices) {
                        val indexSql: String =
                            requireNotNull(indexElement.jsonObject["createSql"])
                                .jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                        conn.execSQL(indexSql)
                    }
                }
                val setupQueries = dbSpec["setupQueries"]?.jsonArray.orEmpty()
                for (queryElement in setupQueries) {
                    conn.execSQL(queryElement.jsonPrimitive.content)
                }
                conn.execSQL(
                    """
                    INSERT INTO ${DatabaseTables.PANEL_CONNECTION_PROFILES} (
                        id, display_name, scheme, host, port, base_path, trust_policy,
                        cleartext_acknowledged, auto_login, connection_type, bridge_peers_json,
                        sort_order, created_at_ms, updated_at_ms
                    ) VALUES (
                        'legacy-p1', 'Legacy Bot', 'Http', '127.0.0.1', 8001, '', 'System',
                        1, 0, 'Direct', '[]', 0, 1000, 1000
                    )
                    """.trimIndent(),
                )
                conn.execSQL("PRAGMA user_version = 1")
            }

            TestMaiPanelDatabase.create(dir).use { db ->
                assertEquals(MaiPanelMigrations.CURRENT_VERSION, db.schemaVersion())
                assertEquals("ok", readSingleText(db, "PRAGMA integrity_check"))
                assertTrue(readForeignKeyViolations(db).isEmpty())

                val profileStore = RoomProfileStore(db)
                val migratedProfile = profileStore.profiles.first().singleOrNull { it.id == ProfileId("legacy-p1") }
                assertNotNull(migratedProfile)
                assertEquals("Legacy Bot", migratedProfile.displayName)

                assertEquals(AppLearningConfig(), RoomAppLearningConfigStore(db).config.first())
                assertEquals(AppMemoryConfig(), RoomAppMemoryConfigStore(db).config.first())
                assertEquals(DefaultUpdateMirrors.BUILT_IN, RoomUpdateMirrorStore(db).list())
                assertTrue(RoomPreferencesStore(db).preferences.first().autoCheckUpdatesEnabled)
            }
        }

    @Test
    fun downgradeVersionFailsImmediatelyWithoutDestructiveReset(): Unit =
        runBlocking {
            val dir: Path = tempFolder.newFolder("downgrade").toPath()
            val dbFile: Path = dir.resolve(MaiPanelDatabase.DEFAULT_FILE_NAME)
            TestMaiPanelDatabase.create(dir).use { db ->
                assertEquals(MaiPanelMigrations.CURRENT_VERSION, db.schemaVersion())
            }
            BundledSQLiteDriver().open(dbFile.toAbsolutePath().toString()).use { conn ->
                conn.execSQL("PRAGMA user_version = 99")
            }
            TestMaiPanelDatabase.create(dir).use { reopened ->
                assertFailsWith<IllegalStateException> {
                    reopened.schemaVersion()
                }
            }
        }

    @Test
    fun walPoolHandlesConcurrentReadsWritesCancellationVacuumAndCrashTimeout(): Unit =
        runBlocking {
            val dir: Path = tempFolder.newFolder("concurrent").toPath()
            TestMaiPanelDatabase.create(directory = dir, maxReaders = 2).use { db ->
                assertEquals("wal", readSingleText(db, "PRAGMA journal_mode").lowercase())
                val profileStore = RoomProfileStore(db)
                profileStore.upsert(
                    BackendProfile(
                        id = ProfileId("p1"),
                        displayName = "Bot",
                        endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                    ),
                )

                val writers =
                    (1..8).map { worker ->
                        async(Dispatchers.IO) {
                            repeat(10) { step ->
                                db.room.appLogDao().insertAll(
                                    listOf(
                                        AppLogEntity.fromEntry(
                                            profileId = "p1",
                                            entry =
                                                AppLogEntry(
                                                    id = "w$worker-$step",
                                                    timestamp = "2026-11-25 12:00:00",
                                                    level = "INFO",
                                                    module = "core",
                                                    message = "msg-$worker-$step",
                                                    recordedAtEpochMillis = 2_000L + step,
                                                ),
                                        ),
                                    ),
                                )
                            }
                        }
                    }
                val readers =
                    (1..16).map {
                        async(Dispatchers.IO) {
                            repeat(10) {
                                db.room.useReaderConnection { transactor ->
                                    transactor.usePrepared(
                                        "SELECT COUNT(*) FROM ${DatabaseTables.APP_LOGS_ENTRIES}",
                                    ) { stmt ->
                                        assertTrue(stmt.step())
                                        assertTrue(stmt.getLong(0) >= 0L)
                                    }
                                }
                            }
                        }
                    }
                writers.awaitAll()
                readers.awaitAll()
                assertEquals(80, db.room.appLogDao().countAll("p1"))

                // 验证读协程中途取消不会泄漏连接池名额。
                val started = CompletableDeferred<Unit>()
                val cancelledRead =
                    launch(Dispatchers.IO) {
                        db.room.useReaderConnection {
                            started.complete(Unit)
                            throw CancellationException("simulated cancel")
                        }
                    }
                started.await()
                cancelledRead.join()
                val afterCancel =
                    (1..4)
                        .map {
                            async(Dispatchers.IO) {
                                db.room.appLogDao().countAll("p1")
                            }
                        }.awaitAll()
                assertTrue(afterCancel.all { count -> count == 80 })

                // 验证崩溃同步短超时写入：写事务持锁时短超时立即放弃，解锁后成功写入。
                val holdingLock = CompletableDeferred<Unit>()
                val releaseLock = CompletableDeferred<Unit>()
                val blocker =
                    launch(Dispatchers.IO) {
                        db.room.useWriterConnection { transactor ->
                            transactor.withTransaction(androidx.room3.Transactor.SQLiteTransactionType.IMMEDIATE) {
                                holdingLock.complete(Unit)
                                releaseLock.await()
                            }
                        }
                    }
                holdingLock.await()
                val blocked: Boolean =
                    db.tryInsertCrashBlocking(
                        entry =
                            PanelLogEntry(
                                id = "c1",
                                level = "CRITICAL",
                                timestampEpochMillis = 1L,
                                message = "blocked",
                                isCrash = true,
                            ),
                        timeoutMillis = 30L,
                    )
                assertFalse(blocked)
                releaseLock.complete(Unit)
                blocker.join()

                val saved: Boolean =
                    db.tryInsertCrashBlocking(
                        entry =
                            PanelLogEntry(
                                id = "c2",
                                level = "CRITICAL",
                                timestampEpochMillis = 2L,
                                message = "saved",
                                isCrash = true,
                            ),
                        timeoutMillis = 200L,
                    )
                assertTrue(saved)
                assertEquals(1, db.room.panelLogDao().countAll())

                db.vacuum()
                assertTrue(db.databaseSizeBytes() > 0L)
                assertEquals(80, db.room.appLogDao().countAll("p1"))
            }
        }

    @Test
    fun inMemoryDatabaseSupportsBasicReadWrite(): Unit =
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                assertEquals(0L, db.databaseSizeBytes())
                assertEquals(MaiPanelMigrations.CURRENT_VERSION, db.schemaVersion())
                val store = RoomProfileStore(db)
                store.upsert(
                    BackendProfile(
                        id = ProfileId("mem-1"),
                        displayName = "Mem",
                        endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                    ),
                )
                assertEquals(
                    1,
                    db.room
                        .profileDao()
                        .exists("mem-1")
                        .let { if (it) 1 else 0 },
                )
            }
        }

    private suspend fun readSingleText(
        db: MaiPanelDatabase,
        sql: String,
    ): String =
        db.room.useReaderConnection { transactor ->
            transactor.usePrepared(sql) { stmt ->
                check(stmt.step()) { "查询未返回结果：$sql" }
                stmt.getText(0)
            }
        }

    private suspend fun readUserTables(db: MaiPanelDatabase): Set<String> =
        db.room.useReaderConnection { transactor ->
            transactor.usePrepared("SELECT name FROM sqlite_master WHERE type = 'table'") { stmt ->
                val result: MutableSet<String> = HashSet()
                while (stmt.step()) {
                    result += stmt.getText(0)
                }
                result
            }
        }

    private suspend fun readForeignKeyViolations(db: MaiPanelDatabase): List<String> =
        db.room.useReaderConnection { transactor ->
            transactor.usePrepared("PRAGMA foreign_key_check") { stmt ->
                val violations: MutableList<String> = mutableListOf()
                while (stmt.step()) {
                    violations += "${stmt.getText(0)}(row=${stmt.getLong(1)})->${stmt.getText(2)}"
                }
                violations
            }
        }
}
