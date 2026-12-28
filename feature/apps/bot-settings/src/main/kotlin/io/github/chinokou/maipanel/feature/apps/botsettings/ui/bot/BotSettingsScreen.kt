package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiRefreshIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.navigation.AppBackgroundEffect
import io.github.chinokou.maipanel.core.navigation.LocalNavigationLeaveHost
import io.github.chinokou.maipanel.core.ui.editor.ConfigCapsuleStatus
import io.github.chinokou.maipanel.core.ui.editor.ConfigSaveCapsule
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.summaryTitle
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ChatTargetOption
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed.ComposedPageCallbacks
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed.ComposedPageHost
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.DisplayPage
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.CapsuleState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind
import io.github.chinokou.maipanel.feature.config.R
import kotlinx.serialization.json.JsonElement
import io.github.chinokou.maipanel.core.ui.R as EditorR

/** 麦麦设置页面的回调。 */
internal data class BotSettingsCallbacks(
    val onBack: (() -> Unit)?,
    val onOpenDrawer: () -> Unit,
    val onCloseDrawer: () -> Unit,
    val onToggleGroup: (String) -> Unit,
    val onToggleTab: (String) -> Unit,
    val onSelectTab: (String) -> Unit,
    val onSelectOverview: () -> Unit,
    val onSelectOverviewTab: (String) -> Unit,
    val onSelectOverviewTarget: (String, String?, SharedGroupKind?, String?) -> Unit,
    val onSelectPage: (String, String) -> Unit,
    val onToggleExpanded: (String) -> Unit,
    val onToggleAdvanced: () -> Unit,
    val onConfirmLoss: () -> Unit,
    val onCancelLoss: () -> Unit,
    val onBackground: () -> Unit,
    val onRetryLoad: () -> Unit,
    val onSave: () -> Unit,
    val onStatusClick: () -> Unit,
    val onRefresh: () -> Unit,
    val onChange: (FieldPath, JsonElement) -> Unit,
    val onConfirmDiff: () -> Unit,
    val onDismissDiff: () -> Unit,
    val onDismissFeedback: () -> Unit,
    val onSourceTextChange: (String) -> Unit,
    val onSelectSharedKind: (SharedGroupKind) -> Unit,
    val onSharedSearch: (String) -> Unit,
    val onOpenAddTarget: (Int) -> Unit,
    val onCloseAddTarget: () -> Unit,
    val onAddTarget: (ChatTargetOption) -> Unit,
    val onRemoveTarget: (Int, String) -> Unit,
    val onAddGroup: () -> Unit,
    val onRemoveGroup: (Int) -> Unit,
)

/** 麦麦设置页（docs/ARCHITECTURE.md §11.2）。 */
@Composable
internal fun BotSettingsScreen(
    state: BotSettingsUiState,
    callbacks: BotSettingsCallbacks,
) {
    val windowClass = currentMaiWindowClass()
    val wide: Boolean = windowClass.width == MaiWidthClass.Expanded
    val hasLeaveHost: Boolean = LocalNavigationLeaveHost.current != null

    BackHandler(enabled = !hasLeaveHost && callbacks.onBack != null && !state.confirmLoss) {
        callbacks.onBack?.invoke()
    }
    BackHandler(enabled = state.confirmLoss) {
        callbacks.onCancelLoss()
    }

    // 宿主应用进入后台时确认未保存修改，与页内导航切换区分（docs/ARCHITECTURE.md §11.6 第 7 条）。
    AppBackgroundEffect(enabled = state.scope != null || state.overview != null) {
        callbacks.onBackground()
    }

    if (state.confirmLoss) {
        val target: String = state.confirmLossTarget?.let { label -> fixedLabelText(label) }.orEmpty()
        MaiDialog(
            title = stringResource(EditorR.string.mai_editor_discard_confirm_title),
            text =
                if (target.isBlank()) {
                    stringResource(EditorR.string.mai_editor_discard_confirm_message)
                } else {
                    stringResource(R.string.config_bot_discard_confirm_message_target, target)
                },
            confirmLabel = stringResource(EditorR.string.mai_editor_discard_confirm_button),
            dismissLabel = stringResource(EditorR.string.mai_editor_continue_editing),
            onConfirm = callbacks.onConfirmLoss,
            onDismiss = callbacks.onCancelLoss,
        )
    }

    LaunchedEffect(wide) {
        if (wide) {
            callbacks.onOpenDrawer()
        }
    }
    val isOverview: Boolean = state.content is ContentState.Content && state.overview != null && state.scope == null
    var overviewModulesSticky: Boolean by remember { mutableStateOf(false) }
    LaunchedEffect(isOverview) {
        if (!isOverview) {
            overviewModulesSticky = false
        }
    }
    var sourceSearchOpen: Boolean by rememberSaveable { mutableStateOf(false) }
    val isSourceScope: Boolean = state.scope?.kind == EditScopeKind.Source
    LaunchedEffect(isSourceScope) {
        if (!isSourceScope) {
            sourceSearchOpen = false
        }
    }

    MaiScaffold(
        topBar = {
            MaiTopBar(
                title =
                    stringResource(
                        if (isOverview && overviewModulesSticky) {
                            R.string.config_bot_overview_modules_title
                        } else {
                            R.string.config_bot_title
                        },
                    ),
                animateTitle = isOverview,
                onBack = callbacks.onBack,
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        state.scope?.let { scope ->
                            BotSaveCapsule(
                                capsule = scope.capsule,
                                onStatusClick = callbacks.onStatusClick,
                                onSaveClick = callbacks.onSave,
                                modifier = Modifier.testTag(ConfigTestTags.BOT_SAVE),
                            )
                        }
                        MaiRefreshIconButton(
                            refreshing = state.refreshing,
                            onClick = callbacks.onRefresh,
                            contentDescription = stringResource(R.string.config_bot_refresh),
                            enabled = (state.scope != null || state.overview != null) && !state.refreshing,
                            modifier = Modifier.testTag(ConfigTestTags.BOT_REFRESH),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!wide && !isOverview) {
                PageTopRow(
                    state = state,
                    callbacks = callbacks,
                    sourceSearchOpen = sourceSearchOpen,
                    onToggleSourceSearch = { sourceSearchOpen = !sourceSearchOpen },
                )
            }
            if (wide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (state.drawerOpen) {
                        MaiSurface(
                            kind = MaiSurfaceKind.Panel,
                            modifier = Modifier.width(280.dp).fillMaxHeight(),
                        ) {
                            Column(modifier = Modifier.fillMaxSize().padding(MaiSpacing.page)) {
                                SettingsNavigationPanel(
                                    overviewRow = state.overviewRow,
                                    groups = state.navGroups,
                                    callbacks = navigationCallbacks(callbacks),
                                    focusRowId = state.drawerFocusRowId,
                                    focusToken = state.drawerFocusToken,
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        PageBody(
                            state = state,
                            callbacks = callbacks,
                            wide = true,
                            sourceSearchOpen = sourceSearchOpen,
                            onSourceSearchOpenChange = { sourceSearchOpen = it },
                            onOverviewModulesStickyChanged = { sticky -> overviewModulesSticky = sticky },
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    PageBody(
                        state = state,
                        callbacks = callbacks,
                        wide = false,
                        sourceSearchOpen = sourceSearchOpen,
                        onSourceSearchOpenChange = { sourceSearchOpen = it },
                        onOverviewModulesStickyChanged = { sticky -> overviewModulesSticky = sticky },
                    )
                }
            }
        }
    }
    if (!wide) {
        SettingsNavigationDrawer(
            open = state.drawerOpen,
            overviewRow = state.overviewRow,
            groups = state.navGroups,
            callbacks = navigationCallbacks(callbacks),
            onDismiss = callbacks.onCloseDrawer,
            focusRowId = state.drawerFocusRowId,
            focusToken = state.drawerFocusToken,
        )
    }
}

private fun navigationCallbacks(callbacks: BotSettingsCallbacks): SettingsNavigationCallbacks =
    SettingsNavigationCallbacks(
        onSelectOverview = callbacks.onSelectOverview,
        onToggleGroup = callbacks.onToggleGroup,
        onToggleTab = callbacks.onToggleTab,
        onSelectTab = callbacks.onSelectTab,
        onSelectPage = callbacks.onSelectPage,
        onToggleExpanded = callbacks.onToggleExpanded,
    )

@Composable
private fun PageTopRow(
    state: BotSettingsUiState,
    callbacks: BotSettingsCallbacks,
    sourceSearchOpen: Boolean,
    onToggleSourceSearch: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    start = MaiSpacing.page,
                    end = MaiSpacing.page,
                    top = MaiSpacing.inline / 2,
                    bottom = 0.dp,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionPickerButton(
            label = breadcrumbText(state = state),
            onClick = callbacks.onOpenDrawer,
        )
        Spacer(modifier = Modifier.weight(1f))
        AdvancedSwitch(state = state, callbacks = callbacks)
        if (state.scope?.kind == EditScopeKind.Source) {
            SourceSearchToggleButton(
                active = sourceSearchOpen,
                onClick = onToggleSourceSearch,
            )
        }
    }
}

@Composable
private fun SourceSearchToggleButton(
    active: Boolean,
    onClick: () -> Unit,
) {
    MaiIconButton(
        icon = MaiIcons.Action.search,
        contentDescription = stringResource(EditorR.string.mai_code_search_find),
        onClick = onClick,
        size = MaiButtonSize.Small,
        style = MaiButtonStyle.Text,
        tint = if (active) MaiColor.accent else MaiColor.content,
    )
}

@Composable
private fun AdvancedSwitch(
    state: BotSettingsUiState,
    callbacks: BotSettingsCallbacks,
) {
    if (state.scope?.kind == EditScopeKind.Graphical) {
        MaiInlineSwitch(
            checked = state.advanced,
            onCheckedChange = { callbacks.onToggleAdvanced() },
            label = stringResource(EditorR.string.mai_editor_advanced),
            modifier = Modifier.testTag(ConfigTestTags.BOT_ADVANCED),
        )
    }
}

@Composable
private fun breadcrumbText(state: BotSettingsUiState): String {
    val parts: MutableList<String> = mutableListOf()
    state.breadcrumb.forEach { label -> parts += settingsLabelText(label) }
    return parts.joinToString(separator = " · ")
}

/** 移动端侧栏入口胶囊按钮。 */
@Composable
private fun SectionPickerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .clip(MaiShape.pill)
                .background(MaiColor.surfaceSunken.copy(alpha = 0.65f))
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(ConfigTestTags.BOT_MENU)
                .padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiIcon(
            ref = MaiIcons.Navigation.menu,
            contentDescription = null,
            tint = MaiColor.primaryAction,
            modifier = Modifier.size(16.dp),
        )
        MaiText(
            text = label.ifBlank { stringResource(R.string.config_bot_sections_title) },
            role = MaiTextRole.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PageBody(
    state: BotSettingsUiState,
    callbacks: BotSettingsCallbacks,
    wide: Boolean,
    sourceSearchOpen: Boolean,
    onSourceSearchOpenChange: (Boolean) -> Unit,
    onOverviewModulesStickyChanged: (Boolean) -> Unit,
) {
    io.github.chinokou.maipanel.core.navigation.MaiPageHost(
        targetState = state,
        label = "botSettings",
        keyOf = { page -> Triple(page.currentGroupId, page.currentTabId, page.selectedPageId) },
    ) { page ->
        BotPageContent(
            state = page,
            callbacks = callbacks,
            wide = wide,
            sourceSearchOpen = sourceSearchOpen,
            onSourceSearchOpenChange = onSourceSearchOpenChange,
            onOverviewModulesStickyChanged = onOverviewModulesStickyChanged,
        )
    }
}

@Composable
private fun BotPageContent(
    state: BotSettingsUiState,
    callbacks: BotSettingsCallbacks,
    wide: Boolean,
    sourceSearchOpen: Boolean,
    onSourceSearchOpenChange: (Boolean) -> Unit,
    onOverviewModulesStickyChanged: (Boolean) -> Unit,
) {
    if (state.content !is ContentState.Content) {
        MaiStateContainer(
            state = state.content,
            onRetry = callbacks.onRetryLoad,
            modifier = Modifier.fillMaxSize(),
            empty = { MaiText(text = stringResource(R.string.config_bot_section_empty)) },
            content = {},
        )
        return
    }
    val overview: OverviewContent? = state.overview
    if (overview != null && state.scope == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = breadcrumbText(state = state),
                        role = MaiTextRole.Subtitle,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            OverviewPage(
                overview = overview,
                callbacks = callbacks,
                wide = wide,
                onModulesStickyChanged = onOverviewModulesStickyChanged,
            )
        }
        return
    }
    val scope: ScopeView = state.scope ?: return
    when (scope.kind) {
        EditScopeKind.Graphical -> {
            Column(modifier = Modifier.fillMaxSize()) {
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(
                            text = breadcrumbText(state = state),
                            role = MaiTextRole.Subtitle,
                            modifier = Modifier.weight(1f),
                        )
                        AdvancedSwitch(state = state, callbacks = callbacks)
                    }
                }
                BotSectionContent(
                    load = scope.load,
                    content = scope.content as? EditScopeContent.Graphical,
                    failure = scope.failures.firstOrNull()?.error,
                    validationFailed = scope.validationFailed,
                    savedRecently = scope.capsule is CapsuleState.Saved,
                    showAdvanced = state.advanced,
                    fieldEditors = configFieldEditors(),
                    editorContext = state.editorContext,
                    callbacks =
                        BotSectionCallbacks(
                            onChange = callbacks.onChange,
                            onRetry = callbacks.onRefresh,
                            onConfirmDiff = callbacks.onConfirmDiff,
                            onDismissDiff = callbacks.onDismissDiff,
                            onDismissFeedback = callbacks.onDismissFeedback,
                        ),
                    fieldFilter = pageFieldFilter(page = state.selectedPage),
                    focusFieldToken = state.focusFieldToken,
                )
            }
        }

        EditScopeKind.Composed -> {
            Column(modifier = Modifier.fillMaxSize()) {
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(
                            text = breadcrumbText(state = state),
                            role = MaiTextRole.Subtitle,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                ComposedPageHost(
                    load = scope.load,
                    content = scope.content as? EditScopeContent.Composed,
                    failure = scope.failures.firstOrNull()?.error,
                    failures = scope.failures,
                    validationFailed = scope.validationFailed,
                    savedRecently = scope.capsule is CapsuleState.Saved,
                    focusFieldToken = state.focusFieldToken,
                    focusBlockId = state.focusBlockId,
                    wide = wide,
                    editorContext = state.editorContext,
                    callbacks =
                        ComposedPageCallbacks(
                            onChange = callbacks.onChange,
                            onRetry = callbacks.onRefresh,
                            onConfirmDiff = callbacks.onConfirmDiff,
                            onDismissDiff = callbacks.onDismissDiff,
                            onDismissFeedback = callbacks.onDismissFeedback,
                        ),
                )
            }
        }

        EditScopeKind.Source -> {
            Column(modifier = Modifier.fillMaxSize()) {
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(
                            text = breadcrumbText(state = state),
                            role = MaiTextRole.Subtitle,
                            modifier = Modifier.weight(1f),
                        )
                        SourceSearchToggleButton(
                            active = sourceSearchOpen,
                            onClick = { onSourceSearchOpenChange(!sourceSearchOpen) },
                        )
                    }
                }
                BotSourceView(
                    load = scope.load,
                    content = scope.content as? EditScopeContent.Source,
                    failure = scope.failures.firstOrNull()?.error,
                    searchOpen = sourceSearchOpen,
                    onSearchOpenChange = onSourceSearchOpenChange,
                    onTextChange = callbacks.onSourceTextChange,
                    onRetry = callbacks.onRefresh,
                    onDismissDiff = callbacks.onDismissDiff,
                    onConfirmSave = callbacks.onConfirmDiff,
                    onDismissFeedback = callbacks.onDismissFeedback,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }

        EditScopeKind.SharedGroups -> {
            SharedGroupsView(
                load = scope.load,
                content = scope.content as? EditScopeContent.SharedGroups,
                failure = scope.failures.firstOrNull()?.error,
                onDismissFeedback = callbacks.onDismissFeedback,
                callbacks =
                    SharedGroupsCallbacks(
                        onSelectKind = callbacks.onSelectSharedKind,
                        onSearchChange = callbacks.onSharedSearch,
                        onOpenAddTarget = callbacks.onOpenAddTarget,
                        onCloseAddTarget = callbacks.onCloseAddTarget,
                        onAddTarget = callbacks.onAddTarget,
                        onRemoveTarget = callbacks.onRemoveTarget,
                        onAddGroup = callbacks.onAddGroup,
                        onRemoveGroup = callbacks.onRemoveGroup,
                        onRetry = callbacks.onRefresh,
                    ),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** 页面写出范围决定渲染哪些字段：隐藏字段与其它页面的字段都不显示。 */
private fun pageFieldFilter(page: DisplayPage?): ((FormFieldView) -> Boolean)? {
    val allowed: Set<FieldPath>? = page?.fields?.mapTo(mutableSetOf()) { field -> field.path }
    return allowed?.let { paths -> { view: FormFieldView -> view.field.path in paths } }
}

/**
 * 麦麦设置页常驻保存胶囊：读取当前编辑域的状态。
 *
 * 状态优先级：失败 > 提交中 > 未保存 > 保存成功 > 已同步。失败时显示红色与失败原因短标题，
 * 保存按钮变成重试；成功后清除失败状态。
 */
@Composable
private fun BotSaveCapsule(
    capsule: CapsuleState,
    onStatusClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val mappedStatus: ConfigCapsuleStatus =
        when (capsule) {
            is CapsuleState.Failed -> {
                ConfigCapsuleStatus.Failed(
                    errorTitle = capsule.error.summaryTitle(resources).ifBlank { stringResource(EditorR.string.mai_editor_save_failed) },
                )
            }

            CapsuleState.Submitting -> {
                ConfigCapsuleStatus.Submitting
            }

            CapsuleState.Unsaved -> {
                ConfigCapsuleStatus.Unsaved
            }

            CapsuleState.Saved -> {
                ConfigCapsuleStatus.Saved
            }

            CapsuleState.Synced -> {
                ConfigCapsuleStatus.Synced
            }
        }
    ConfigSaveCapsule(
        status = mappedStatus,
        onStatusClick = onStatusClick,
        onSaveClick = onSaveClick,
        modifier = modifier,
    )
}
