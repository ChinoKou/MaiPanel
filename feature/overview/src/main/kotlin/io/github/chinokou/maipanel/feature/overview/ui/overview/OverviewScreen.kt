package io.github.chinokou.maipanel.feature.overview.ui.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.titleRes
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.PreviewUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.template.MaiOverviewTemplate
import io.github.chinokou.maipanel.feature.overview.R
import io.github.chinokou.maipanel.feature.overview.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import io.github.chinokou.maipanel.feature.overview.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.overview.domain.acknowledgeUpdateNoticeRisk
import java.time.Duration
import java.time.Instant

/** 概览页的回调；由 Route 传给无状态的页面。 */
internal class OverviewCallbacks(
    val onRefresh: () -> Unit,
    val onRefreshUpdateNotice: () -> Unit,
    val onOpenNews: (NewsEntry) -> Unit,
    val onOpenUpdateNotice: () -> Unit,
    val onOpenPinnedPicker: () -> Unit,
    val onTogglePinned: (String) -> Unit,
    val onAcknowledge: () -> Unit,
    val onDismissAcknowledge: () -> Unit,
    val onSheetExpandedChange: (Boolean) -> Unit,
    val onDismissSheet: () -> Unit,
    val onOpenArea: (Destination) -> Unit,
    val onLinkResult: (LinkResult) -> Unit,
    val onDismissLinkFeedback: () -> Unit,
    val onViewRawData: (RequestSummary) -> Unit,
)

/**
 * 概览页面（docs/ARCHITECTURE.md §11.2 的 Overview 模板）。
 *
 * 每张卡片各有一个状态容器，单张失败不影响其他卡片。公告与更新提示的 Markdown 不加载外部图片，
 * 链接交给 `LinkOpener`。确认更新提示是不可撤销写入，经风险确认流程处理。
 */
@Composable
internal fun OverviewScreen(
    state: OverviewUiState,
    callbacks: OverviewCallbacks,
    modifier: Modifier = Modifier,
) {
    val confirmation = rememberRiskConfirmation()
    val acknowledgeTitle: String = stringResource(R.string.overview_update_ack_title)
    val acknowledgeSummary: String = stringResource(R.string.overview_update_ack_summary)
    val acknowledgeLabel: String = stringResource(R.string.overview_action_acknowledge)
    val acknowledgeAction: RiskAction =
        remember(acknowledgeTitle, acknowledgeSummary, acknowledgeLabel) {
            RiskAction(
                level = acknowledgeUpdateNoticeRisk,
                title = acknowledgeTitle,
                summary = acknowledgeSummary,
                confirmLabel = acknowledgeLabel,
            )
        }
    Box(modifier = modifier.fillMaxSize()) {
        MaiOverviewTemplate(
            title = stringResource(R.string.overview_title),
            actions = {
                MaiButton(
                    text = stringResource(R.string.overview_action_refresh),
                    onClick = callbacks.onRefresh,
                )
            },
            cards = {
                item { StatusCard(state = state.status, onRetry = callbacks.onRefresh, onViewRawData = callbacks.onViewRawData) }
                item { CompatibilityCard(compatibility = state.compatibility) }
                item { NewsCard(state = state.news, callbacks = callbacks) }
                if (state.updateNotice !is ContentState.Empty) {
                    item {
                        UpdateNoticeCard(
                            state = state.updateNotice,
                            onOpen = callbacks.onOpenUpdateNotice,
                            onRetry = callbacks.onRefreshUpdateNotice,
                            onViewRawData = callbacks.onViewRawData,
                        )
                    }
                }
                item { PinnedCard(state = state, callbacks = callbacks) }
            },
        )
        val sheet: OverviewSheet? = state.sheet
        if (sheet != null) {
            Box(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            ) {
                OverviewSheetHost(
                    state = state,
                    sheet = sheet,
                    callbacks = callbacks,
                    acknowledgeAction = acknowledgeAction,
                    onRequestAcknowledge = { action ->
                        confirmation.request(action = action, onConfirmed = callbacks.onAcknowledge)
                    },
                )
            }
        }
        // 链接在公告与更新提示的底部面板内点击；提示画在面板之上的叠加层，展开面板时仍然可见。
        val linkFeedback: LinkResult? = state.linkFeedback
        if (linkFeedback != null) {
            LinkFeedbackBar(
                result = linkFeedback,
                onDismiss = callbacks.onDismissLinkFeedback,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(MaiSpacing.page),
            )
        }
        confirmation.Host()
    }
}

/**
 * 数据卡片的原始数据入口：失败状态经 `Contract` 错误显示按钮，打开失败请求的方法与路径模板
 * （docs/ARCHITECTURE.md §7.4 第 3 条）。其他状态返回 null，不显示入口。
 */
private fun ContentState<*>.viewRawData(onViewRawData: (RequestSummary) -> Unit): (() -> Unit)? =
    (this as? ContentState.Failed)?.error?.request?.let { request -> { onViewRawData(request) } }

@Composable
private fun StatusCard(
    state: ContentState<InstanceStatus>,
    onRetry: () -> Unit,
    onViewRawData: (RequestSummary) -> Unit,
) {
    MaiCard(title = stringResource(R.string.overview_status_title)) {
        MaiStateContainer(
            state = state,
            onRetry = onRetry,
            onViewRawData = state.viewRawData(onViewRawData),
            empty = {},
        ) { status: InstanceStatus ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiStatusPill(
                    text =
                        stringResource(
                            if (status.running) R.string.overview_status_running else R.string.overview_status_stopped,
                        ),
                    status = if (status.running) MaiStatus.Success else MaiStatus.Danger,
                )
                InfoRow(label = stringResource(R.string.overview_status_uptime), value = uptimeText(status.uptime))
                InfoRow(label = stringResource(R.string.overview_status_version), value = status.version)
                status.startedAt?.let { startedAt ->
                    InfoRow(
                        label = stringResource(R.string.overview_status_started_at),
                        value = instantText(startedAt),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompatibilityCard(compatibility: CompatibilityUi?) {
    MaiCard(title = stringResource(R.string.overview_compatibility_title)) {
        if (compatibility == null) {
            MaiLoadingState()
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiStatusPill(
                    text =
                        stringResource(
                            if (compatibility.verified) {
                                R.string.overview_compatibility_verified
                            } else {
                                R.string.overview_compatibility_unverified
                            },
                        ),
                    status = if (compatibility.verified) MaiStatus.Success else MaiStatus.Warning,
                )
                MaiText(
                    text =
                        stringResource(
                            if (compatibility.verified) {
                                R.string.overview_compatibility_supported_message
                            } else {
                                R.string.overview_compatibility_unverified_message
                            },
                        ),
                    role = MaiTextRole.Body,
                )
                MaiText(
                    text =
                        stringResource(
                            R.string.overview_compatibility_range,
                            compatibility.minSupported,
                            compatibility.maxSupported,
                        ),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
    }
}

@Composable
private fun NewsCard(
    state: ContentState<List<NewsEntry>>,
    callbacks: OverviewCallbacks,
) {
    MaiCard(title = stringResource(R.string.overview_news_title)) {
        MaiStateContainer(
            state = state,
            onRetry = callbacks.onRefresh,
            onViewRawData = state.viewRawData(callbacks.onViewRawData),
            empty = {
                MaiEmptyState(
                    title = stringResource(R.string.overview_news_empty_title),
                    description = stringResource(R.string.overview_news_empty_body),
                    actionLabel = stringResource(R.string.overview_action_refresh),
                    onAction = callbacks.onRefresh,
                )
            },
        ) { entries: List<NewsEntry> ->
            Column(modifier = Modifier.fillMaxWidth()) {
                entries.forEach { entry ->
                    MaiListRow(
                        title = entry.title,
                        subtitle = newsSubtitle(entry),
                        trailing =
                            if (entry.pinned) {
                                {
                                    MaiStatusPill(
                                        text = stringResource(R.string.overview_news_pinned),
                                        status = MaiStatus.Info,
                                    )
                                }
                            } else {
                                null
                            },
                        onClick = { callbacks.onOpenNews(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateNoticeCard(
    state: ContentState<UpdateNotice>,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onViewRawData: (RequestSummary) -> Unit,
) {
    MaiCard(title = stringResource(R.string.overview_update_title)) {
        MaiStateContainer(
            state = state,
            onRetry = onRetry,
            onViewRawData = state.viewRawData(onViewRawData),
            empty = {},
        ) { notice: UpdateNotice ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                if (notice.versions.isNotEmpty()) {
                    MaiText(
                        text = stringResource(R.string.overview_update_versions, notice.versions.joinToString(", ")),
                        role = MaiTextRole.Body,
                    )
                }
                MaiButton(
                    text = stringResource(R.string.overview_action_view_detail),
                    onClick = onOpen,
                    style = MaiButtonStyle.Secondary,
                )
            }
        }
    }
}

@Composable
private fun PinnedCard(
    state: OverviewUiState,
    callbacks: OverviewCallbacks,
) {
    MaiCard(title = stringResource(R.string.overview_pinned_title)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.pinnedAreas.isEmpty()) {
                MaiText(
                    text = stringResource(R.string.overview_pinned_empty_body),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
            } else {
                state.pinnedAreas.forEach { area ->
                    PinnedAreaRow(area = area, onClick = { callbacks.onOpenArea(area.entry) })
                }
            }
            MaiButton(
                text =
                    stringResource(
                        if (state.pinnedAreas.isEmpty()) {
                            R.string.overview_action_add_pinned
                        } else {
                            R.string.overview_action_manage_pinned
                        },
                    ),
                onClick = callbacks.onOpenPinnedPicker,
                style = MaiButtonStyle.Text,
            )
        }
    }
}

@Composable
private fun PinnedAreaRow(
    area: AreaDescriptor,
    onClick: () -> Unit,
) {
    MaiListRow(
        title = stringResource(area.title),
        leading = { MaiIcon(imageVector = area.icon, contentDescription = null) },
        trailing = { MaiIcon(imageVector = MaiIcons.Navigation.expand, contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            modifier = Modifier.weight(1f),
        )
        MaiText(text = value, role = MaiTextRole.Body)
    }
}

@Composable
private fun LinkFeedbackBar(
    result: LinkResult,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text: String =
        when (result) {
            LinkResult.NoBrowser -> stringResource(R.string.overview_link_no_browser)
            LinkResult.Unsupported -> stringResource(R.string.overview_link_unsupported)
            LinkResult.Opened -> return
        }
    MaiCard(
        modifier =
            modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiIcon(
                imageVector = MaiIcons.Status.warning,
                contentDescription = null,
                tint = MaiColor.warning,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiText(
                text = text,
                role = MaiTextRole.Body,
                modifier = Modifier.weight(1f),
            )
            MaiIconButton(
                icon = MaiIcons.Navigation.close,
                contentDescription = stringResource(R.string.overview_link_feedback_dismiss),
                onClick = onDismiss,
            )
        }
    }
}

private fun OverviewSampleState(): OverviewUiState =
    OverviewUiState(
        status =
            ContentState.Content(
                InstanceStatus(
                    running = true,
                    uptime = Duration.ofHours(26).plusMinutes(12),
                    version = "1.2.4",
                    startedAt = Instant.parse("2026-11-03T08:12:45Z"),
                ),
            ),
        compatibility =
            CompatibilityUi(
                verified = true,
                minSupported = "1.2.0",
                maxSupported = "1.2.4",
            ),
        news =
            ContentState.Content(
                listOf(
                    NewsEntry(
                        id = "release",
                        title = "主程序 1.2.4 发布",
                        summary = "概览页所需的状态接口已就绪。",
                        content = "# 正文\n\n包含 **加粗** 文本与[更新日志](changelog_dev.md)链接。",
                        url = "https://example.com/news",
                        source = "官方公告",
                        publishedAt = Instant.parse("2026-10-31T12:00:00Z"),
                        pinned = true,
                    ),
                    NewsEntry(
                        id = "maintenance",
                        title = "服务维护通知",
                        summary = "本周日凌晨进行服务维护。",
                        content = "",
                        url = "",
                        source = "官方公告",
                        publishedAt = null,
                        pinned = false,
                    ),
                ),
            ),
        updateNotice =
            ContentState.Content(
                UpdateNotice(
                    currentVersion = "1.2.4",
                    fromVersion = "1.2.3",
                    versions = listOf("1.2.4", "1.2.3"),
                    content = "# 麦麦已从 v1.2.3 更新到 v1.2.4\n\n- 概览页显示实例状态与公告",
                    incompatiblePlugins = emptyList(),
                ),
            ),
    )

@MaiPreviews
@Composable
private fun OverviewScreenPreview() {
    OverviewPreviewHost {
        OverviewScreen(state = OverviewSampleState(), callbacks = PreviewCallbacks)
    }
}

@MaiPreviews
@Composable
private fun OverviewScreenLoadingPreview() {
    OverviewPreviewHost {
        OverviewScreen(state = OverviewUiState(), callbacks = PreviewCallbacks)
    }
}

@MaiPreviews
@Composable
private fun OverviewScreenPartialPreview() {
    val content: OverviewUiState = OverviewSampleState()
    val news: List<NewsEntry> = (content.news as ContentState.Content).value
    val partial: OverviewUiState =
        content.copy(
            news =
                ContentState.Content(
                    value = news,
                    partialErrors =
                        listOf(
                            ApiError.Http(
                                request = RequestSummary(method = "GET", pathTemplate = "/api/webui/news"),
                                status = 502,
                                message = "资讯服务返回 HTTP 503",
                            ),
                        ),
                ),
        )
    OverviewPreviewHost {
        OverviewScreen(state = partial, callbacks = PreviewCallbacks)
    }
}

@MaiPreviews
@Composable
private fun OverviewScreenFailedPreview() {
    val failed: OverviewUiState =
        OverviewSampleState().copy(
            status =
                ContentState.Failed(
                    ApiError.Network(
                        request = RequestSummary(method = "GET", pathTemplate = "/api/webui/system/status"),
                        failure = NetworkFailure.Timeout,
                    ),
                ),
            news =
                ContentState.Failed(
                    ApiError.Network(
                        request = RequestSummary(method = "GET", pathTemplate = "/api/webui/news"),
                        failure = NetworkFailure.Unreachable,
                    ),
                ),
        )
    OverviewPreviewHost {
        OverviewScreen(state = failed, callbacks = PreviewCallbacks)
    }
}

@Composable
private fun OverviewPreviewHost(content: @Composable () -> Unit) {
    val previewLinkOpener: LinkOpener = remember { LinkOpener { LinkResult.Opened } }
    CompositionLocalProvider(
        LocalUnlockGate provides PreviewUnlockGate,
        LocalLinkOpener provides previewLinkOpener,
    ) {
        MaiPreviewSurface {
            content()
        }
    }
}

private val PreviewCallbacks: OverviewCallbacks =
    OverviewCallbacks(
        onRefresh = {},
        onRefreshUpdateNotice = {},
        onOpenNews = {},
        onOpenUpdateNotice = {},
        onOpenPinnedPicker = {},
        onTogglePinned = {},
        onAcknowledge = {},
        onDismissAcknowledge = {},
        onSheetExpandedChange = {},
        onDismissSheet = {},
        onOpenArea = {},
        onLinkResult = {},
        onDismissLinkFeedback = {},
        onViewRawData = {},
    )
