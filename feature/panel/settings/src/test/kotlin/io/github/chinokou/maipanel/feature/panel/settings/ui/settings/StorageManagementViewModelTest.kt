package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.data.storage.StorageExportFormat
import io.github.chinokou.maipanel.core.data.storage.StorageRetentionCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.InMemoryProfileStore
import io.github.chinokou.maipanel.core.testing.InMemoryStorageDomainHandler
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.ui.storage.StorageDomainUiSpec
import io.github.chinokou.maipanel.feature.panel.settings.R
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StorageManagementViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun groupsOverviewFiltersDefaultSelectsExcludesExportsMultiFormatAndAutoVacuums() =
        runTest {
            val clock = FakeClock(Instant.parse("2026-11-26T10:00:00Z"))
            val profileA = profile("bot-a", "Alpha")
            val profileB = profile("bot-b", "Beta")
            val profileStore = InMemoryProfileStore()
            profileStore.upsert(profileA)
            profileStore.upsert(profileB)
            profileStore.setCurrent(profileA.id)

            val preferencesStore = InMemoryPreferencesStore()
            val vacuumCalls = AtomicInteger(0)
            var currentDbBytes = 16_384L

            val deviceHandler =
                InMemoryStorageDomainHandler(
                    domainId = PanelLogStore.DOMAIN_ID,
                    scope = StorageScopeKind.Device,
                    capabilities =
                        StorageRetentionCapabilities(
                            supportsToggle = false,
                            allowedRetentionDays = listOf(7, 30),
                            allowedMaxCounts = listOf(100, 500),
                            defaultPolicy = DomainStoragePolicy(enabled = true, retentionDays = 30, maxCount = 500),
                        ),
                )
            val profileHandler =
                InMemoryStorageDomainHandler(
                    domainId = StorageDomainIds.APP_LOGS,
                    scope = StorageScopeKind.PerProfile,
                    capabilities = StorageRetentionCapabilities(supportsToggle = true),
                )
            deviceHandler.seed(profileId = null, summary = "startup ok", timestampEpochMillis = 1_000L)
            repeat(60) { index ->
                profileHandler.seed(
                    profileId = profileA.id,
                    summary = if (index < 2) "timeout failure $index" else "event-$index",
                    badge = if (index < 2) "ERROR" else "INFO",
                    timestampEpochMillis = 10_000L + index * 1_000L,
                )
            }
            profileHandler.seed(profileId = profileB.id, summary = "beta row", timestampEpochMillis = 2_000L)

            val viewModel =
                LocalStorageViewModel(
                    registry =
                        StorageDomainRegistry(
                            databaseSizeProvider = { currentDbBytes },
                            vacuumAction = {
                                vacuumCalls.incrementAndGet()
                                currentDbBytes = 10_240L
                            },
                            handlers = setOf(deviceHandler, profileHandler),
                        ),
                    uiSpecs =
                        setOf(
                            StorageDomainUiSpec(
                                domainId = PanelLogStore.DOMAIN_ID,
                                titleRes = R.string.panel_logs_title,
                                summaryRes = R.string.panel_logs_summary,
                                icon = MaiIcons.BotSettings.debug,
                                order = 10,
                            ),
                            StorageDomainUiSpec(
                                domainId = StorageDomainIds.APP_LOGS,
                                titleRes = R.string.storage_title,
                                summaryRes = R.string.storage_summary,
                                icon = MaiIcons.Domain.logs,
                                order = 20,
                            ),
                        ),
                    profileStore = profileStore,
                    preferencesStore = preferencesStore,
                    appVersion = AppVersion(name = "0.2.0", code = 20L),
                    clock = clock,
                    dispatchers =
                        FakeAppDispatchers(
                            io = mainDispatcherRule.testDispatcher,
                            default = mainDispatcherRule.testDispatcher,
                        ),
                )

            viewModel.bindInitialDestination(profileId = null, domainId = null, query = "")
            val overview = viewModel.state.value
            assertFalse(overview.loadingOverview)
            assertEquals(1, overview.deviceItems.size)
            assertEquals(2, overview.profileGroups.size)
            assertEquals(16_384L, overview.databaseSizeBytes)
            assertEquals(62, overview.totalRecordCount)

            viewModel.vacuumDatabase()
            assertEquals(1, vacuumCalls.get())
            val vacuumResult = viewModel.state.value.vacuumState
            assertEquals(StorageVacuumPhase.Succeeded, vacuumResult.phase)
            assertEquals(16_384L, vacuumResult.sizeBeforeBytes)
            assertEquals(10_240L, vacuumResult.sizeAfterBytes)
            assertEquals(6_144L, vacuumResult.reclaimedBytes)
            assertEquals(1L, vacuumResult.token)
            viewModel.dismissVacuumFeedback()
            assertEquals(StorageVacuumPhase.Idle, viewModel.state.value.vacuumState.phase)

            viewModel.selectProfileFilter(profileB.id.value)
            assertEquals(
                listOf("bot-b"),
                viewModel.state.value.profileGroups
                    .map { it.profileId },
            )
            viewModel.selectProfileFilter(null)

            val alphaHistoryItem =
                viewModel.state.value.items
                    .first { it.domainId == StorageDomainIds.APP_LOGS && it.profileId == "bot-a" }
            viewModel.openDomain(alphaHistoryItem)
            val page1 = viewModel.state.value.activeDetail
            assertNotNull(page1)
            assertEquals(60, page1.totalCount)
            assertEquals(60, page1.selectedCount)
            assertTrue(page1.isFullDomainSelected)
            assertEquals(2, page1.pageCount)
            assertEquals(50, page1.records.size)

            viewModel.nextPage()
            val page2 = viewModel.state.value.activeDetail
            assertNotNull(page2)
            assertEquals(1, page2.pageIndex)
            assertEquals(10, page2.records.size)

            // 筛选后默认全选匹配结果，支持单条反选排除
            viewModel.updateSearchQuery("timeout")
            viewModel.toggleBadgeFilter("ERROR")
            viewModel.setTimeRange(TimeRangeFilter.Custom(startEpochMillis = 10_000L, endEpochMillis = 12_000L))
            val filtered = viewModel.state.value.activeDetail
            assertNotNull(filtered)
            assertEquals(2, filtered.matchingCount)
            assertEquals(2, filtered.selectedCount)

            val seqKeep = filtered.records.first().seq
            viewModel.toggleRecordIncluded(seqKeep)
            assertEquals(
                1,
                viewModel.state.value.activeDetail
                    ?.selectedCount,
            )

            val jsonlExport =
                viewModel.prepareExport(
                    format = StorageExportFormat.JsonLines,
                    domainTitle = "麦麦运行日志",
                    timeRangeLabel = "自定义",
                )
            assertNotNull(jsonlExport)
            assertEquals(1, jsonlExport.recordCount)
            assertTrue(jsonlExport.suggestedFileName.endsWith(".jsonl"))
            assertEquals("application/x-ndjson", jsonlExport.mimeType)
            val jsonlLines = jsonlExport.lines.toList()
            assertEquals(2, jsonlLines.size)
            assertTrue(jsonlLines.first().contains("\"export_meta\""))

            val csvExport =
                viewModel.prepareExport(
                    format = StorageExportFormat.Csv,
                    domainTitle = "麦麦运行日志",
                    timeRangeLabel = "自定义",
                )
            assertNotNull(csvExport)
            assertTrue(csvExport.suggestedFileName.endsWith(".csv"))
            assertEquals("text/csv", csvExport.mimeType)

            // 删除筛选并选中的 1 条，被反选排除的那 1 条保留下来
            val deletedFiltered = viewModel.deleteSelectedMatching()
            assertEquals(1, deletedFiltered)
            val afterFilteredDelete = viewModel.state.value.activeDetail
            assertNotNull(afterFilteredDelete)
            assertEquals(59, afterFilteredDelete.totalCount)
            assertEquals(1, afterFilteredDelete.matchingCount)

            viewModel.resetAllFilters()
            viewModel.setRetentionDays(14)
            viewModel.setMaxCount(20_000)
            viewModel.setPolicyEnabled(false)
            val savedPolicy = preferencesStore.preferences.first().policyFor(StorageDomainIds.APP_LOGS)
            assertFalse(savedPolicy.enabled)
            assertEquals(14, savedPolicy.retentionDays)
            assertEquals(20_000, savedPolicy.maxCount)
            assertTrue(profileHandler.appliedPolicies.any { (id, policy) -> id == profileA.id && policy == savedPolicy })

            // 无筛选全选删除等价于清空该域，并自动触发 VACUUM
            val vacuumBeforeClear = vacuumCalls.get()
            val clearedCount = viewModel.deleteSelectedMatching()
            assertEquals(59, clearedCount)
            assertEquals(
                0,
                viewModel.state.value.activeDetail
                    ?.totalCount,
            )
            assertEquals(vacuumBeforeClear + 1, vacuumCalls.get())

            viewModel.closeDetail()
        }

    @Test
    fun directNavigationTargetBindsInitialDomainAndQuery() =
        runTest {
            val profile = profile("bot-main", "Main")
            val profileStore = InMemoryProfileStore()
            profileStore.upsert(profile)
            val handler = InMemoryStorageDomainHandler(domainId = StorageDomainIds.APP_LOGS, scope = StorageScopeKind.PerProfile)
            handler.seed(profile.id, summary = "network timeout error")
            handler.seed(profile.id, summary = "normal heartbeat")

            val viewModel =
                LocalStorageViewModel(
                    registry =
                        StorageDomainRegistry(
                            databaseSizeProvider = { 8_192L },
                            vacuumAction = {},
                            handlers = setOf(handler),
                        ),
                    uiSpecs = emptySet(),
                    profileStore = profileStore,
                    preferencesStore = InMemoryPreferencesStore(),
                    appVersion = AppVersion(name = "0.2.0", code = 20L),
                    clock = FakeClock(Instant.parse("2026-11-26T10:00:00Z")),
                    dispatchers =
                        FakeAppDispatchers(
                            io = mainDispatcherRule.testDispatcher,
                            default = mainDispatcherRule.testDispatcher,
                        ),
                )

            viewModel.bindInitialDestination(
                profileId = "bot-main",
                domainId = StorageDomainIds.APP_LOGS,
                query = "timeout",
            )
            val detail = viewModel.state.value.activeDetail
            assertNotNull(detail)
            assertEquals(StorageDomainIds.APP_LOGS, detail.target.domainId)
            assertEquals("bot-main", detail.target.profileId)
            assertEquals("timeout", detail.filter.query)
            assertEquals(1, detail.matchingCount)
            assertEquals(1, detail.selectedCount)
            assertEquals(2, detail.totalCount)
        }

    @Test
    fun missingDomainTargetStaysSafelyOnOverviewWithoutCrash() =
        runTest {
            val viewModel =
                LocalStorageViewModel(
                    registry =
                        StorageDomainRegistry(
                            databaseSizeProvider = { 0L },
                            vacuumAction = {},
                            handlers = emptySet(),
                        ),
                    uiSpecs = emptySet(),
                    profileStore = InMemoryProfileStore(),
                    preferencesStore = InMemoryPreferencesStore(),
                    appVersion = AppVersion(name = "0.2.0", code = 20L),
                    clock = FakeClock(Instant.parse("2026-11-26T10:00:00Z")),
                    dispatchers =
                        FakeAppDispatchers(
                            io = mainDispatcherRule.testDispatcher,
                            default = mainDispatcherRule.testDispatcher,
                        ),
                )
            viewModel.bindInitialDestination(
                profileId = "bot-main",
                domainId = "unregistered_feature_domain",
                query = "",
            )
            assertFalse(viewModel.state.value.loadingOverview)
            assertNull(viewModel.state.value.activeDetail)
        }

    private fun profile(
        id: String,
        name: String,
    ): BackendProfile =
        BackendProfile(
            id = ProfileId(id),
            displayName = name,
            endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
            trustPolicy = TrustPolicy.System,
            cleartextAcknowledged = true,
        )
}
