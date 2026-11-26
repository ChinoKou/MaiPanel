package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactStatusGrid
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiModuleCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopeMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopeMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusCellItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiSummaryRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.editor.ConfigSectionHubHeaderContent
import io.github.chinokou.maipanel.core.ui.editor.hubTitleCollapseGraphicsLayer
import io.github.chinokou.maipanel.core.ui.editor.rememberHubScrollProgress
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageId
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_PAGE_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_TAB_ID
import io.github.chinokou.maipanel.feature.config.R
import java.util.Locale

private const val IDENTITY_TAB_ID: String = "common.identity"
private const val CHAT_TAB_ID: String = "common.chat"
private const val MEMORY_TAB_ID: String = "common.memory"
private const val MESSAGES_TAB_ID: String = "common.messages"
private const val PLACEHOLDER_METRIC: String = "--"
private const val SEPARATOR_DOT: String = " · "
private const val MEMORY_SWITCH_TOTAL: Int = 4
private const val KEY_IDENTITY_HERO: String = "overview_identity_hero"
private const val KEY_MODULES_HUB: String = "overview_modules_hub"
private const val KEY_MODULES_WIDE_GRID: String = "overview_modules_wide_grid"
private const val KEY_MODULE_CHAT: String = "overview_module_chat"
private const val KEY_MODULE_MEMORY: String = "overview_module_memory"
private const val KEY_MODULE_MESSAGES: String = "overview_module_messages"
private const val KEY_MODULE_SHARED: String = "overview_module_shared"
private const val KEY_ADVANCED_FOOTER: String = "overview_advanced_footer"
private const val MODULES_HUB_ITEM_INDEX: Int = 1

/**
 * 麦麦设置的概览页面（docs/ARCHITECTURE.md §11.8）。
 *
 * 按常用组的五个页签组织信息结构：顶部展示身份总览、实时核心指标与身份直达条，
 * 下方以居中总览标题卡片统领聊天与回复、记忆与学习、消息与显示、共享组以及全部分区/源码入口；
 * 上滑过程标题卡片朝左上角缩小渐隐，待其贴合顶部边缘后触发顶栏标题平滑切换。
 */
@Composable
internal fun OverviewPage(
    overview: OverviewContent,
    callbacks: BotSettingsCallbacks,
    wide: Boolean,
    onModulesStickyChanged: (Boolean) -> Unit = {},
) {
    OverviewPageBody(
        overview = overview,
        wide = wide,
        onOpenDrawer = callbacks.onOpenDrawer,
        onSelectTarget = callbacks.onSelectOverviewTarget,
        onModulesStickyChanged = onModulesStickyChanged,
    )
}

@Composable
private fun OverviewPageBody(
    overview: OverviewContent,
    wide: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectTarget: (String, String?, SharedGroupKind?, String?) -> Unit,
    onModulesStickyChanged: (Boolean) -> Unit = {},
) {
    val snapshot: OverviewSnapshot = overview.snapshot
    val tabStatuses: Map<String, ScopeStatus> = overview.tabs.associate { tab -> tab.tabId to tab.status }
    val listState = rememberLazyListState()
    var hubHeaderHeightPx: Int by remember { mutableIntStateOf(0) }
    val hubScroll =
        rememberHubScrollProgress(
            listState = listState,
            hubKey = KEY_MODULES_HUB,
            hubItemIndex = MODULES_HUB_ITEM_INDEX,
            headerHeightPx = hubHeaderHeightPx,
        )

    LaunchedEffect(hubScroll.sticky) {
        onModulesStickyChanged(hubScroll.sticky)
    }
    DisposableEffect(Unit) {
        onDispose { onModulesStickyChanged(false) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        item(key = KEY_IDENTITY_HERO) {
            OverviewIdentityHeroCard(
                snapshot = snapshot,
                identityStatus = tabStatuses[IDENTITY_TAB_ID] ?: ScopeStatus.NotOpened,
                wide = wide,
                onOpenDrawer = onOpenDrawer,
                onSelectTarget = onSelectTarget,
            )
        }
        item(key = KEY_MODULES_HUB) {
            OverviewModulesHubCard(
                collapseProgress = hubScroll.collapseProgress,
                onHeaderHeightMeasured = { measured -> hubHeaderHeightPx = measured },
            )
        }
        if (wide) {
            item(key = KEY_MODULES_WIDE_GRID) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        ChatOverviewCard(
                            snapshot = snapshot,
                            status = tabStatuses[CHAT_TAB_ID] ?: ScopeStatus.NotOpened,
                            onSelectTarget = onSelectTarget,
                        )
                        MessagesOverviewCard(
                            snapshot = snapshot,
                            status = tabStatuses[MESSAGES_TAB_ID] ?: ScopeStatus.NotOpened,
                            onSelectTarget = onSelectTarget,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        MemoryOverviewCard(
                            snapshot = snapshot,
                            status = tabStatuses[MEMORY_TAB_ID] ?: ScopeStatus.NotOpened,
                            onSelectTarget = onSelectTarget,
                        )
                        SharedGroupsOverviewCard(
                            snapshot = snapshot,
                            status = tabStatuses[SHARED_GROUPS_TAB_ID] ?: ScopeStatus.NotOpened,
                            onSelectSharedKind = { kind ->
                                onSelectTarget(SHARED_GROUPS_TAB_ID, SHARED_GROUPS_PAGE_ID, kind, null)
                            },
                        )
                    }
                }
            }
        } else {
            item(key = KEY_MODULE_CHAT) {
                ChatOverviewCard(
                    snapshot = snapshot,
                    status = tabStatuses[CHAT_TAB_ID] ?: ScopeStatus.NotOpened,
                    onSelectTarget = onSelectTarget,
                )
            }
            item(key = KEY_MODULE_MEMORY) {
                MemoryOverviewCard(
                    snapshot = snapshot,
                    status = tabStatuses[MEMORY_TAB_ID] ?: ScopeStatus.NotOpened,
                    onSelectTarget = onSelectTarget,
                )
            }
            item(key = KEY_MODULE_MESSAGES) {
                MessagesOverviewCard(
                    snapshot = snapshot,
                    status = tabStatuses[MESSAGES_TAB_ID] ?: ScopeStatus.NotOpened,
                    onSelectTarget = onSelectTarget,
                )
            }
            item(key = KEY_MODULE_SHARED) {
                SharedGroupsOverviewCard(
                    snapshot = snapshot,
                    status = tabStatuses[SHARED_GROUPS_TAB_ID] ?: ScopeStatus.NotOpened,
                    onSelectSharedKind = { kind ->
                        onSelectTarget(SHARED_GROUPS_TAB_ID, SHARED_GROUPS_PAGE_ID, kind, null)
                    },
                )
            }
        }
        item(key = KEY_ADVANCED_FOOTER) {
            OverviewAdvancedFooter(
                allSectionsTarget = overview.allSectionsTarget,
                sourceTarget = overview.sourceTarget,
                onSelectTarget = onSelectTarget,
            )
        }
    }
}

@Composable
private fun OverviewIdentityHeroCard(
    snapshot: OverviewSnapshot,
    identityStatus: ScopeStatus,
    wide: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectTarget: (String, String?, SharedGroupKind?, String?) -> Unit,
) {
    val ready: Boolean = snapshot.loadState == OverviewSnapshotState.Ready
    val nickname: String = snapshot.nickname.ifBlank { stringResource(R.string.config_bot_overview_unnamed) }
    val switchesMetric: String =
        if (ready) {
            stringResource(
                R.string.config_bot_overview_meter_value,
                snapshot.enabledCoreSwitchCount,
                snapshot.totalCoreSwitchCount,
            )
        } else {
            PLACEHOLDER_METRIC
        }
    val personaMetric: String =
        if (ready) {
            stringResource(R.string.config_bot_overview_stat_persona_value, snapshot.configuredPersonaCount)
        } else {
            PLACEHOLDER_METRIC
        }
    val contextMetric: String =
        if (ready && (snapshot.maxContextSize != null || snapshot.maxPrivateContextSize != null)) {
            stringResource(
                R.string.config_bot_overview_quota_context_value,
                snapshot.maxContextSize ?: 0,
                snapshot.maxPrivateContextSize ?: 0,
            )
        } else {
            PLACEHOLDER_METRIC
        }
    val sharedMetric: String =
        if (ready) {
            stringResource(R.string.config_bot_overview_stat_shared_value, snapshot.totalSharedGroupCount)
        } else {
            PLACEHOLDER_METRIC
        }
    val activationFraction: Float =
        if (ready && snapshot.totalCoreSwitchCount > 0) {
            snapshot.enabledCoreSwitchCount.toFloat() / snapshot.totalCoreSwitchCount.toFloat()
        } else {
            0f
        }
    val identitySubtitle: String? =
        if (ready) {
            buildHeroSubtitle(snapshot = snapshot)
        } else {
            null
        }

    MaiCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiIconBadge(
                    icon = MaiIcons.BotSettings.identity,
                    size = MaiIconBadgeSize.Large,
                    tone = MaiIconBadgeTone.Accent,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiText(
                            text = nickname,
                            role = MaiTextRole.Title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ScopeAbnormalPill(status = identityStatus)
                    }
                    if (!identitySubtitle.isNullOrBlank()) {
                        MaiText(
                            text = identitySubtitle,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!wide) {
                    MaiButton(
                        text = stringResource(R.string.config_bot_overview_action_catalog),
                        onClick = onOpenDrawer,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        icon = MaiIcons.Navigation.menu,
                        modifier = Modifier.testTag(ConfigTestTags.BOT_MENU),
                    )
                }
            }

            MaiScopePanel {
                MaiScopeMetricRow(
                    metrics =
                        listOf(
                            MaiScopeMetric(
                                label = stringResource(R.string.config_bot_overview_stat_persona),
                                value = personaMetric,
                                valueColor =
                                    if (ready && snapshot.configuredPersonaCount > 0) {
                                        MaiColor.success
                                    } else {
                                        null
                                    },
                            ),
                            MaiScopeMetric(
                                label = stringResource(R.string.config_bot_overview_stat_context),
                                value = contextMetric,
                            ),
                            MaiScopeMetric(
                                label = stringResource(R.string.config_bot_overview_stat_shared),
                                value = sharedMetric,
                            ),
                        ),
                )
                Spacer(modifier = Modifier.height(MaiSpacing.field))
                MaiMeter(
                    fraction = activationFraction,
                    label = stringResource(R.string.config_bot_overview_meter_label),
                    valueText = switchesMetric,
                    status = if (ready && snapshot.enabledCoreSwitchCount > 0) MaiStatus.Success else MaiStatus.Info,
                )
            }

            if (snapshot.loadState == OverviewSnapshotState.Loading) {
                MaiText(
                    text = stringResource(R.string.config_bot_overview_snapshot_loading),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            } else if (snapshot.loadState == OverviewSnapshotState.Unavailable) {
                MaiBanner(
                    title = stringResource(R.string.config_bot_overview_snapshot_unavailable),
                    status = MaiStatus.Warning,
                )
            }

            MaiCompactMetricStrip(
                items =
                    listOf(
                        MaiCompactMetricItem(
                            label = stringResource(R.string.config_bot_composed_identity_name_title),
                            value = identityNameShortValue(snapshot = snapshot, ready = ready),
                            onClick = {
                                onSelectTarget(IDENTITY_TAB_ID, ComposedPageId.Identity.value, null, "name")
                            },
                        ),
                        MaiCompactMetricItem(
                            label = stringResource(R.string.config_bot_composed_identity_persona_title),
                            value =
                                if (ready) {
                                    stringResource(
                                        R.string.config_bot_overview_ratio_of_three,
                                        snapshot.configuredPersonaCount,
                                    )
                                } else {
                                    PLACEHOLDER_METRIC
                                },
                            accentColor =
                                if (ready && snapshot.configuredPersonaCount > 0) {
                                    MaiColor.successText
                                } else {
                                    null
                                },
                            onClick = {
                                onSelectTarget(IDENTITY_TAB_ID, ComposedPageId.Identity.value, null, "persona")
                            },
                        ),
                        MaiCompactMetricItem(
                            label = stringResource(R.string.config_bot_composed_identity_prompt_title),
                            value = identityPromptShortValue(snapshot = snapshot, ready = ready),
                            accentColor =
                                if (ready && snapshot.hasAnyPromptConfigured()) {
                                    MaiColor.successText
                                } else {
                                    null
                                },
                            onClick = {
                                onSelectTarget(IDENTITY_TAB_ID, ComposedPageId.Identity.value, null, "prompt")
                            },
                        ),
                    ),
            )
        }
    }
}

/** 常用功能概览居中标题卡片：在身份总览与各模块卡片之间建立清晰的层级统领，并在上滑时向左上角缩小渐隐。 */
@Composable
private fun OverviewModulesHubCard(
    collapseProgress: Float,
    onHeaderHeightMeasured: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .onSizeChanged { size -> onHeaderHeightMeasured(size.height) },
    ) {
        MaiCard(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .hubTitleCollapseGraphicsLayer(collapseProgress = collapseProgress),
            contentPadding = PaddingValues(0.dp),
        ) {
            ConfigSectionHubHeaderContent(
                title = stringResource(R.string.config_bot_overview_modules_title),
                subtitle = stringResource(R.string.config_bot_overview_modules_subtitle),
                icon = MaiIcons.BotSettings.capabilities,
            )
        }
    }
}

@Composable
private fun ChatOverviewCard(
    snapshot: OverviewSnapshot,
    status: ScopeStatus,
    onSelectTarget: (String, String?, SharedGroupKind?, String?) -> Unit,
) {
    val ready: Boolean = snapshot.loadState == OverviewSnapshotState.Ready
    val behaviorCount: Int =
        listOf(
            snapshot.replyAtEnabled,
            snapshot.mentionedReplyEnabled,
            snapshot.inevitableAtReplyEnabled,
        ).count { enabled -> enabled == true }
    val behaviorAnyLoaded: Boolean =
        ready &&
            (snapshot.replyAtEnabled != null || snapshot.mentionedReplyEnabled != null || snapshot.inevitableAtReplyEnabled != null)

    MaiModuleCard(
        title = stringResource(R.string.config_bot_tab_chat),
        icon = MaiIcons.BotSettings.chat,
        domain = MaiDomain.Chat,
        headerTrailing = { ScopeAbnormalPill(status = status) },
        onHeaderClick = { onSelectTarget(CHAT_TAB_ID, ComposedPageId.Chat.value, null, null) },
    ) {
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_chat_behavior_title),
            subtitle =
                stringResource(
                    R.string.config_bot_overview_chat_behavior_sub,
                    shortFlagText(snapshot.replyAtEnabled, ready),
                    shortFlagText(snapshot.mentionedReplyEnabled, ready),
                    shortFlagText(snapshot.inevitableAtReplyEnabled, ready),
                ),
            value =
                if (behaviorAnyLoaded) {
                    stringResource(R.string.config_bot_overview_ratio_of_three, behaviorCount)
                } else {
                    PLACEHOLDER_METRIC
                },
            monospacedValue = true,
            onClick = { onSelectTarget(CHAT_TAB_ID, ComposedPageId.Chat.value, null, "behavior") },
        )
        MaiDivider()
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_chat_context_title),
            subtitle = stringResource(R.string.config_bot_composed_chat_context_subtitle),
            value =
                if (ready && (snapshot.maxContextSize != null || snapshot.maxPrivateContextSize != null)) {
                    stringResource(
                        R.string.config_bot_overview_quota_context_value,
                        snapshot.maxContextSize ?: 0,
                        snapshot.maxPrivateContextSize ?: 0,
                    )
                } else {
                    PLACEHOLDER_METRIC
                },
            monospacedValue = true,
            onClick = { onSelectTarget(CHAT_TAB_ID, ComposedPageId.Chat.value, null, "context") },
        )
        MaiDivider()
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_chat_frequency_title),
            subtitle = stringResource(R.string.config_bot_composed_chat_frequency_subtitle),
            value =
                if (ready && snapshot.talkValue != null) {
                    String.format(Locale.US, stringResource(R.string.config_bot_overview_talk_value_format), snapshot.talkValue)
                } else {
                    PLACEHOLDER_METRIC
                },
            monospacedValue = true,
            onClick = { onSelectTarget(CHAT_TAB_ID, ComposedPageId.Chat.value, null, "frequency") },
        )
        MaiDivider()
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_chat_debounce_title),
            subtitle = stringResource(R.string.config_bot_composed_chat_debounce_subtitle),
            value =
                if (ready && (snapshot.messageDebounceMode.isNotBlank() || snapshot.privateMessageDebounceMode.isNotBlank())) {
                    stringResource(
                        R.string.config_bot_overview_pair_summary,
                        debounceModeLabel(snapshot.messageDebounceMode),
                        debounceModeLabel(snapshot.privateMessageDebounceMode),
                    )
                } else {
                    stringResource(R.string.config_bot_overview_state_unknown)
                },
            onClick = { onSelectTarget(CHAT_TAB_ID, ComposedPageId.Chat.value, null, "debounce") },
        )
        MaiDivider()
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_chat_quote_title),
            subtitle = stringResource(R.string.config_bot_composed_chat_quote_subtitle),
            value =
                if (ready && (snapshot.groupQuoteFrequency.isNotBlank() || snapshot.privateQuoteFrequency.isNotBlank())) {
                    stringResource(
                        R.string.config_bot_overview_pair_summary,
                        quoteFrequencyLabel(snapshot.groupQuoteFrequency),
                        quoteFrequencyLabel(snapshot.privateQuoteFrequency),
                    )
                } else {
                    stringResource(R.string.config_bot_overview_state_unknown)
                },
            onClick = { onSelectTarget(CHAT_TAB_ID, ComposedPageId.Chat.value, null, "quote") },
        )
    }
}

@Composable
private fun MemoryOverviewCard(
    snapshot: OverviewSnapshot,
    status: ScopeStatus,
    onSelectTarget: (String, String?, SharedGroupKind?, String?) -> Unit,
) {
    val ready: Boolean = snapshot.loadState == OverviewSnapshotState.Ready
    val activeMemorySwitches: Int =
        listOf(
            snapshot.memoryEnabled,
            snapshot.personProfileEnabled,
            snapshot.heuristicRecallEnabled,
            snapshot.imageMemoryEnabled,
        ).count { enabled -> enabled == true }
    val memoryTrailingBadge: String? =
        if (ready) {
            stringResource(R.string.config_bot_overview_meter_value, activeMemorySwitches, MEMORY_SWITCH_TOTAL)
        } else {
            null
        }
    val openMemorySwitches: () -> Unit = {
        onSelectTarget(MEMORY_TAB_ID, ComposedPageId.Memory.value, null, "memory-switches")
    }

    MaiModuleCard(
        title = stringResource(R.string.config_bot_tab_memory),
        icon = MaiIcons.BotSettings.memory,
        domain = MaiDomain.Memory,
        headerTrailing = {
            ScopeAbnormalPill(status = status)
            if (!memoryTrailingBadge.isNullOrBlank()) {
                MaiTag(text = memoryTrailingBadge, tone = MaiTagTone.Domain(MaiDomain.Memory))
            }
        },
        onHeaderClick = { onSelectTarget(MEMORY_TAB_ID, ComposedPageId.Memory.value, null, null) },
    ) {
        MaiCompactStatusGrid(
            title = stringResource(R.string.config_bot_overview_memory_switches_title),
            items =
                listOf(
                    memorySwitchCell(
                        label = stringResource(R.string.config_bot_overview_memory_main),
                        value = snapshot.memoryEnabled,
                        ready = ready,
                    ),
                    memorySwitchCell(
                        label = stringResource(R.string.config_bot_overview_memory_profile),
                        value = snapshot.personProfileEnabled,
                        ready = ready,
                    ),
                    memorySwitchCell(
                        label = stringResource(R.string.config_bot_overview_memory_heuristic),
                        value = snapshot.heuristicRecallEnabled,
                        ready = ready,
                    ),
                    memorySwitchCell(
                        label = stringResource(R.string.config_bot_overview_memory_image),
                        value = snapshot.imageMemoryEnabled,
                        ready = ready,
                    ),
                ),
            onClick = openMemorySwitches,
        )
        Spacer(modifier = Modifier.height(MaiSpacing.inline))
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_memory_expression_title),
            subtitle =
                learningGlobalSubtitle(
                    use = snapshot.expressionGlobalUse,
                    learn = snapshot.expressionGlobalLearn,
                    ready = ready,
                ),
            value =
                learningRuleValueText(
                    ready = ready && snapshot.expressionGlobalUse != null,
                    extraCount = snapshot.expressionExtraRuleCount,
                ),
            monospacedValue = snapshot.expressionExtraRuleCount > 0,
            onClick = { onSelectTarget(MEMORY_TAB_ID, ComposedPageId.Memory.value, null, "expression-learning") },
        )
        MaiDivider()
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_memory_jargon_title),
            subtitle =
                learningGlobalSubtitle(
                    use = snapshot.jargonGlobalUse,
                    learn = snapshot.jargonGlobalLearn,
                    ready = ready,
                ),
            value =
                learningRuleValueText(
                    ready = ready && snapshot.jargonGlobalUse != null,
                    extraCount = snapshot.jargonExtraRuleCount,
                ),
            monospacedValue = snapshot.jargonExtraRuleCount > 0,
            onClick = { onSelectTarget(MEMORY_TAB_ID, ComposedPageId.Memory.value, null, "jargon-learning") },
        )
        MaiDivider()
        val emojiCapText: String = snapshot.emojiMaxRegNum?.toString() ?: PLACEHOLDER_METRIC
        val emojiSubtitle: String =
            if (snapshot.emojiDoReplaceEnabled == true) {
                stringResource(
                    R.string.config_bot_overview_emoji_sub_replace,
                    shortFlagText(snapshot.emojiContentFiltrationEnabled, ready),
                    shortFlagText(snapshot.emojiNewSendLogicEnabled, ready),
                    emojiCapText,
                    shortFlagText(snapshot.emojiCleanupEnabled, ready),
                )
            } else {
                stringResource(
                    R.string.config_bot_overview_emoji_sub,
                    shortFlagText(snapshot.emojiContentFiltrationEnabled, ready),
                    shortFlagText(snapshot.emojiNewSendLogicEnabled, ready),
                    emojiCapText,
                    shortFlagText(snapshot.emojiCleanupEnabled, ready),
                )
            }
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_memory_emoji_title),
            subtitle = emojiSubtitle,
            value =
                stringResource(
                    R.string.config_bot_overview_emoji_collect,
                    switchStateLabel(snapshot.stealEmojiEnabled, ready),
                ),
            onClick = { onSelectTarget(MEMORY_TAB_ID, ComposedPageId.Memory.value, null, "emoji") },
        )
    }
}

@Composable
private fun MessagesOverviewCard(
    snapshot: OverviewSnapshot,
    status: ScopeStatus,
    onSelectTarget: (String, String?, SharedGroupKind?, String?) -> Unit,
) {
    val ready: Boolean = snapshot.loadState == OverviewSnapshotState.Ready
    val replyProcOnCount: Int =
        listOf(
            snapshot.postProcessEnabled,
            snapshot.splitterEnabled,
            snapshot.typoEnabled,
        ).count { enabled -> enabled == true }
    val replyProcReady: Boolean =
        ready &&
            (snapshot.postProcessEnabled != null || snapshot.splitterEnabled != null || snapshot.typoEnabled != null)

    MaiModuleCard(
        title = stringResource(R.string.config_bot_tab_messages),
        icon = MaiIcons.BotSettings.messages,
        domain = MaiDomain.Monitor,
        headerTrailing = { ScopeAbnormalPill(status = status) },
        onHeaderClick = { onSelectTarget(MESSAGES_TAB_ID, ComposedPageId.Messages.value, null, null) },
    ) {
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_messages_filter_title),
            subtitle =
                if (ready) {
                    stringResource(
                        R.string.config_bot_composed_banned_summary,
                        snapshot.banWordsCount,
                        snapshot.banRegexCount,
                    )
                } else {
                    stringResource(R.string.config_bot_overview_state_unknown)
                },
            value =
                stringResource(
                    R.string.config_bot_overview_voice_value,
                    switchStateLabel(snapshot.voiceAsrEnabled, ready),
                ),
            onClick = { onSelectTarget(MESSAGES_TAB_ID, ComposedPageId.Messages.value, null, "message-filter") },
        )
        MaiDivider()
        val oversizeSummary: String =
            visualOversizeSummary(
                enabled = snapshot.handleOversizedImagesEnabled,
                method = snapshot.oversizedImageHandleMethod,
                maxSizeMb = snapshot.maxImageSizeMb,
                ready = ready,
            )
        val visualQualityText: String =
            if (ready && snapshot.imageQuality.isNotBlank()) {
                stringResource(
                    R.string.config_bot_overview_visual_quality_value,
                    imageQualityLabel(snapshot.imageQuality),
                )
            } else {
                stringResource(R.string.config_bot_overview_state_unknown)
            }
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_messages_visual_title),
            subtitle =
                stringResource(
                    R.string.config_bot_overview_visual_sub,
                    oversizeSummary,
                    shortFlagText(snapshot.imageCleanupEnabled, ready),
                ),
            value = visualQualityText,
            onClick = { onSelectTarget(MESSAGES_TAB_ID, ComposedPageId.Messages.value, null, "visual") },
        )
        MaiDivider()
        val splitterSummary: String =
            when {
                !ready || snapshot.splitterEnabled == null -> {
                    PLACEHOLDER_METRIC
                }

                snapshot.splitterEnabled == false -> {
                    stringResource(R.string.config_bot_overview_short_off)
                }

                snapshot.splitterMaxLength != null -> {
                    stringResource(
                        R.string.config_bot_overview_splitter_on_detail,
                        splitterModeLabel(snapshot.splitterMode),
                        snapshot.splitterMaxLength,
                    )
                }

                else -> {
                    splitterModeLabel(snapshot.splitterMode)
                }
            }
        MaiSummaryRow(
            label = stringResource(R.string.config_bot_composed_messages_reply_title),
            subtitle =
                stringResource(
                    R.string.config_bot_overview_reply_proc_sub,
                    shortFlagText(snapshot.postProcessEnabled, ready),
                    splitterSummary,
                    shortFlagText(snapshot.typoEnabled, ready),
                ),
            value =
                if (replyProcReady) {
                    stringResource(R.string.config_bot_overview_ratio_of_three, replyProcOnCount)
                } else {
                    PLACEHOLDER_METRIC
                },
            monospacedValue = true,
            onClick = { onSelectTarget(MESSAGES_TAB_ID, ComposedPageId.Messages.value, null, "reply-processing") },
        )
    }
}

@Composable
private fun SharedGroupsOverviewCard(
    snapshot: OverviewSnapshot,
    status: ScopeStatus,
    onSelectSharedKind: (SharedGroupKind) -> Unit,
) {
    val ready: Boolean = snapshot.loadState == OverviewSnapshotState.Ready
    val totalText: String? =
        if (ready) {
            stringResource(R.string.config_bot_overview_tile_shared_value, snapshot.totalSharedGroupCount)
        } else {
            null
        }
    val domainColor = MaiColor.domain(MaiDomain.Plugins)

    MaiModuleCard(
        title = stringResource(R.string.config_bot_tab_shared_groups),
        icon = MaiIcons.BotSettings.sharedGroups,
        domain = MaiDomain.Plugins,
        headerTrailing = {
            ScopeAbnormalPill(status = status)
            if (!totalText.isNullOrBlank()) {
                MaiTag(text = totalText, tone = MaiTagTone.Domain(MaiDomain.Plugins))
            }
        },
        onHeaderClick = { onSelectSharedKind(SharedGroupKind.Expression) },
    ) {
        MaiCompactMetricStrip(
            items =
                listOf(
                    MaiCompactMetricItem(
                        label = stringResource(R.string.config_bot_overview_shared_kind_expression),
                        value = if (ready) snapshot.expressionGroupCount.toString() else PLACEHOLDER_METRIC,
                        accentColor = if (ready && snapshot.expressionGroupCount > 0) domainColor else null,
                        onClick = { onSelectSharedKind(SharedGroupKind.Expression) },
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.config_bot_overview_shared_kind_jargon),
                        value = if (ready) snapshot.jargonGroupCount.toString() else PLACEHOLDER_METRIC,
                        accentColor = if (ready && snapshot.jargonGroupCount > 0) domainColor else null,
                        onClick = { onSelectSharedKind(SharedGroupKind.Jargon) },
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.config_bot_overview_shared_kind_memory),
                        value = if (ready) snapshot.memoryGroupCount.toString() else PLACEHOLDER_METRIC,
                        accentColor = if (ready && snapshot.memoryGroupCount > 0) domainColor else null,
                        onClick = { onSelectSharedKind(SharedGroupKind.Memory) },
                    ),
                ),
        )
    }
}

@Composable
private fun ScopeAbnormalPill(status: ScopeStatus) {
    when (status) {
        ScopeStatus.Unsaved -> {
            MaiStatusPill(
                text = stringResource(R.string.config_bot_overview_tab_unsaved),
                status = MaiStatus.Warning,
            )
        }

        ScopeStatus.Failed -> {
            MaiStatusPill(
                text = stringResource(R.string.config_bot_overview_tab_failed),
                status = MaiStatus.Danger,
            )
        }

        ScopeStatus.NotOpened, ScopeStatus.Synced -> {
            Unit
        }
    }
}

@Composable
private fun OverviewAdvancedFooter(
    allSectionsTarget: OverviewShortcutTarget?,
    sourceTarget: OverviewShortcutTarget?,
    onSelectTarget: (String, String?, SharedGroupKind?, String?) -> Unit,
) {
    if (allSectionsTarget == null && sourceTarget == null) {
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        allSectionsTarget?.let { target ->
            FooterShortcutCard(
                label = stringResource(R.string.config_bot_overview_footer_all, target.sectionCount),
                icon = MaiIcons.BotSettings.allSections,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onSelectTarget(target.tabId, target.pageId, null, null) },
            )
        }
        sourceTarget?.let { target ->
            FooterShortcutCard(
                label = stringResource(R.string.config_bot_overview_footer_source),
                icon = MaiIcons.BotSettings.source,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onSelectTarget(target.tabId, target.pageId, null, null) },
            )
        }
    }
}

@Composable
private fun FooterShortcutCard(
    label: String,
    icon: MaiIconRef,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    MaiCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiIconBadge(
                icon = icon,
                size = MaiIconBadgeSize.Small,
                tone = MaiIconBadgeTone.Neutral,
            )
            MaiText(
                text = label,
                role = MaiTextRole.Label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MaiIcon(
                ref = MaiIcons.Navigation.forward,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
            )
        }
    }
}

@Composable
private fun buildHeroSubtitle(snapshot: OverviewSnapshot): String {
    val aliasText: String =
        if (snapshot.aliasesPreview.isNotEmpty()) {
            val remaining: Int = snapshot.aliasCount - snapshot.aliasesPreview.size
            val joined: String =
                if (remaining > 0) {
                    snapshot.aliasesPreview.joinToString("、") +
                        " " +
                        stringResource(R.string.config_bot_overview_aliases_more, remaining)
                } else {
                    snapshot.aliasesPreview.joinToString("、")
                }
            stringResource(R.string.config_bot_overview_aliases_line, joined)
        } else {
            stringResource(R.string.config_bot_overview_no_aliases)
        }
    return if (snapshot.platformCount > 0) {
        aliasText + SEPARATOR_DOT + stringResource(R.string.config_bot_overview_platforms_count, snapshot.platformCount)
    } else {
        aliasText
    }
}

@Composable
private fun identityNameShortValue(
    snapshot: OverviewSnapshot,
    ready: Boolean,
): String =
    when {
        !ready -> PLACEHOLDER_METRIC
        snapshot.aliasCount > 0 -> stringResource(R.string.config_bot_overview_identity_name_alias_count, snapshot.aliasCount)
        snapshot.nickname.isNotBlank() -> stringResource(R.string.config_bot_overview_identity_name_ready)
        else -> stringResource(R.string.config_bot_overview_identity_prompt_unset)
    }

@Composable
private fun identityPromptShortValue(
    snapshot: OverviewSnapshot,
    ready: Boolean,
): String {
    if (!ready) {
        return PLACEHOLDER_METRIC
    }
    val base: String? =
        when {
            snapshot.groupPromptConfigured && snapshot.privatePromptConfigured -> {
                stringResource(R.string.config_bot_overview_identity_prompt_both)
            }

            snapshot.groupPromptConfigured -> {
                stringResource(R.string.config_bot_overview_identity_prompt_group)
            }

            snapshot.privatePromptConfigured -> {
                stringResource(R.string.config_bot_overview_identity_prompt_private)
            }

            else -> {
                null
            }
        }
    return when {
        base != null && snapshot.chatPromptsCount > 0 -> {
            base + SEPARATOR_DOT + stringResource(R.string.config_bot_overview_identity_prompt_extra, snapshot.chatPromptsCount)
        }

        base != null -> {
            base
        }

        snapshot.chatPromptsCount > 0 -> {
            stringResource(R.string.config_bot_overview_identity_prompt_extra, snapshot.chatPromptsCount)
        }

        else -> {
            stringResource(R.string.config_bot_overview_identity_prompt_unset)
        }
    }
}

private fun OverviewSnapshot.hasAnyPromptConfigured(): Boolean = groupPromptConfigured || privatePromptConfigured || chatPromptsCount > 0

@Composable
private fun memorySwitchCell(
    label: String,
    value: Boolean?,
    ready: Boolean,
): MaiStatusCellItem =
    MaiStatusCellItem(
        label = label,
        statusText = switchStateLabel(value = value, ready = ready),
        status = switchStatus(value = value, ready = ready),
    )

@Composable
private fun learningGlobalSubtitle(
    use: Boolean?,
    learn: Boolean?,
    ready: Boolean,
): String =
    if (ready && use != null && learn != null) {
        stringResource(
            R.string.config_bot_overview_learning_global_sub,
            shortFlagText(use, ready = true),
            shortFlagText(learn, ready = true),
        )
    } else {
        stringResource(R.string.config_bot_overview_state_unknown)
    }

@Composable
private fun learningRuleValueText(
    ready: Boolean,
    extraCount: Int,
): String =
    when {
        !ready -> PLACEHOLDER_METRIC
        extraCount > 0 -> stringResource(R.string.config_bot_overview_learning_extra_count, extraCount)
        else -> stringResource(R.string.config_bot_overview_learning_global_only)
    }

@Composable
private fun visualOversizeSummary(
    enabled: Boolean?,
    method: String,
    maxSizeMb: Double?,
    ready: Boolean,
): String {
    if (!ready || enabled == null) {
        return stringResource(R.string.config_bot_overview_state_unknown)
    }
    if (!enabled) {
        return stringResource(R.string.config_bot_overview_visual_oversize_off)
    }
    val methodLabel: String =
        when (method.lowercase(Locale.US)) {
            "discard" -> stringResource(R.string.config_bot_overview_visual_method_discard)
            else -> stringResource(R.string.config_bot_overview_visual_method_compress)
        }
    return if (maxSizeMb != null) {
        stringResource(R.string.config_bot_overview_visual_oversize_sized, methodLabel, formatSizeMb(maxSizeMb))
    } else {
        stringResource(R.string.config_bot_overview_visual_oversize_simple, methodLabel)
    }
}

private fun formatSizeMb(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }

@Composable
private fun switchStateLabel(
    value: Boolean?,
    ready: Boolean,
): String =
    when {
        !ready -> stringResource(R.string.config_bot_overview_state_unknown)
        value == true -> stringResource(R.string.config_bot_overview_state_on)
        value == false -> stringResource(R.string.config_bot_overview_state_off)
        else -> stringResource(R.string.config_bot_overview_state_unknown)
    }

@Composable
private fun shortFlagText(
    value: Boolean?,
    ready: Boolean,
): String =
    when {
        !ready -> PLACEHOLDER_METRIC
        value == true -> stringResource(R.string.config_bot_overview_short_on)
        value == false -> stringResource(R.string.config_bot_overview_short_off)
        else -> PLACEHOLDER_METRIC
    }

private fun switchStatus(
    value: Boolean?,
    ready: Boolean,
): MaiStatus =
    when {
        !ready -> MaiStatus.Neutral
        value == true -> MaiStatus.Success
        else -> MaiStatus.Neutral
    }

@Composable
private fun debounceModeLabel(raw: String): String =
    when (raw.lowercase(Locale.US)) {
        "off" -> stringResource(R.string.config_bot_overview_debounce_off)
        "fast" -> stringResource(R.string.config_bot_overview_debounce_fast)
        "natural" -> stringResource(R.string.config_bot_overview_debounce_natural)
        "steady" -> stringResource(R.string.config_bot_overview_debounce_steady)
        else -> raw.ifBlank { PLACEHOLDER_METRIC }
    }

@Composable
private fun quoteFrequencyLabel(raw: String): String =
    when (raw.lowercase(Locale.US)) {
        "never" -> stringResource(R.string.config_bot_overview_quote_never)
        "occasionally" -> stringResource(R.string.config_bot_overview_quote_occasionally)
        "often" -> stringResource(R.string.config_bot_overview_quote_often)
        else -> raw.ifBlank { PLACEHOLDER_METRIC }
    }

@Composable
private fun imageQualityLabel(raw: String): String =
    when (raw.lowercase(Locale.US)) {
        "high" -> stringResource(R.string.config_bot_overview_visual_quality_high)
        "normal" -> stringResource(R.string.config_bot_overview_visual_quality_normal)
        else -> raw.ifBlank { PLACEHOLDER_METRIC }
    }

@Composable
private fun splitterModeLabel(raw: String): String =
    when (raw.lowercase(Locale.US)) {
        "llm" -> stringResource(R.string.config_bot_overview_splitter_mode_llm)
        "rule" -> stringResource(R.string.config_bot_overview_splitter_mode_rule)
        else -> raw.ifBlank { PLACEHOLDER_METRIC }
    }

@MaiPreviews
@Composable
private fun OverviewPageCompactPreview() {
    MaiPreviewSurface {
        OverviewPageBody(
            overview = previewOverviewContent(),
            wide = false,
            onOpenDrawer = {},
            onSelectTarget = { _, _, _, _ -> },
        )
    }
}

@MaiPreviews
@Composable
private fun OverviewPageWidePreview() {
    MaiPreviewSurface {
        OverviewPageBody(
            overview = previewOverviewContent(),
            wide = true,
            onOpenDrawer = {},
            onSelectTarget = { _, _, _, _ -> },
        )
    }
}

private fun previewOverviewContent(): OverviewContent =
    OverviewContent(
        tabs = emptyList(),
        sections = emptyList(),
        snapshot =
            OverviewSnapshot(
                loadState = OverviewSnapshotState.Ready,
                nickname = "麦麦",
                aliasesPreview = listOf("小麦", "麦子"),
                aliasCount = 2,
                platformCount = 2,
                personaConfigured = true,
                behaviorStyleConfigured = true,
                replyStyleConfigured = false,
                groupPromptConfigured = true,
                privatePromptConfigured = true,
                chatPromptsCount = 1,
                replyAtEnabled = true,
                mentionedReplyEnabled = true,
                inevitableAtReplyEnabled = false,
                talkValue = 0.5,
                maxContextSize = 50,
                maxPrivateContextSize = 75,
                messageDebounceMode = "natural",
                privateMessageDebounceMode = "natural",
                groupQuoteFrequency = "occasionally",
                privateQuoteFrequency = "never",
                memoryEnabled = true,
                personProfileEnabled = false,
                heuristicRecallEnabled = true,
                imageMemoryEnabled = true,
                expressionGlobalUse = true,
                expressionGlobalLearn = true,
                expressionExtraRuleCount = 2,
                jargonGlobalUse = true,
                jargonGlobalLearn = false,
                jargonExtraRuleCount = 0,
                stealEmojiEnabled = true,
                emojiContentFiltrationEnabled = true,
                emojiNewSendLogicEnabled = true,
                emojiMaxRegNum = 200,
                emojiDoReplaceEnabled = true,
                emojiCleanupEnabled = true,
                voiceAsrEnabled = false,
                banWordsCount = 4,
                banRegexCount = 1,
                imageQuality = "normal",
                handleOversizedImagesEnabled = true,
                maxImageSizeMb = 10.0,
                oversizedImageHandleMethod = "compress",
                imageCleanupEnabled = true,
                postProcessEnabled = true,
                splitterEnabled = true,
                splitterMode = "rule",
                splitterMaxLength = 120,
                splitterMaxSplitNum = 3,
                typoEnabled = true,
                typoCorrectionQuoteEnabled = false,
                expressionGroupCount = 2,
                jargonGroupCount = 1,
                memoryGroupCount = 0,
            ),
        allSectionsTarget = OverviewShortcutTarget(tabId = ALL_SECTIONS_TAB_ID, pageId = "bot.root", sectionCount = 15),
        sourceTarget = OverviewShortcutTarget(tabId = SOURCE_TAB_ID, pageId = "source"),
    )
