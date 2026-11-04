package io.github.chinokou.maipanel.feature.overview.ui.overview

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.contract.system.PluginUpdateStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiBottomSheet
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.titleRes
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.link.isHttpLink
import io.github.chinokou.maipanel.core.ui.markdown.MaiMarkdown
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.overview.R
import io.github.chinokou.maipanel.feature.overview.domain.IncompatiblePlugin
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import io.github.chinokou.maipanel.feature.overview.domain.UpdateNotice
import java.text.Collator
import java.util.Locale

/** 概览的底部面板宿主：按面板类型显示内容，展开状态由页面状态保存。 */
@Composable
internal fun OverviewSheetHost(
    state: OverviewUiState,
    sheet: OverviewSheet,
    callbacks: OverviewCallbacks,
    acknowledgeAction: RiskAction,
    onRequestAcknowledge: (RiskAction) -> Unit,
) {
    MaiBottomSheet(
        expanded = state.sheetExpanded,
        onExpandedChange = callbacks.onSheetExpandedChange,
    ) {
        when (sheet) {
            is OverviewSheet.NewsDetail -> {
                NewsDetailSheet(
                    entry = sheet.entry,
                    onLinkResult = callbacks.onLinkResult,
                    onClose = callbacks.onDismissSheet,
                )
            }

            OverviewSheet.UpdateNoticeDetail -> {
                val noticeState: ContentState<UpdateNotice> = state.updateNotice
                if (noticeState is ContentState.Content) {
                    UpdateNoticeSheet(
                        notice = noticeState.value,
                        acknowledge = state.acknowledge,
                        onRequestAcknowledge = { onRequestAcknowledge(acknowledgeAction) },
                        onDismissAcknowledge = callbacks.onDismissAcknowledge,
                        onLinkResult = callbacks.onLinkResult,
                        onClose = callbacks.onDismissSheet,
                    )
                }
            }

            OverviewSheet.PinnedAreaPicker -> {
                PinnedAreaPickerSheet(
                    groups = state.availableGroups,
                    pinnedAreas = state.pinnedAreas,
                    onToggle = callbacks.onTogglePinned,
                    onClose = callbacks.onDismissSheet,
                )
            }
        }
    }
}

@Composable
private fun NewsDetailSheet(
    entry: NewsEntry,
    onLinkResult: (LinkResult) -> Unit,
    onClose: () -> Unit,
) {
    val linkOpener: LinkOpener = LocalLinkOpener.current
    Column(modifier = Modifier.sheetColumn()) {
        SheetHeader(title = stringResource(R.string.overview_news_detail_title), onClose = onClose)
        MaiText(text = entry.title, role = MaiTextRole.Title)
        val subtitle: String = newsSubtitle(entry)
        if (subtitle.isNotEmpty()) {
            MaiText(text = subtitle, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        }
        if (isHttpLink(entry.url)) {
            MaiButton(
                text = stringResource(R.string.overview_action_open_link),
                onClick = { onLinkResult(linkOpener.open(entry.url)) },
                style = MaiButtonStyle.Secondary,
            )
        }
        MaiMarkdown(
            content = entry.content.ifEmpty { entry.summary },
            onLinkResult = onLinkResult,
        )
    }
}

@Composable
private fun UpdateNoticeSheet(
    notice: UpdateNotice,
    acknowledge: SubmitState,
    onRequestAcknowledge: () -> Unit,
    onDismissAcknowledge: () -> Unit,
    onLinkResult: (LinkResult) -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.sheetColumn()) {
        SheetHeader(title = stringResource(R.string.overview_update_detail_title), onClose = onClose)
        if (notice.versions.isNotEmpty()) {
            MaiText(
                text = stringResource(R.string.overview_update_versions, notice.versions.joinToString(", ")),
                role = MaiTextRole.Body,
            )
        }
        if (notice.currentVersion.isNotBlank()) {
            MaiText(
                text = stringResource(R.string.overview_update_current_version, notice.currentVersion),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        notice.fromVersion?.let { fromVersion ->
            MaiText(
                text = stringResource(R.string.overview_update_from_version, fromVersion),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        MaiMarkdown(content = notice.content, onLinkResult = onLinkResult)
        if (notice.incompatiblePlugins.isNotEmpty()) {
            MaiSection(title = stringResource(R.string.overview_update_incompatible_title)) {
                notice.incompatiblePlugins.forEach { plugin -> IncompatiblePluginRow(plugin = plugin) }
            }
        }
        MaiSubmitFeedback(state = acknowledge, onDismiss = onDismissAcknowledge)
        MaiButton(
            text = stringResource(R.string.overview_action_acknowledge),
            onClick = onRequestAcknowledge,
            enabled = acknowledge != SubmitState.Submitting,
            loading = acknowledge == SubmitState.Submitting,
        )
    }
}

@Composable
private fun IncompatiblePluginRow(plugin: IncompatiblePlugin) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiText(text = plugin.name, role = MaiTextRole.Subtitle)
        MaiText(
            text =
                stringResource(
                    R.string.overview_update_plugin_versions,
                    plugin.installedVersion,
                    plugin.hostMinVersion,
                    plugin.hostMaxVersion,
                ),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiText(text = pluginStatusText(plugin = plugin), role = MaiTextRole.Caption)
    }
}

@Composable
private fun pluginStatusText(plugin: IncompatiblePlugin): String =
    when (plugin.updateStatus) {
        PluginUpdateStatus.Available -> {
            plugin.updateVersion?.let { version ->
                stringResource(R.string.overview_update_plugin_available, version)
            } ?: stringResource(R.string.overview_update_plugin_unknown)
        }

        PluginUpdateStatus.Unavailable -> {
            stringResource(R.string.overview_update_plugin_unavailable)
        }

        PluginUpdateStatus.NotFound -> {
            stringResource(R.string.overview_update_plugin_not_found)
        }

        PluginUpdateStatus.CheckFailed -> {
            stringResource(R.string.overview_update_plugin_check_failed)
        }

        PluginUpdateStatus.Unknown -> {
            stringResource(R.string.overview_update_plugin_unknown)
        }
    }

@Composable
private fun PinnedAreaPickerSheet(
    groups: List<AreaGroupAreas>,
    pinnedAreas: List<AreaDescriptor>,
    onToggle: (String) -> Unit,
    onClose: () -> Unit,
) {
    val resources: Resources = LocalResources.current
    val locale: Locale = resources.configuration.locales.get(0)
    val sortedGroups: List<AreaGroupAreas> =
        remember(groups, locale, resources) {
            val collator: Collator = Collator.getInstance(locale)
            groups.map { group ->
                group.copy(
                    areas =
                        group.areas.sortedWith(
                            compareBy(collator) { area: AreaDescriptor -> resources.getString(area.title) },
                        ),
                )
            }
        }
    Column(modifier = Modifier.sheetColumn()) {
        SheetHeader(title = stringResource(R.string.overview_pinned_picker_title), onClose = onClose)
        if (sortedGroups.isEmpty()) {
            MaiText(
                text = stringResource(R.string.overview_pinned_empty_body),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
            )
        }
        sortedGroups.forEach { group: AreaGroupAreas ->
            MaiSection(title = stringResource(group.group.titleRes)) {
                group.areas.forEach { area ->
                    val pinned: Boolean = pinnedAreas.any { candidate -> candidate.id == area.id }
                    MaiListRow(
                        title = stringResource(area.title),
                        leading = { MaiIcon(imageVector = area.icon, contentDescription = null) },
                        trailing = {
                            MaiIcon(
                                imageVector = if (pinned) MaiIcons.Status.success else MaiIcons.Action.add,
                                contentDescription =
                                    stringResource(
                                        if (pinned) {
                                            R.string.overview_pinned_remove_description
                                        } else {
                                            R.string.overview_pinned_add_description
                                        },
                                    ),
                            )
                        },
                        onClick = { onToggle(area.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = title,
            role = MaiTextRole.Title,
            modifier = Modifier.weight(1f),
        )
        MaiIconButton(
            icon = MaiIcons.Navigation.close,
            contentDescription = stringResource(R.string.overview_action_close),
            onClick = onClose,
        )
    }
}

@Composable
private fun Modifier.sheetColumn(): Modifier =
    this
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(MaiSpacing.page)
