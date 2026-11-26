package io.github.chinokou.maipanel.core.data.storage

import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStorageDomainHandler
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.RoomNotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStorageDomainHandler
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.panel.logs.RoomPanelLogStore
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.InMemoryStorageDomainHandler
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 统一存储域注册表在单库 Room 3 上的域汇总、检视删除、空间统计与 VACUUM 测试（docs/ARCHITECTURE.md §8）。 */
class StorageDomainRegistryTest {
    @get:Rule
    val temp: TemporaryFolder = TemporaryFolder()

    @Test
    fun listsRegisteredDomainsSupportsCrudAndVacuumsSingleDatabase() {
        runBlocking {
            val dir = temp.newFolder("registry").toPath()
            val profile =
                BackendProfile(
                    id = ProfileId("bot-alpha"),
                    displayName = "Alpha",
                    endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = true,
                )

            TestMaiPanelDatabase.create(dir).use { db ->
                RoomPanelLogStore(db, clock = { 1_000L }, batchCoalesceMillis = 0L).use { panelLogStore ->
                    val inboxStore = RoomNotificationInboxStore(db)
                    val perProfileHandler =
                        InMemoryStorageDomainHandler(
                            domainId = StorageDomainIds.APP_LOGS,
                            scope = StorageScopeKind.PerProfile,
                        )

                    panelLogStore.record("INFO", "boot ok")
                    inboxStore.record(
                        StoredNotificationEntry(
                            id = "n1",
                            channelId = "system_crash",
                            title = "Notice",
                            body = "detail line",
                            timestampEpochMillis = 2_000L,
                        ),
                    )
                    val seq = perProfileHandler.seed(profile.id, summary = "profile event")

                    val registry =
                        StorageDomainRegistry(
                            database = db,
                            handlers =
                                setOf(
                                    PanelLogStorageDomainHandler(panelLogStore),
                                    NotificationInboxStorageDomainHandler(inboxStore),
                                    perProfileHandler,
                                ),
                        )

                    val summaries = registry.listSummaries(listOf(profile), selectedProfileId = profile.id)
                    assertEquals(3, summaries.size)
                    assertEquals(1, summaries.single { it.domainId == PanelLogStore.DOMAIN_ID }.recordCount)
                    assertEquals(1, summaries.single { it.domainId == NotificationInboxStore.DOMAIN_ID }.recordCount)
                    assertEquals(1, summaries.single { it.domainId == StorageDomainIds.APP_LOGS }.recordCount)
                    assertTrue(registry.databaseSizeBytes() > 0L)

                    assertEquals(
                        1,
                        registry.deleteRecords(StorageDomainIds.APP_LOGS, StorageScopeKind.PerProfile, profile.id, setOf(seq)),
                    )
                    assertEquals(0, registry.countRecords(StorageDomainIds.APP_LOGS, StorageScopeKind.PerProfile, profile.id))

                    registry.clearDomain(PanelLogStore.DOMAIN_ID, StorageScopeKind.Device, null)
                    assertEquals(0, registry.countRecords(PanelLogStore.DOMAIN_ID, StorageScopeKind.Device, null))

                    registry.vacuum()
                    assertTrue(registry.databaseSizeBytes() > 0L)
                    assertNull(registry.findSummary("missing_module_domain", StorageScopeKind.Device, null))
                }
            }
        }
    }
}
