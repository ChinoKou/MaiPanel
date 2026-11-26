package io.github.chinokou.maipanel.feature.apps.logs.data

import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.InMemoryAppLogStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LogsStorageDomainHandlerTest {
    @Test
    fun integratesWithStorageDomainRegistryForSearchDeleteExportAndRetention() =
        runTest {
            val clock = FakeClock(Instant.parse("2026-11-23T12:00:00Z"))
            val nowMillis = clock.now().toEpochMilli()
            val profileId = ProfileId("bot-alpha")
            val store = InMemoryAppLogStore(clock)
            val handler = LogsStorageDomainHandler(appLogStore = store)
            val policy = DomainStoragePolicy(enabled = true, retentionDays = 7, maxCount = 50)

            assertTrue(
                store.appendLive(
                    profileId,
                    StoredLogEntry(
                        id = "live-1",
                        timestamp = "2026-11-23 19:59:00",
                        level = "info",
                        module = "replyer",
                        message = "首条实时日志",
                        recordedAtEpochMillis = nowMillis - 60_000L,
                    ),
                    policy,
                ),
            )
            assertFalse(
                store.appendLive(
                    profileId,
                    StoredLogEntry(
                        id = "live-1",
                        timestamp = "2026-11-23 19:59:00",
                        level = "info",
                        module = "replyer",
                        message = "首条实时日志",
                        recordedAtEpochMillis = nowMillis - 60_000L,
                    ),
                    policy,
                ),
            )
            val merged =
                store.mergeSnapshot(
                    profileId,
                    listOf(
                        StoredLogEntry(
                            id = "snap-dup",
                            timestamp = "2026-11-23 19:59:00",
                            level = "INFO",
                            module = "replyer",
                            message = "首条实时日志",
                            recordedAtEpochMillis = nowMillis - 60_000L,
                        ),
                        StoredLogEntry(
                            id = "snap-new",
                            timestamp = "2026-11-23 19:59:30",
                            level = "ERROR",
                            module = "llm_api",
                            message = "模型请求失败",
                            recordedAtEpochMillis = nowMillis - 30_000L,
                        ),
                    ),
                    policy,
                )
            assertEquals(1, merged)

            val registry =
                StorageDomainRegistry(
                    databaseSizeProvider = { 4_096L },
                    vacuumAction = {},
                    handlers = setOf(handler),
                )
            val profile =
                BackendProfile(
                    id = profileId,
                    displayName = "Alpha",
                    endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = true,
                )
            val summary = registry.listSummaries(listOf(profile), profileId).single()
            assertEquals(LogsConstants.STORAGE_DOMAIN_ID, summary.domainId)
            assertEquals(StorageScopeKind.PerProfile, summary.scope)
            assertEquals(profileId, summary.profileId)
            assertEquals(2, summary.recordCount)

            val records =
                registry.queryRecords(
                    LogsConstants.STORAGE_DOMAIN_ID,
                    StorageScopeKind.PerProfile,
                    profileId,
                    filter = StorageRecordFilter(query = "失败"),
                )
            assertEquals(1, records.size)
            assertEquals("ERROR", records.single().badge)

            val exported =
                registry.exportRecords(
                    LogsConstants.STORAGE_DOMAIN_ID,
                    StorageScopeKind.PerProfile,
                    profileId,
                    filter = StorageRecordFilter(),
                )
            assertEquals(2, exported.size)

            val deleted =
                registry.deleteMatching(
                    LogsConstants.STORAGE_DOMAIN_ID,
                    StorageScopeKind.PerProfile,
                    profileId,
                    filter = StorageRecordFilter(query = "失败"),
                )
            assertEquals(1, deleted)
            assertEquals(1, store.observeEntries(profileId).first().size)

            clock.advanceBy(Duration.ofDays(8))
            registry.applyPolicy(LogsConstants.STORAGE_DOMAIN_ID, StorageScopeKind.PerProfile, profileId, policy)
            assertTrue(store.currentEntries(profileId).isEmpty())
        }
}
