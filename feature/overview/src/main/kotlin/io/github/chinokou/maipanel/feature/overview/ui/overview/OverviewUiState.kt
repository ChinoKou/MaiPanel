package io.github.chinokou.maipanel.feature.overview.ui.overview

import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.overview.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import io.github.chinokou.maipanel.feature.overview.domain.UpdateNotice

/**
 * 概览页的状态。
 *
 * 每张卡片各有一个 [ContentState]：单张卡片失败不影响其他卡片；已有数据时刷新失败保留旧数据，并以
 * `partialErrors` 提示。版本兼容结论来自会话状态，不随卡片刷新。
 *
 * @param status 实例状态。
 * @param compatibility 版本兼容结论；会话不在就绪状态时为 null。
 * @param news 公告列表。
 * @param updateNotice 更新提示；没有待展示的公告时为 `Empty`，卡片不显示。
 * @param pinnedAreas 固定入口，按保存顺序。
 * @param availableGroups 可选为固定入口的区域，按分组排列。
 * @param sheet 当前打开的底部面板。
 * @param sheetExpanded 底部面板是否全展开。
 * @param acknowledge 确认更新提示的提交状态。
 * @param linkFeedback 链接未打开时的结果；为空时不显示提示。
 */
internal data class OverviewUiState(
    val status: ContentState<InstanceStatus> = ContentState.Loading,
    val compatibility: CompatibilityUi? = null,
    val news: ContentState<List<NewsEntry>> = ContentState.Loading,
    val updateNotice: ContentState<UpdateNotice> = ContentState.Loading,
    val pinnedAreas: List<AreaDescriptor> = emptyList(),
    val availableGroups: List<AreaGroupAreas> = emptyList(),
    val sheet: OverviewSheet? = null,
    val sheetExpanded: Boolean = false,
    val acknowledge: SubmitState = SubmitState.Idle,
    val linkFeedback: LinkResult? = null,
)

/** 版本兼容结论：是否经过验证与支持范围（docs/ARCHITECTURE.md §3 第 2 条）。 */
internal data class CompatibilityUi(
    val verified: Boolean,
    val minSupported: String,
    val maxSupported: String,
)

/** 一个分组下的可选区域。 */
internal data class AreaGroupAreas(
    val group: AreaGroup,
    val areas: List<AreaDescriptor>,
)

/** 概览的底部面板。 */
internal sealed interface OverviewSheet {
    /** 公告详情。 */
    data class NewsDetail(
        val entry: NewsEntry,
    ) : OverviewSheet

    /** 更新提示详情与确认。 */
    data object UpdateNoticeDetail : OverviewSheet

    /** 固定入口的选择与移除。 */
    data object PinnedAreaPicker : OverviewSheet
}
