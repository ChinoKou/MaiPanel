package io.github.chinokou.maipanel.feature.home.ui.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.contract.system.PluginUpdateStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.link.isHttpLink
import io.github.chinokou.maipanel.core.ui.markdown.MaiMarkdown
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.IncompatiblePlugin
import io.github.chinokou.maipanel.feature.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.home.domain.UPDATE_NOTICE_ID
import io.github.chinokou.maipanel.feature.home.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.home.domain.acknowledgeUpdateNoticeRisk
import io.github.chinokou.maipanel.feature.home.ui.home.newsSubtitle

/** 通知详情的回调；由 Route 传给无状态的页面。 */
internal class NotificationDetailCallbacks(
    val onBack: () -> Unit,
    val onAcknowledge: () -> Unit,
    val onDismissAcknowledge: () -> Unit,
    val onRetry: () -> Unit,
    val onViewRawData: (RequestSummary) -> Unit,
)

/**
 * 通知详情（docs/ARCHITECTURE.md §11.2 的详情模板）。
 *
 * 更新提示的"知道了"是不可撤销写入，经风险确认后调用共享来源；公告详情只读取。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun NotificationDetailScreen(
    state: NotificationDetailUiState,
    callbacks: NotificationDetailCallbacks,
    modifier: Modifier = Modifier,
) {
    val confirmation = rememberRiskConfirmation()
    val linkOpener: LinkOpener = LocalLinkOpener.current
    var linkFeedback: LinkResult? by remember { mutableStateOf(null) }
    val isUpdateNotice: Boolean = state.noticeId == UPDATE_NOTICE_ID
    val acknowledgeTitle: String = stringResource(R.string.home_update_ack_title)
    val acknowledgeSummary: String = stringResource(R.string.home_update_ack_summary)
    val acknowledgeLabel: String = stringResource(R.string.home_action_acknowledge)
    val acknowledgeAction: RiskAction =
        remember(acknowledgeTitle, acknowledgeSummary, acknowledgeLabel) {
            RiskAction(
                level = acknowledgeUpdateNoticeRisk,
                title = acknowledgeTitle,
                summary = acknowledgeSummary,
                confirmLabel = acknowledgeLabel,
            )
        }
    val submitState: SubmitState = state.updateNotice.acknowledge
    MaiDetailTemplate(
        title =
            stringResource(
                if (isUpdateNotice) R.string.home_update_detail_title else R.string.home_news_detail_title,
            ),
        modifier = modifier,
        onBack = callbacks.onBack,
        summary = {
            if (isUpdateNotice) {
                UpdateNoticeSummary(state = state.updateNotice.notice)
            } else {
                NewsSummary(state = state)
            }
        },
        primaryAction =
            if (isUpdateNotice) {
                {
                    MaiButton(
                        text = acknowledgeLabel,
                        onClick = { confirmation.request(action = acknowledgeAction, onConfirmed = callbacks.onAcknowledge) },
                        enabled = submitState != SubmitState.Submitting,
                        loading = submitState == SubmitState.Submitting,
                    )
                }
            } else {
                null
            },
        sections = {
            if (isUpdateNotice) {
                item(key = "update-notice-content") {
                    UpdateNoticeContent(
                        state = state.updateNotice.notice,
                        onRetry = callbacks.onRetry,
                        onViewRawData = callbacks.onViewRawData,
                        onLinkResult = { result -> linkFeedback = result.takeIf { it != LinkResult.Opened } },
                    )
                }
                item(key = "update-notice-feedback") {
                    MaiSubmitFeedback(state = submitState, onDismiss = callbacks.onDismissAcknowledge)
                }
            } else {
                item(key = "news-content") {
                    NewsContent(
                        state = state,
                        onRetry = callbacks.onRetry,
                        onViewRawData = callbacks.onViewRawData,
                        onOpenLink = { url -> linkFeedback = linkOpener.open(url).takeIf { it != LinkResult.Opened } },
                        onLinkResult = { result -> linkFeedback = result.takeIf { it != LinkResult.Opened } },
                    )
                }
            }
            item(key = "link-feedback") {
                val feedback: LinkResult? = linkFeedback
                if (feedback != null) {
                    MaiText(
                        text = linkFeedbackText(feedback),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Danger,
                    )
                }
            }
        },
    )
    confirmation.Host()
}

@Composable
private fun linkFeedbackText(result: LinkResult): String =
    when (result) {
        LinkResult.NoBrowser -> stringResource(R.string.home_link_no_browser)
        LinkResult.Unsupported -> stringResource(R.string.home_link_unsupported)
        LinkResult.Opened -> ""
    }

@Composable
private fun UpdateNoticeSummary(state: ContentState<UpdateNotice>) {
    val notice: UpdateNotice = (state as? ContentState.Content<UpdateNotice>)?.value ?: return
    MaiSection(title = stringResource(R.string.home_update_title)) {
        if (notice.versions.isNotEmpty()) {
            MaiText(
                text = stringResource(R.string.home_update_versions, notice.versions.joinToString(", ")),
                role = MaiTextRole.Body,
            )
        }
        if (notice.currentVersion.isNotBlank()) {
            MaiText(
                text = stringResource(R.string.home_update_current_version, notice.currentVersion),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        notice.fromVersion?.let { fromVersion ->
            MaiText(
                text = stringResource(R.string.home_update_from_version, fromVersion),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

@Composable
private fun NewsSummary(state: NotificationDetailUiState) {
    val entries: List<NewsEntry> =
        (state.news as? ContentState.Content<List<NewsEntry>>)?.value ?: return
    val entry: NewsEntry = entries.firstOrNull { candidate -> candidate.id == state.noticeId } ?: return
    MaiSection(title = entry.title) {
        MaiText(text = newsSubtitle(entry), role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
    }
}

@Composable
private fun UpdateNoticeContent(
    state: ContentState<UpdateNotice>,
    onRetry: () -> Unit,
    onViewRawData: (RequestSummary) -> Unit,
    onLinkResult: (LinkResult) -> Unit,
) {
    MaiStateContainer(
        state = state,
        onRetry = onRetry,
        onViewRawData = state.viewRawData(onViewRawData),
        empty = {},
    ) { notice: UpdateNotice ->
        MaiMarkdown(content = notice.content, onLinkResult = onLinkResult)
        if (notice.incompatiblePlugins.isNotEmpty()) {
            MaiSection(title = stringResource(R.string.home_update_incompatible_title)) {
                notice.incompatiblePlugins.forEach { plugin -> IncompatiblePluginRow(plugin = plugin) }
            }
        }
    }
}

@Composable
private fun NewsContent(
    state: NotificationDetailUiState,
    onRetry: () -> Unit,
    onViewRawData: (RequestSummary) -> Unit,
    onOpenLink: (String) -> Unit,
    onLinkResult: (LinkResult) -> Unit,
) {
    MaiStateContainer(
        state = state.news,
        onRetry = onRetry,
        onViewRawData = state.news.viewRawData(onViewRawData),
        empty = {
            MaiText(
                text = stringResource(R.string.home_news_not_found),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
            )
        },
    ) { entries: List<NewsEntry> ->
        val entry: NewsEntry? = entries.firstOrNull { candidate -> candidate.id == state.noticeId }
        if (entry == null) {
            MaiText(
                text = stringResource(R.string.home_news_not_found),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
            )
        } else {
            if (isHttpLink(entry.url)) {
                MaiButton(
                    text = stringResource(R.string.home_action_open_link),
                    onClick = { onOpenLink(entry.url) },
                    style = MaiButtonStyle.Secondary,
                )
            }
            MaiMarkdown(
                content = entry.content.ifEmpty { entry.summary },
                onLinkResult = onLinkResult,
            )
        }
    }
}

@Composable
private fun IncompatiblePluginRow(plugin: IncompatiblePlugin) {
    MaiText(text = plugin.name, role = MaiTextRole.Subtitle)
    MaiText(
        text =
            stringResource(
                R.string.home_update_plugin_versions,
                plugin.installedVersion,
                plugin.hostMinVersion,
                plugin.hostMaxVersion,
            ),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
    MaiText(text = pluginStatusText(plugin = plugin), role = MaiTextRole.Caption)
}

@Composable
private fun pluginStatusText(plugin: IncompatiblePlugin): String =
    when (plugin.updateStatus) {
        PluginUpdateStatus.Available -> {
            plugin.updateVersion?.let { version ->
                stringResource(R.string.home_update_plugin_available, version)
            } ?: stringResource(R.string.home_update_plugin_unknown)
        }

        PluginUpdateStatus.Unavailable -> {
            stringResource(R.string.home_update_plugin_unavailable)
        }

        PluginUpdateStatus.NotFound -> {
            stringResource(R.string.home_update_plugin_not_found)
        }

        PluginUpdateStatus.CheckFailed -> {
            stringResource(R.string.home_update_plugin_check_failed)
        }

        PluginUpdateStatus.Unknown -> {
            stringResource(R.string.home_update_plugin_unknown)
        }
    }

private fun ContentState<*>.viewRawData(onViewRawData: (RequestSummary) -> Unit): (() -> Unit)? =
    (this as? ContentState.Failed)?.error?.request?.let { request ->
        { onViewRawData(request) }
    }
