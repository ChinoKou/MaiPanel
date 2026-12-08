package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiRefreshIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.format.MaiFormatters
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterMemberItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorIndexStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorSpaceItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorSpaceStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorSpacesSnapshot
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionClustersUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatServerTimeText
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatShortEpochMillis

/**
 * 表达聚类三级概览页：顶部两块数字指标 + 内嵌向量空间详情的模型卡 + 聚类摘要列表。
 */
@Composable
internal fun ExpressionClusterScreen(
    state: ExpressionClustersUiState,
    vectorSpaces: ExpressionVectorSpacesSnapshot,
    vectorSpacesLoading: Boolean,
    vectorSpacesError: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDeleteVectorSpace: (ExpressionVectorSpaceItem) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenClusterDetail: (ExpressionClusterInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = state.snapshot
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val hasActiveSearch = state.searchQuery.isNotBlank()

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_exp_clusters_short),
                onBack = onBack,
                actions = {
                    MaiIconButton(
                        icon = MaiIcons.Action.search,
                        contentDescription = stringResource(R.string.learning_action_search),
                        tint = if (hasActiveSearch || searchExpanded) MaiColor.accent else null,
                        onClick = { searchExpanded = !searchExpanded },
                    )
                    MaiRefreshIconButton(
                        refreshing = state.loading || vectorSpacesLoading,
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.learning_action_refresh),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            MaiUtilityDrawer(expanded = searchExpanded) {
                MaiInlineSearchField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = "搜索聚类 ID 或样本内容…",
                )
            }

            MaiPullToRefresh(
                isRefreshing = state.loading || vectorSpacesLoading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "cluster_metrics") {
                        MaiScreenMetricRow(
                            metrics =
                                listOf(
                                    MaiScreenMetric(label = "样本数", value = snapshot.sampleCount.toString()),
                                    MaiScreenMetric(label = "聚类数", value = snapshot.clusters.size.toString()),
                                ),
                        )
                    }

                    item(key = "cluster_vector_summary_card") {
                        VectorModelInfoCard(
                            fallbackModel = snapshot.embeddingModel,
                            fallbackDimension = snapshot.embeddingDimension,
                            fallbackUpdatedAt = snapshot.updatedAt.ifBlank { snapshot.generatedAt },
                            vectorSpaces = vectorSpaces,
                            vectorSpacesError = vectorSpacesError,
                            onDeleteVectorSpace = onDeleteVectorSpace,
                        )
                    }

                    when {
                        state.loading && snapshot.clusters.isEmpty() -> {
                            item(key = "loading") { MaiLoadingState(description = "正在加载表达聚类…") }
                        }

                        state.errorMessage != null && snapshot.clusters.isEmpty() -> {
                            item(key = "error") {
                                MaiErrorState(
                                    title = "聚类加载失败",
                                    description = state.errorMessage,
                                    onRetry = onRefresh,
                                )
                            }
                        }

                        !snapshot.indexExists -> {
                            item(key = "no_index") {
                                MaiEmptyState(
                                    title = "尚未建立表达向量索引",
                                    description = "启用表达向量检索并完成补建后，即可在此查看语义聚类。",
                                )
                            }
                        }

                        state.filteredClusters.isEmpty() -> {
                            item(key = "empty") {
                                MaiEmptyState(
                                    title = "未匹配到表达聚类",
                                    description = "请调整搜索关键词。",
                                )
                            }
                        }

                        else -> {
                            item(key = "clusters_section_header") {
                                MaiText(
                                    text =
                                        if (hasActiveSearch) {
                                            "匹配 ${state.filteredClusters.size} / 共 ${snapshot.clusters.size} 个聚类"
                                        } else {
                                            "全部聚类（按成员数降序）"
                                        },
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            items(
                                state.filteredClusters,
                                key = { c -> "${c.embeddingProfileMarker}#${c.clusterId}" },
                            ) { cluster ->
                                ClusterOverviewCard(
                                    cluster = cluster,
                                    onClick = { onOpenClusterDetail(cluster) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 内嵌当前模型、彩色维度标签、向量空间体积/用量与可清理历史空间的紧凑信息卡。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VectorModelInfoCard(
    fallbackModel: String,
    fallbackDimension: Int?,
    fallbackUpdatedAt: String,
    vectorSpaces: ExpressionVectorSpacesSnapshot,
    vectorSpacesError: String?,
    onDeleteVectorSpace: (ExpressionVectorSpaceItem) -> Unit,
) {
    val activeSpace: ExpressionVectorSpaceItem? =
        vectorSpaces.items.firstOrNull { it.status == ExpressionVectorSpaceStatus.Active }
            ?: vectorSpaces.items.firstOrNull { it.status == ExpressionVectorSpaceStatus.Syncing }
            ?: vectorSpaces.items.firstOrNull()
    val otherSpaces: List<ExpressionVectorSpaceItem> =
        if (activeSpace == null) {
            emptyList()
        } else {
            vectorSpaces.items.filterNot { it.spaceId == activeSpace.spaceId }
        }
    var othersExpanded by rememberSaveable { mutableStateOf(false) }

    val modelName =
        activeSpace?.model?.takeIf(String::isNotBlank)
            ?: fallbackModel.ifBlank { "尚未建立向量索引" }
    val dimension = activeSpace?.dimension?.takeIf { it > 0 } ?: fallbackDimension?.takeIf { it > 0 }

    val statusPair: Pair<String, MaiTagTone>? =
        when (activeSpace?.status) {
            ExpressionVectorSpaceStatus.Active -> {
                "使用中" to MaiTagTone.Status(MaiStatus.Success)
            }

            ExpressionVectorSpaceStatus.Syncing -> {
                "同步中" to MaiTagTone.Status(MaiStatus.Info)
            }

            ExpressionVectorSpaceStatus.Saved -> {
                "已归档" to MaiTagTone.Neutral
            }

            else -> {
                when (vectorSpaces.indexStatus) {
                    ExpressionVectorIndexStatus.Syncing -> "同步中" to MaiTagTone.Status(MaiStatus.Info)
                    ExpressionVectorIndexStatus.Failed -> "索引异常" to MaiTagTone.Status(MaiStatus.Danger)
                    else -> null
                }
            }
        }

    val readableTime =
        formatShortEpochMillis(activeSpace?.lastUsedEpochMillis)
            .ifBlank { formatServerTimeText(activeSpace?.lastUsedAt) }
            .ifBlank { formatServerTimeText(fallbackUpdatedAt) }

    val detailParts =
        listOfNotNull(
            activeSpace?.provider?.takeIf(String::isNotBlank),
            activeSpace?.takeIf { it.vectorCount > 0L }?.let { "向量 ${it.vectorCount}" },
            activeSpace?.takeIf { it.sizeBytes > 0L }?.let { MaiFormatters.formatByteSize(it.sizeBytes) },
            readableTime.takeIf(String::isNotBlank)?.let { "更新 $it" },
        )

    val cardAccent =
        when (vectorSpaces.indexStatus) {
            ExpressionVectorIndexStatus.Failed -> MaiColor.danger
            ExpressionVectorIndexStatus.Syncing -> MaiColor.info
            else -> MaiColor.accent
        }

    MaiCard(
        accentColor = cardAccent,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        contentSpacing = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        MaiText(
            text = modelName,
            role = MaiTextRole.Subtitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (dimension != null || statusPair != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (dimension != null) {
                    MaiTag(
                        text = "$dimension 维",
                        tone = MaiTagTone.Status(MaiStatus.Info),
                    )
                }
                if (statusPair != null) {
                    MaiTag(
                        text = statusPair.first,
                        tone = statusPair.second,
                    )
                }
                if (activeSpace != null && activeSpace.baseUrl.isNotBlank()) {
                    MaiTag(
                        text =
                            activeSpace.baseUrl
                                .removePrefix("https://")
                                .removePrefix("http://")
                                .substringBefore('/'),
                        tone = MaiTagTone.Neutral,
                    )
                }
            }
        }

        if (detailParts.isNotEmpty()) {
            MaiText(
                text = detailParts.joinToString(" · "),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val errMsg = vectorSpacesError ?: vectorSpaces.lastError?.takeIf(String::isNotBlank)
        if (errMsg != null) {
            MaiInlineFeedbackStrip(text = errMsg, status = MaiStatus.Danger)
        }

        if (otherSpaces.isNotEmpty()) {
            MaiDivider(engraved = false)
            MaiExpandablePanel(
                title = "历史向量空间",
                subtitle = "另有 ${otherSpaces.size} 份未启用缓存",
                expanded = othersExpanded,
                onToggleExpanded = { othersExpanded = !othersExpanded },
                stateKey = "exp_cluster_other_vector_spaces",
                contentPaddingTop = 4.dp,
                contentSpacing = 6.dp,
            ) {
                otherSpaces.forEach { space ->
                    val spaceTime =
                        formatShortEpochMillis(space.lastUsedEpochMillis)
                            .ifBlank { formatServerTimeText(space.lastUsedAt) }
                    val meta =
                        listOfNotNull(
                            space.dimension?.takeIf { it > 0 }?.let { "$it 维" },
                            "向量 ${space.vectorCount}",
                            MaiFormatters.formatByteSize(space.sizeBytes),
                            spaceTime.takeIf(String::isNotBlank),
                        ).joinToString(" · ")
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            MaiText(
                                text = space.model.ifBlank { space.spaceId.take(12) },
                                role = MaiTextRole.Label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            MaiText(
                                text = meta,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (space.canDelete) {
                            MaiButton(
                                text = stringResource(R.string.learning_action_delete),
                                onClick = { onDeleteVectorSpace(space) },
                                style = MaiButtonStyle.Danger,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClusterOverviewCard(
    cluster: ExpressionClusterInfo,
    onClick: () -> Unit,
) {
    val previewSummary =
        cluster.members
            .take(2)
            .map(ExpressionClusterMemberItem::situation)
            .filter(String::isNotBlank)
            .joinToString(" · ")
            .ifBlank {
                cluster.embeddingProfileMarker
                    .takeIf(String::isNotBlank)
                    ?.let { "特征空间 ${it.take(10)}" }
                    ?: "点击查看全部成员"
            }

    MaiCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        contentSpacing = 5.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MaiText(
                text = "聚类 #${cluster.clusterId}",
                role = MaiTextRole.Subtitle,
                modifier = Modifier.weight(1f),
            )
            MaiTag(
                text = "${cluster.size} 成员",
                tone = MaiTagTone.Status(MaiStatus.Info),
            )
            MaiIcon(
                ref = MaiIcons.Navigation.forward,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        MaiText(
            text = previewSummary,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 表达聚类四级详情页：懒加载渲染单个聚类下的全部成员，采用统一的 `ExpressionRecordCard`。
 */
@Composable
internal fun ExpressionClusterDetailScreen(
    state: ExpressionClustersUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenMemberDetail: (Long) -> Unit,
    onToggleMemberStar: (ExpressionClusterMemberItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cluster = state.selectedCluster
    var searchExpanded by rememberSaveable(state.selectedClusterKey) { mutableStateOf(false) }
    val hasActiveSearch = state.detailSearchQuery.isNotBlank()
    val allMembers = state.selectedMembers
    val shownMembers = state.filteredSelectedMembers
    val loading = state.loadingSelectedMembers

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title =
                    if (cluster != null) {
                        "聚类 #${cluster.clusterId}"
                    } else {
                        stringResource(R.string.learning_exp_cluster_detail)
                    },
                onBack = onBack,
                actions = {
                    MaiIconButton(
                        icon = MaiIcons.Action.search,
                        contentDescription = stringResource(R.string.learning_action_search),
                        tint = if (hasActiveSearch || searchExpanded) MaiColor.accent else null,
                        onClick = { searchExpanded = !searchExpanded },
                    )
                    MaiRefreshIconButton(
                        refreshing = loading,
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.learning_action_refresh),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            MaiUtilityDrawer(expanded = searchExpanded) {
                MaiInlineSearchField(
                    value = state.detailSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = "搜索成员情境、风格、聊天或 ID…",
                )
            }

            if (cluster != null) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaiSpacing.page, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val totalCount = allMembers.size.coerceAtLeast(cluster.size)
                    val summaryText =
                        if (hasActiveSearch) {
                            "匹配 ${shownMembers.size} / 共 $totalCount 个成员"
                        } else {
                            "共 $totalCount 个成员"
                        }
                    MaiText(
                        text = summaryText,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    if (cluster.embeddingProfileMarker.isNotBlank()) {
                        MaiTag(
                            text = cluster.embeddingProfileMarker.take(8),
                            tone = MaiTagTone.Neutral,
                        )
                    }
                }
            }

            MaiPullToRefresh(
                isRefreshing = loading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when {
                    loading && allMembers.isEmpty() -> {
                        MaiLoadingState(description = "正在加载聚类全部成员…")
                    }

                    cluster == null -> {
                        MaiEmptyState(title = "未选择聚类", description = "请返回上一页重新选择聚类。")
                    }

                    shownMembers.isEmpty() -> {
                        MaiEmptyState(
                            title = if (hasActiveSearch) "未匹配到成员" else "该聚类暂无成员",
                            description = if (hasActiveSearch) "请尝试调整搜索词。" else "可下拉刷新同步最新索引。",
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = MaiSpacing.page,
                                    top = 2.dp,
                                    end = MaiSpacing.page,
                                    bottom = MaiSpacing.section,
                                ),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(shownMembers, key = ExpressionClusterMemberItem::id) { member ->
                                val scopeName =
                                    member.chatName.ifBlank { stringResource(R.string.learning_scope_global) }
                                ExpressionRecordCard(
                                    situation = member.situation,
                                    style = member.style,
                                    metaLeft = scopeName,
                                    metaRight = "出现 ${member.count} 次 · #${member.id}",
                                    accentColor =
                                        expressionBrowseAccentColor(
                                            selected = false,
                                            isUserCurated = member.isUserCurated,
                                        ),
                                    metaLeftTone =
                                        if (member.chatName.isBlank()) {
                                            MaiTextTone.InfoText
                                        } else {
                                            MaiTextTone.Secondary
                                        },
                                    onClick = { onOpenMemberDetail(member.id) },
                                    statusBadge = {
                                        ExpressionCurateToggle(
                                            curated = member.isUserCurated,
                                            onToggle = { onToggleMemberStar(member) },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
