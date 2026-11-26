package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.TimeRangeBounds
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.common.time.resolveBounds
import io.github.chinokou.maipanel.core.common.time.toCanonicalLabel
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.data.storage.StorageDomainSummary
import io.github.chinokou.maipanel.core.data.storage.StorageExportFormat
import io.github.chinokou.maipanel.core.data.storage.StorageExportFormatter
import io.github.chinokou.maipanel.core.data.storage.StorageExportMetadata
import io.github.chinokou.maipanel.core.data.storage.StorageExportRecord
import io.github.chinokou.maipanel.core.data.storage.StorageFilterCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageRecordView
import io.github.chinokou.maipanel.core.data.storage.StorageRetentionCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.ui.storage.StorageDomainUiSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import javax.inject.Inject

/** 统一存储域概览列表中的单条展示项。 */
internal data class StorageDomainItemUi(
    val domainId: String,
    val scope: StorageScopeKind,
    val profileId: String?,
    val profileDisplayName: String?,
    val profileEndpoint: String?,
    @param:StringRes val titleRes: Int?,
    @param:StringRes val summaryRes: Int?,
    val icon: MaiIconRef,
    val order: Int,
    val recordCount: Int,
    val capabilities: StorageRetentionCapabilities,
    val policy: DomainStoragePolicy,
) {
    val stableKey: String
        get() = "$domainId|${scope.name}|${profileId.orEmpty()}"
}

/** 按实例分组展示的存储域卡片数据。 */
internal data class StorageProfileGroupUi(
    val profileId: String,
    val displayName: String,
    val endpoint: String?,
    val domains: List<StorageDomainItemUi>,
)

/** 详情视图对应的目标标识。 */
internal data class StorageTargetKey(
    val domainId: String,
    val scope: StorageScopeKind,
    val profileId: String?,
)

/** 详情页的筛选条件输入状态。 */
internal data class StorageDetailFilterState(
    val query: String = "",
    val timeRange: TimeRangeFilter = TimeRangeFilter.All,
    val selectedBadges: Set<String> = emptySet(),
    val selectedStateFilter: String? = null,
) {
    val hasActiveFilters: Boolean
        get() =
            query.isNotBlank() ||
                timeRange != TimeRangeFilter.All ||
                selectedBadges.isNotEmpty() ||
                !selectedStateFilter.isNullOrBlank()
}

/** 导出弹窗实时预览数据。 */
internal data class StorageExportPreview(
    val suggestedFileName: String,
    val recordCount: Int,
    val actualTimeSpan: StorageTimeSpan?,
)

/** 已构建好的待写出结构化导出载荷。 */
internal data class PreparedStorageExport(
    val suggestedFileName: String,
    val mimeType: String,
    val recordCount: Int,
    val lines: Sequence<String>,
)

/** 单个已注册存储域的筛选、默认全选浏览与保留策略状态。 */
internal data class StorageDomainDetailUiState(
    val target: StorageTargetKey,
    val titleRes: Int?,
    val summaryRes: Int?,
    val icon: MaiIconRef,
    val profileDisplayName: String?,
    val profileEndpoint: String?,
    val totalCount: Int,
    val matchingCount: Int,
    val effectiveTimeSpan: StorageTimeSpan?,
    val capabilities: StorageRetentionCapabilities,
    val filterCapabilities: StorageFilterCapabilities,
    val policy: DomainStoragePolicy,
    val filter: StorageDetailFilterState,
    val pageIndex: Int,
    val pageSize: Int = DEFAULT_PAGE_SIZE,
    val records: List<StorageRecordView>,
    /** 默认全选全部匹配记录；此集合记录被用户取消勾选排除的序号。 */
    val excludedSeqs: Set<Long> = emptySet(),
    val inspectedRecord: StorageRecordView? = null,
    val loading: Boolean = false,
    val deleting: Boolean = false,
) {
    val selectedCount: Int
        get() = (matchingCount - excludedSeqs.size).coerceAtLeast(0)

    val isFullDomainSelected: Boolean
        get() = !filter.hasActiveFilters && excludedSeqs.isEmpty() && matchingCount == totalCount

    val pageCount: Int
        get() = if (matchingCount <= 0) 1 else ((matchingCount - 1) / pageSize) + 1

    companion object {
        const val DEFAULT_PAGE_SIZE: Int = 50
    }
}

/** 概览页按实例筛选芯片选项。 */
internal data class StorageProfileOptionUi(
    val id: String,
    val displayName: String,
)

/** 数据库 VACUUM 整理的执行阶段。 */
internal enum class StorageVacuumPhase {
    Idle,
    Running,
    Succeeded,
}

/** 数据库 VACUUM 整理状态与前后占用统计。 */
internal data class StorageVacuumState(
    val phase: StorageVacuumPhase = StorageVacuumPhase.Idle,
    val sizeBeforeBytes: Long = 0L,
    val sizeAfterBytes: Long = 0L,
    val token: Long = 0L,
) {
    val reclaimedBytes: Long
        get() = (sizeBeforeBytes - sizeAfterBytes).coerceAtLeast(0L)
}

/** 本机存储管理页状态。 */
internal data class StorageManagementUiState(
    val loadingOverview: Boolean = true,
    val vacuumState: StorageVacuumState = StorageVacuumState(),
    val selectedProfileFilter: String? = null,
    val profiles: List<StorageProfileOptionUi> = emptyList(),
    val items: List<StorageDomainItemUi> = emptyList(),
    val databaseSizeBytes: Long = 0L,
    val activeDetail: StorageDomainDetailUiState? = null,
) {
    val totalRecordCount: Int
        get() = items.sumOf { item -> item.recordCount }

    val deviceItems: List<StorageDomainItemUi>
        get() = items.filter { item -> item.scope == StorageScopeKind.Device }

    val profileGroups: List<StorageProfileGroupUi>
        get() {
            val grouped: Map<String, List<StorageDomainItemUi>> =
                items
                    .filter { item -> item.scope == StorageScopeKind.PerProfile && !item.profileId.isNullOrBlank() }
                    .filter { item -> selectedProfileFilter == null || item.profileId == selectedProfileFilter }
                    .groupBy { item -> item.profileId.orEmpty() }
            return grouped.entries.map { (profileId, domains) ->
                val first: StorageDomainItemUi = domains.first()
                StorageProfileGroupUi(
                    profileId = profileId,
                    displayName = first.profileDisplayName ?: profileId,
                    endpoint = first.profileEndpoint,
                    domains = domains,
                )
            }
        }
}

/**
 * 统一本机存储管理的 ViewModel（docs/ARCHITECTURE.md §8、§11）。
 *
 * 组合 [StorageDomainRegistry] 与 [StorageDomainUiSpec]，按面板本机/实例分组呈现存储域，
 * 并在详情页提供筛选驱动的默认全选批量删除、多格式结构化导出（JSONL/JSON/CSV）、自动空间回收与保留策略调整。
 */
@HiltViewModel
internal class LocalStorageViewModel
    @Inject
    constructor(
        private val registry: StorageDomainRegistry,
        uiSpecs: Set<@JvmSuppressWildcards StorageDomainUiSpec>,
        private val profileStore: ProfileStore,
        private val preferencesStore: PreferencesStore,
        private val appVersion: AppVersion,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val uiSpecsById: Map<String, StorageDomainUiSpec> =
            uiSpecs.associateBy { spec -> spec.domainId }

        private val zoneId: ZoneId = ZoneId.systemDefault()

        private val mutableState: MutableStateFlow<StorageManagementUiState> =
            MutableStateFlow(StorageManagementUiState())
        val state: StateFlow<StorageManagementUiState> = mutableState.asStateFlow()

        private var initialRouteKey: String? = null

        fun bindInitialDestination(
            profileId: String?,
            domainId: String?,
            query: String,
        ) {
            val routeKey = "${profileId.orEmpty()}|${domainId.orEmpty()}|$query"
            if (initialRouteKey == routeKey && !mutableState.value.loadingOverview) {
                return
            }
            initialRouteKey = routeKey
            viewModelScope.launch {
                loadOverviewInternal()
                if (!domainId.isNullOrBlank()) {
                    val handler = registry.findHandler(domainId) ?: return@launch
                    val targetProfileId: String? =
                        if (handler.scope == StorageScopeKind.Device) {
                            null
                        } else {
                            profileId ?: mutableState.value.profiles
                                .firstOrNull()
                                ?.id
                        }
                    openDomainInternal(
                        target =
                            StorageTargetKey(
                                domainId = domainId,
                                scope = handler.scope,
                                profileId = targetProfileId,
                            ),
                        initialQuery = query,
                    )
                }
            }
        }

        fun refreshOverview() {
            viewModelScope.launch {
                loadOverviewInternal()
                mutableState.value.activeDetail?.let { detail ->
                    reloadDetailInternal(
                        target = detail.target,
                        filterState = detail.filter,
                        excludedSeqs = detail.excludedSeqs,
                        pageIndex = detail.pageIndex,
                    )
                }
            }
        }

        fun vacuumDatabase() {
            val currentVacuum: StorageVacuumState = mutableState.value.vacuumState
            if (currentVacuum.phase == StorageVacuumPhase.Running) return
            val nextToken: Long = currentVacuum.token + 1L
            val initialSize: Long = mutableState.value.databaseSizeBytes
            mutableState.update { current ->
                current.copy(
                    vacuumState =
                        StorageVacuumState(
                            phase = StorageVacuumPhase.Running,
                            sizeBeforeBytes = initialSize,
                            sizeAfterBytes = initialSize,
                            token = nextToken,
                        ),
                )
            }
            viewModelScope.launch {
                val sizeBefore: Long =
                    withContext(dispatchers.io) {
                        val before: Long = registry.databaseSizeBytes()
                        registry.vacuum()
                        before
                    }
                loadOverviewInternal()
                val sizeAfter: Long = mutableState.value.databaseSizeBytes
                mutableState.update { current ->
                    current.copy(
                        vacuumState =
                            StorageVacuumState(
                                phase = StorageVacuumPhase.Succeeded,
                                sizeBeforeBytes = sizeBefore,
                                sizeAfterBytes = sizeAfter,
                                token = nextToken,
                            ),
                    )
                }
            }
        }

        fun dismissVacuumFeedback() {
            if (mutableState.value.vacuumState.phase == StorageVacuumPhase.Running) return
            mutableState.update { current ->
                current.copy(vacuumState = current.vacuumState.copy(phase = StorageVacuumPhase.Idle))
            }
        }

        fun selectProfileFilter(profileId: String?) {
            mutableState.update { current -> current.copy(selectedProfileFilter = profileId) }
        }

        fun openDomain(item: StorageDomainItemUi) {
            viewModelScope.launch {
                openDomainInternal(
                    target =
                        StorageTargetKey(
                            domainId = item.domainId,
                            scope = item.scope,
                            profileId = item.profileId,
                        ),
                    initialQuery = "",
                )
            }
        }

        fun closeDetail() {
            mutableState.update { current -> current.copy(activeDetail = null) }
            viewModelScope.launch { loadOverviewInternal() }
        }

        fun updateSearchQuery(query: String) {
            val detail = mutableState.value.activeDetail ?: return
            val nextFilter = detail.filter.copy(query = query)
            viewModelScope.launch {
                reloadDetailInternal(
                    target = detail.target,
                    filterState = nextFilter,
                    excludedSeqs = emptySet(),
                    pageIndex = 0,
                )
            }
        }

        fun setTimeRange(timeRange: TimeRangeFilter) {
            val detail = mutableState.value.activeDetail ?: return
            val nextFilter = detail.filter.copy(timeRange = timeRange)
            viewModelScope.launch {
                reloadDetailInternal(
                    target = detail.target,
                    filterState = nextFilter,
                    excludedSeqs = emptySet(),
                    pageIndex = 0,
                )
            }
        }

        fun toggleBadgeFilter(badge: String) {
            val detail = mutableState.value.activeDetail ?: return
            val normalized: String = badge.trim().uppercase()
            if (normalized.isEmpty()) return
            val nextBadges: Set<String> =
                if (normalized in detail.filter.selectedBadges) {
                    detail.filter.selectedBadges - normalized
                } else {
                    detail.filter.selectedBadges + normalized
                }
            val nextFilter = detail.filter.copy(selectedBadges = nextBadges)
            viewModelScope.launch {
                reloadDetailInternal(
                    target = detail.target,
                    filterState = nextFilter,
                    excludedSeqs = emptySet(),
                    pageIndex = 0,
                )
            }
        }

        fun setStateFilter(stateFilter: String?) {
            val detail = mutableState.value.activeDetail ?: return
            val nextFilter = detail.filter.copy(selectedStateFilter = stateFilter)
            viewModelScope.launch {
                reloadDetailInternal(
                    target = detail.target,
                    filterState = nextFilter,
                    excludedSeqs = emptySet(),
                    pageIndex = 0,
                )
            }
        }

        fun resetAllFilters() {
            val detail = mutableState.value.activeDetail ?: return
            viewModelScope.launch {
                reloadDetailInternal(
                    target = detail.target,
                    filterState = StorageDetailFilterState(),
                    excludedSeqs = emptySet(),
                    pageIndex = 0,
                )
            }
        }

        fun nextPage() {
            val detail = mutableState.value.activeDetail ?: return
            if (detail.pageIndex + 1 >= detail.pageCount) return
            viewModelScope.launch {
                reloadDetailInternal(
                    target = detail.target,
                    filterState = detail.filter,
                    excludedSeqs = detail.excludedSeqs,
                    pageIndex = detail.pageIndex + 1,
                )
            }
        }

        fun previousPage() {
            val detail = mutableState.value.activeDetail ?: return
            if (detail.pageIndex <= 0) return
            viewModelScope.launch {
                reloadDetailInternal(
                    target = detail.target,
                    filterState = detail.filter,
                    excludedSeqs = detail.excludedSeqs,
                    pageIndex = detail.pageIndex - 1,
                )
            }
        }

        /** 切换单条记录是否包含在当前批量操作中（默认全部包含，取消勾选则加入排除集）。 */
        fun toggleRecordIncluded(seq: Long) {
            val detail = mutableState.value.activeDetail ?: return
            val nextExcluded: Set<Long> =
                if (seq in detail.excludedSeqs) {
                    detail.excludedSeqs - seq
                } else {
                    detail.excludedSeqs + seq
                }
            mutableState.update { current ->
                current.activeDetail?.let { active ->
                    current.copy(activeDetail = active.copy(excludedSeqs = nextExcluded))
                } ?: current
            }
            refreshEffectiveTimeSpanAsync(detail.target, detail.filter, nextExcluded)
        }

        /** 清空手动排除集，恢复全选当前筛选命中的所有记录。 */
        fun restoreSelectAll() {
            val detail = mutableState.value.activeDetail ?: return
            if (detail.excludedSeqs.isEmpty()) return
            mutableState.update { current ->
                current.activeDetail?.let { active ->
                    current.copy(activeDetail = active.copy(excludedSeqs = emptySet()))
                } ?: current
            }
            refreshEffectiveTimeSpanAsync(detail.target, detail.filter, emptySet())
        }

        /** 删除当前筛选并选中的记录；大批删除或清空该域后后台静默执行一次 `VACUUM` 回收空间。 */
        suspend fun deleteSelectedMatching(): Int {
            val detail = mutableState.value.activeDetail ?: return 0
            if (detail.selectedCount <= 0 || detail.deleting) return 0
            mutableState.update { current ->
                current.activeDetail?.let { active ->
                    current.copy(activeDetail = active.copy(deleting = true))
                } ?: current
            }
            return try {
                val queryFilter: StorageRecordFilter =
                    buildRecordFilter(detail.filter, detail.excludedSeqs, nowEpochMillis = clock.now().toEpochMilli())
                val profileObjId: ProfileId? = detail.target.profileId?.let(::ProfileId)
                val deletedCount: Int =
                    withContext(dispatchers.io) {
                        val removed: Int =
                            if (detail.isFullDomainSelected) {
                                val countBefore = detail.totalCount
                                registry.clearDomain(detail.target.domainId, detail.target.scope, profileObjId)
                                countBefore
                            } else {
                                registry.deleteMatching(
                                    domainId = detail.target.domainId,
                                    scope = detail.target.scope,
                                    profileId = profileObjId,
                                    filter = queryFilter,
                                )
                            }
                        val remainingTotal: Int =
                            registry.countRecords(
                                domainId = detail.target.domainId,
                                scope = detail.target.scope,
                                profileId = profileObjId,
                                filter = StorageRecordFilter(),
                            )
                        if (removed >= AUTO_VACUUM_DELETE_THRESHOLD || (removed > 0 && remainingTotal == 0)) {
                            registry.vacuum()
                        }
                        removed
                    }
                loadOverviewInternal()
                reloadDetailInternal(
                    target = detail.target,
                    filterState = detail.filter,
                    excludedSeqs = emptySet(),
                    pageIndex = 0,
                )
                deletedCount
            } finally {
                mutableState.update { current ->
                    current.activeDetail?.let { active ->
                        current.copy(activeDetail = active.copy(deleting = false))
                    } ?: current
                }
            }
        }

        fun inspectRecord(record: StorageRecordView?) {
            mutableState.update { current ->
                val detail = current.activeDetail ?: return@update current
                current.copy(activeDetail = detail.copy(inspectedRecord = record))
            }
        }

        fun setPolicyEnabled(enabled: Boolean) {
            updateDomainPolicy { current -> current.copy(enabled = enabled) }
        }

        fun setRetentionDays(days: Int) {
            val capabilities = mutableState.value.activeDetail?.capabilities ?: return
            if (days !in capabilities.allowedRetentionDays) return
            updateDomainPolicy { current -> current.copy(retentionDays = days) }
        }

        fun setMaxCount(maxCount: Int) {
            val capabilities = mutableState.value.activeDetail?.capabilities ?: return
            if (maxCount !in capabilities.allowedMaxCounts) return
            updateDomainPolicy { current -> current.copy(maxCount = maxCount) }
        }

        /** 生成导出格式弹窗展示用的实时预览（包含建议文件名与实际记录时段）。 */
        fun buildExportPreview(
            format: StorageExportFormat,
            domainTitle: String,
            timeRangeLabel: String,
        ): StorageExportPreview? {
            val detail = mutableState.value.activeDetail ?: return null
            val nowMillis: Long = clock.now().toEpochMilli()
            val bounds: TimeRangeBounds = detail.filter.timeRange.resolveBounds(nowMillis, zoneId)
            val metadata =
                buildExportMetadata(
                    detail = detail,
                    domainTitle = domainTitle,
                    timeRangeLabel = timeRangeLabel,
                    exportedAtMillis = nowMillis,
                    bounds = bounds,
                    recordCount = detail.selectedCount,
                    actualSpan = detail.effectiveTimeSpan,
                )
            return StorageExportPreview(
                suggestedFileName = StorageExportFormatter.buildSuggestedFileName(metadata, format),
                recordCount = detail.selectedCount,
                actualTimeSpan = detail.effectiveTimeSpan,
            )
        }

        /** 读取全部待导出结构化记录并按所选格式生成流式导出载荷与建议文件名。 */
        suspend fun prepareExport(
            format: StorageExportFormat,
            domainTitle: String,
            timeRangeLabel: String,
        ): PreparedStorageExport? {
            val detail = mutableState.value.activeDetail ?: return null
            if (detail.selectedCount <= 0) return null
            val nowMillis: Long = clock.now().toEpochMilli()
            val bounds: TimeRangeBounds = detail.filter.timeRange.resolveBounds(nowMillis, zoneId)
            val queryFilter: StorageRecordFilter =
                buildRecordFilter(detail.filter, detail.excludedSeqs, nowEpochMillis = nowMillis)
            val records: List<StorageExportRecord> =
                withContext(dispatchers.io) {
                    registry.exportRecords(
                        domainId = detail.target.domainId,
                        scope = detail.target.scope,
                        profileId = detail.target.profileId?.let(::ProfileId),
                        filter = queryFilter,
                    )
                }
            if (records.isEmpty()) return null
            val actualSpan =
                StorageTimeSpan(
                    earliestEpochMillis = records.minOf { row -> row.timestampEpochMillis },
                    latestEpochMillis = records.maxOf { row -> row.timestampEpochMillis },
                )
            val metadata =
                buildExportMetadata(
                    detail = detail,
                    domainTitle = domainTitle,
                    timeRangeLabel = timeRangeLabel,
                    exportedAtMillis = nowMillis,
                    bounds = bounds,
                    recordCount = records.size,
                    actualSpan = actualSpan,
                )
            val suggestedFileName: String = StorageExportFormatter.buildSuggestedFileName(metadata, format)
            val lines: Sequence<String> = StorageExportFormatter.formatLines(metadata, records, format)
            return PreparedStorageExport(
                suggestedFileName = suggestedFileName,
                mimeType = format.mimeType,
                recordCount = records.size,
                lines = lines,
            )
        }

        private fun refreshEffectiveTimeSpanAsync(
            target: StorageTargetKey,
            filterState: StorageDetailFilterState,
            excludedSeqs: Set<Long>,
        ) {
            viewModelScope.launch {
                val queryFilter = buildRecordFilter(filterState, excludedSeqs, nowEpochMillis = clock.now().toEpochMilli())
                val span: StorageTimeSpan? =
                    withContext(dispatchers.io) {
                        registry.queryTimeSpan(
                            domainId = target.domainId,
                            scope = target.scope,
                            profileId = target.profileId?.let(::ProfileId),
                            filter = queryFilter,
                        )
                    }
                mutableState.update { current ->
                    val active = current.activeDetail ?: return@update current
                    if (active.target == target && active.filter == filterState && active.excludedSeqs == excludedSeqs) {
                        current.copy(activeDetail = active.copy(effectiveTimeSpan = span))
                    } else {
                        current
                    }
                }
            }
        }

        private fun updateDomainPolicy(transform: (DomainStoragePolicy) -> DomainStoragePolicy) {
            val detail = mutableState.value.activeDetail ?: return
            val target = detail.target
            val nextPolicy = transform(detail.policy)
            viewModelScope.launch {
                preferencesStore.update { current ->
                    current.withDomainPolicy(target.domainId, nextPolicy)
                }
                withContext(dispatchers.io) {
                    registry.applyPolicy(
                        domainId = target.domainId,
                        scope = target.scope,
                        profileId = target.profileId?.let(::ProfileId),
                        policy = nextPolicy,
                    )
                }
                loadOverviewInternal()
                reloadDetailInternal(
                    target = target,
                    filterState = detail.filter,
                    excludedSeqs = emptySet(),
                    pageIndex = detail.pageIndex,
                )
            }
        }

        private suspend fun loadOverviewInternal() {
            val loaded =
                withContext(dispatchers.io) {
                    val profileList = profileStore.profiles.first()
                    val currentId = profileStore.currentProfileId.first()
                    val preferences = preferencesStore.preferences.first()
                    val summaries = registry.listSummaries(profileList, currentId)
                    val dbBytes = registry.databaseSizeBytes()
                    OverviewLoadResult(profileList, currentId, preferences, summaries, dbBytes)
                }
            val profilesById: Map<String, BackendProfile> = loaded.profiles.associateBy { profile -> profile.id.value }
            val uiItems =
                loaded.summaries
                    .map { summary -> summary.toUiItem(profilesById, loaded.prefs) }
                    .sortedWith(
                        compareBy<StorageDomainItemUi> { it.scope != StorageScopeKind.Device }
                            .thenBy { it.order }
                            .thenBy { it.profileDisplayName.orEmpty() }
                            .thenBy { it.domainId },
                    )
            mutableState.update { current ->
                current.copy(
                    loadingOverview = false,
                    profiles = loaded.profiles.map { profile -> StorageProfileOptionUi(profile.id.value, profile.displayName) },
                    items = uiItems,
                    databaseSizeBytes = loaded.databaseSizeBytes,
                )
            }
        }

        private suspend fun openDomainInternal(
            target: StorageTargetKey,
            initialQuery: String,
        ) {
            reloadDetailInternal(
                target = target,
                filterState = StorageDetailFilterState(query = initialQuery),
                excludedSeqs = emptySet(),
                pageIndex = 0,
            )
        }

        private suspend fun reloadDetailInternal(
            target: StorageTargetKey,
            filterState: StorageDetailFilterState,
            excludedSeqs: Set<Long>,
            pageIndex: Int,
        ) {
            val pageSize = StorageDomainDetailUiState.DEFAULT_PAGE_SIZE
            val existingInspected = mutableState.value.activeDetail?.inspectedRecord
            mutableState.update { current ->
                current.copy(
                    activeDetail =
                        current.activeDetail
                            ?.takeIf { active -> active.target == target }
                            ?.copy(
                                loading = true,
                                filter = filterState,
                                excludedSeqs = excludedSeqs,
                                pageIndex = pageIndex,
                            )
                            ?: StorageDomainDetailUiState(
                                target = target,
                                titleRes = uiSpecsById[target.domainId]?.titleRes,
                                summaryRes = uiSpecsById[target.domainId]?.summaryRes,
                                icon = uiSpecsById[target.domainId]?.icon ?: MaiIcons.BotSettings.files,
                                profileDisplayName = null,
                                profileEndpoint = null,
                                totalCount = 0,
                                matchingCount = 0,
                                effectiveTimeSpan = null,
                                capabilities = StorageRetentionCapabilities(supportsToggle = false, emptyList(), emptyList()),
                                filterCapabilities = StorageFilterCapabilities(),
                                policy = DomainStoragePolicy(),
                                filter = filterState,
                                pageIndex = pageIndex,
                                records = emptyList(),
                                excludedSeqs = excludedSeqs,
                                loading = true,
                            ),
                )
            }
            val nowMillis: Long = clock.now().toEpochMilli()
            val queryFilter: StorageRecordFilter = buildRecordFilter(filterState, excludedSeqs, nowEpochMillis = nowMillis)
            val result =
                withContext(dispatchers.io) {
                    val profileObjId = target.profileId?.let(::ProfileId)
                    val summary = registry.findSummary(target.domainId, target.scope, profileObjId) ?: return@withContext null
                    val total = registry.countRecords(target.domainId, target.scope, profileObjId, StorageRecordFilter())
                    val matching =
                        if (!filterState.hasActiveFilters) {
                            total
                        } else {
                            registry.countRecords(target.domainId, target.scope, profileObjId, queryFilter)
                        }
                    val safeMaxPage = if (matching <= 0) 0 else (matching - 1) / pageSize
                    val resolvedPage = pageIndex.coerceIn(0, safeMaxPage)
                    val offset = resolvedPage * pageSize
                    val rows =
                        registry.queryRecords(
                            domainId = target.domainId,
                            scope = target.scope,
                            profileId = profileObjId,
                            filter = queryFilter,
                            limit = pageSize,
                            offset = offset,
                        )
                    val span =
                        if (matching > excludedSeqs.size) {
                            registry.queryTimeSpan(target.domainId, target.scope, profileObjId, queryFilter)
                        } else {
                            null
                        }
                    val prefs = preferencesStore.preferences.first()
                    val profiles = profileStore.profiles.first()
                    DetailLoadResult(summary, total, matching, span, resolvedPage, rows, prefs, profiles)
                }
            if (result == null) {
                mutableState.update { current -> current.copy(activeDetail = null) }
                return
            }
            val uiSpec = uiSpecsById[target.domainId]
            val profile: BackendProfile? =
                target.profileId?.let { id ->
                    result.profiles.firstOrNull { candidate -> candidate.id.value == id }
                }
            val policy = result.prefs.policyFor(target.domainId, result.summary.capabilities.defaultPolicy)
            val detailState =
                StorageDomainDetailUiState(
                    target = target,
                    titleRes = uiSpec?.titleRes,
                    summaryRes = uiSpec?.summaryRes,
                    icon = uiSpec?.icon ?: MaiIcons.BotSettings.files,
                    profileDisplayName = profile?.displayName ?: target.profileId,
                    profileEndpoint = profile?.displayAddress(),
                    totalCount = result.totalCount,
                    matchingCount = result.matchingCount,
                    effectiveTimeSpan = result.timeSpan,
                    capabilities = result.summary.capabilities,
                    filterCapabilities = result.summary.filterCapabilities,
                    policy = policy,
                    filter = filterState,
                    pageIndex = result.resolvedPage,
                    pageSize = pageSize,
                    records = result.rows,
                    excludedSeqs = excludedSeqs,
                    inspectedRecord = existingInspected?.takeIf { old -> result.rows.any { row -> row.seq == old.seq } },
                    loading = false,
                )
            mutableState.update { current -> current.copy(activeDetail = detailState) }
        }

        private fun buildRecordFilter(
            filterState: StorageDetailFilterState,
            excludedSeqs: Set<Long>,
            nowEpochMillis: Long,
        ): StorageRecordFilter {
            val bounds: TimeRangeBounds = filterState.timeRange.resolveBounds(nowEpochMillis, zoneId)
            return StorageRecordFilter(
                query = filterState.query,
                startEpochMillis = bounds.startInclusive,
                endEpochMillis = bounds.endInclusive,
                badges = filterState.selectedBadges,
                stateFilter = filterState.selectedStateFilter,
                excludedSeqs = excludedSeqs,
            )
        }

        private fun buildExportMetadata(
            detail: StorageDomainDetailUiState,
            domainTitle: String,
            timeRangeLabel: String,
            exportedAtMillis: Long,
            bounds: TimeRangeBounds,
            recordCount: Int,
            actualSpan: StorageTimeSpan?,
        ): StorageExportMetadata =
            StorageExportMetadata(
                exportedAtEpochMillis = exportedAtMillis,
                zoneId = zoneId,
                appVersionName = appVersion.name,
                appVersionCode = appVersion.code,
                domainId = detail.target.domainId,
                domainTitle = domainTitle,
                scope = detail.target.scope,
                profileId = detail.target.profileId,
                profileDisplayName = detail.profileDisplayName,
                profileEndpoint = detail.profileEndpoint,
                query = detail.filter.query.trim(),
                timeRangeCanonicalLabel = detail.filter.timeRange.toCanonicalLabel(zoneId),
                timeRangeDisplayLabel = timeRangeLabel,
                filterStartEpochMillis = bounds.startInclusive,
                filterEndEpochMillis = bounds.endInclusive,
                badges = detail.filter.selectedBadges,
                stateFilter = detail.filter.selectedStateFilter,
                excludedCount = detail.excludedSeqs.size,
                recordCount = recordCount,
                actualTimeSpan = actualSpan,
            )

        private fun StorageDomainSummary.toUiItem(
            profilesById: Map<String, BackendProfile>,
            prefs: AppPreferences,
        ): StorageDomainItemUi {
            val spec: StorageDomainUiSpec? = uiSpecsById[domainId]
            val profile: BackendProfile? = profileId?.let { id -> profilesById[id.value] }
            return StorageDomainItemUi(
                domainId = domainId,
                scope = scope,
                profileId = profileId?.value,
                profileDisplayName = profile?.displayName ?: profileId?.value,
                profileEndpoint = profile?.displayAddress(),
                titleRes = spec?.titleRes,
                summaryRes = spec?.summaryRes,
                icon = spec?.icon ?: MaiIcons.BotSettings.files,
                order = spec?.order ?: Int.MAX_VALUE,
                recordCount = recordCount,
                capabilities = capabilities,
                policy = prefs.policyFor(domainId, capabilities.defaultPolicy),
            )
        }

        private data class OverviewLoadResult(
            val profiles: List<BackendProfile>,
            val currentProfileId: ProfileId?,
            val prefs: AppPreferences,
            val summaries: List<StorageDomainSummary>,
            val databaseSizeBytes: Long,
        )

        private data class DetailLoadResult(
            val summary: StorageDomainSummary,
            val totalCount: Int,
            val matchingCount: Int,
            val timeSpan: StorageTimeSpan?,
            val resolvedPage: Int,
            val rows: List<StorageRecordView>,
            val prefs: AppPreferences,
            val profiles: List<BackendProfile>,
        )

        private companion object {
            /** 单次批量删除达到此阈值或删空存储域时，自动触发一次 SQLite `VACUUM` 回收空间。 */
            const val AUTO_VACUUM_DELETE_THRESHOLD: Int = 200
        }
    }
