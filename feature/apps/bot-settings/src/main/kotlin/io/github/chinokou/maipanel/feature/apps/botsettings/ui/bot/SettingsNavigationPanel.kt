package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.drawer.MaiSideDrawer
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.ConfigTestTags
import io.github.chinokou.maipanel.feature.config.R
import kotlinx.coroutines.delay

/** 导航面板的回调；行种类决定调用哪个回调。 */
internal data class SettingsNavigationCallbacks(
    /** 概览一级行：进入概览。 */
    val onSelectOverview: () -> Unit,
    val onToggleGroup: (String) -> Unit,
    /** 多页页签：只展开或收起页面行。 */
    val onToggleTab: (String) -> Unit,
    /** 单页页签：直接进入编辑域。 */
    val onSelectTab: (String) -> Unit,
    /** 页面行：切换编辑域并选中页面；参数是页签标识与页面标识。 */
    val onSelectPage: (String, String) -> Unit,
    val onToggleExpanded: (String) -> Unit,
)

/** 紧凑宽度下的侧栏抽屉。 */
@Composable
internal fun SettingsNavigationDrawer(
    open: Boolean,
    overviewRow: NavRow?,
    groups: List<NavGroupBlock>,
    callbacks: SettingsNavigationCallbacks,
    onDismiss: () -> Unit,
    focusRowId: String? = null,
    focusToken: Long = 0L,
) {
    MaiSideDrawer(open = open, onDismiss = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
        ) {
            SettingsNavigationPanel(
                overviewRow = overviewRow,
                groups = groups,
                callbacks = callbacks,
                open = open,
                focusRowId = focusRowId,
                focusToken = focusToken,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 三级导航面板（docs/ARCHITECTURE.md §11.8）。
 *
 * 概览一级行排在最前，与组行同级；组行展开与收起时组内内容做高度展开+淡入、收起+淡出；多页
 * 页签展开与收起页面行时做同样动画；分支页面的子页同样处理。单页签组且页签有页面行时组行直接
 * 展开页面行，不显示中间的页签行。
 *
 * 缩进按层计算（概览行与组 0、页签 24dp、页面 48dp，分支子页继续加 24dp）；图标只显示在二级
 * 页签行，概览行、组行、页面行与分支行不显示图标；概览行与单页页签没有箭头，组行、多页页签与
 * 分支页面按是否有子项显示展开与收起图标；选中底色只给概览、当前页签与当前页面，对勾只出现在
 * 实际打开的概览、页面与没有页面行的页签上。
 */
@Composable
internal fun SettingsNavigationPanel(
    overviewRow: NavRow?,
    groups: List<NavGroupBlock>,
    callbacks: SettingsNavigationCallbacks,
    modifier: Modifier = Modifier,
    open: Boolean = true,
    focusRowId: String? = null,
    focusToken: Long = 0L,
) {
    val scrollState = rememberScrollState()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(open, focusToken, focusRowId) {
        if (open && focusRowId != null) {
            delay(260)
            bringIntoViewRequester.bringIntoView()
            delay(120)
            bringIntoViewRequester.bringIntoView()
        }
    }

    val focusModifier: (String) -> Modifier = { rowId ->
        if (rowId == focusRowId) {
            Modifier.bringIntoViewRequester(bringIntoViewRequester)
        } else {
            Modifier
        }
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .pointerInput(Unit) { detectTapGestures { } },
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        overviewRow?.let { row ->
            NavRowItem(
                row = row,
                onClick = callbacks.onSelectOverview,
                modifier = focusModifier(row.id),
            )
        }
        groups.forEach { group ->
            NavRowItem(
                row = group.row,
                onClick = { dispatch(row = group.row, callbacks = callbacks) },
                modifier = focusModifier(group.row.id),
            )
            AnimatedVisibility(
                visible = group.row.expanded,
                enter = navigationEnter(),
                exit = navigationExit(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                    if (group.hidesTabRow) {
                        group.tabs.forEach { tab ->
                            tab.pages.forEach { page ->
                                PageBlock(block = page, callbacks = callbacks, focusModifier = focusModifier)
                            }
                        }
                    } else {
                        group.tabs.forEach { tab ->
                            NavRowItem(
                                row = tab.row,
                                onClick = { dispatch(row = tab.row, callbacks = callbacks) },
                                modifier = focusModifier(tab.row.id),
                            )
                            AnimatedVisibility(
                                visible = tab.row.expanded,
                                enter = navigationEnter(),
                                exit = navigationExit(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                                    tab.pages.forEach { page ->
                                        PageBlock(block = page, callbacks = callbacks, focusModifier = focusModifier)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(MaiSpacing.inline / 2))
    }
}

/** 页面块：页面行加可展开的子页块；子页收起时保留内容参与退出动画。 */
@Composable
private fun PageBlock(
    block: NavPageBlock,
    callbacks: SettingsNavigationCallbacks,
    focusModifier: (String) -> Modifier,
) {
    NavRowItem(
        row = block.row,
        onClick = { dispatch(row = block.row, callbacks = callbacks) },
        modifier = focusModifier(block.row.id),
    )
    if (block.children.isNotEmpty()) {
        AnimatedVisibility(
            visible = block.row.expanded,
            enter = navigationEnter(),
            exit = navigationExit(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                block.children.forEach { child ->
                    PageBlock(block = child, callbacks = callbacks, focusModifier = focusModifier)
                }
            }
        }
    }
}

/** 与旧侧栏一致的展开动画：从顶部高度展开并淡入。 */
private fun navigationEnter(): EnterTransition = expandVertically(expandFrom = Alignment.Top) + fadeIn()

/** 与旧侧栏一致的收起动画：向顶部高度收起并淡出。 */
private fun navigationExit(): ExitTransition = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()

private fun dispatch(
    row: NavRow,
    callbacks: SettingsNavigationCallbacks,
) {
    when (row.kind) {
        NavRowKind.Overview -> {
            callbacks.onSelectOverview()
        }

        NavRowKind.Group -> {
            callbacks.onToggleGroup(row.groupId)
        }

        NavRowKind.Tab -> {
            val tabId: String = row.tabId ?: return
            if (row.hasChildren) {
                callbacks.onToggleTab(tabId)
            } else {
                callbacks.onSelectTab(tabId)
            }
        }

        NavRowKind.Branch -> {
            row.pageId?.let(callbacks.onToggleExpanded)
        }

        NavRowKind.Page -> {
            val tabId: String = row.tabId ?: return
            val pageId: String = row.pageId ?: return
            callbacks.onSelectPage(tabId, pageId)
        }
    }
}

@Composable
private fun NavRowItem(
    row: NavRow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseAlpha = rememberPulseAlpha(active = row.dirty && !row.failed)
    val borderColor: Color? =
        when {
            row.failed -> MaiColor.danger
            row.dirty -> MaiColor.warning.copy(alpha = pulseAlpha)
            else -> null
        }
    val containerColor: Color =
        when {
            navRowShowsSelection(row) -> MaiColor.accent.copy(alpha = 0.16f)
            row.failed -> MaiColor.danger.copy(alpha = 0.08f)
            row.dirty -> MaiColor.warning.copy(alpha = 0.08f * pulseAlpha)
            else -> Color.Transparent
        }
    val minHeight: Dp = if (row.depth == 0) MaiSize.touchTarget else 40.dp
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = INDENT * row.depth)
                .heightIn(min = minHeight)
                .clip(MaiShape.pill)
                .then(
                    if (borderColor != null) {
                        Modifier.border(width = 1.dp, color = borderColor, shape = MaiShape.pill)
                    } else {
                        Modifier
                    },
                ).background(containerColor)
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(ConfigTestTags.BOT_NAV_PREFIX + row.id)
                .padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        if (navRowShowsIcon(row)) {
            row.icon?.let { icon ->
                MaiIcon(
                    ref = icon,
                    contentDescription = null,
                    tint = MaiColor.primaryAction,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        MaiText(
            text = settingsLabelText(row.label),
            role = MaiTextRole.Body,
            tone = if (row.depth <= 1) MaiTextTone.Content else MaiTextTone.Secondary,
            modifier = Modifier.weight(1f),
        )
        if (row.failed || row.dirty) {
            Box(
                modifier =
                    Modifier
                        .size(7.dp)
                        .clip(MaiShape.pill)
                        .background(if (row.failed) MaiColor.danger else MaiColor.warning.copy(alpha = pulseAlpha)),
            )
        }
        if (navRowShowsExpandIcon(row)) {
            MaiIcon(
                ref = if (row.expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                contentDescription = stringResource(if (row.expanded) R.string.config_bot_collapse else R.string.config_bot_expand),
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        if (navRowShowsCheck(row)) {
            MaiIcon(
                ref = MaiIcons.Status.success,
                contentDescription = stringResource(R.string.config_bot_section_selected),
                tint = MaiColor.primaryAction,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun rememberPulseAlpha(active: Boolean): Float {
    if (!active) {
        return 0f
    }
    val infiniteTransition = rememberInfiniteTransition(label = "navDirtyPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "navDirtyPulseAlpha",
    )
    return pulseAlpha
}

private val INDENT: Dp = 24.dp
