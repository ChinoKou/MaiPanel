package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceStyled
import io.github.chinokou.maipanel.core.designsystem.material.resolveKeycapFaceTopInset
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/** 导航套件的布局形态，由调用方按窗口宽度给出。 */
public enum class MaiNavigationLayout {
    /** 底部导航栏：条目等分宽度。 */
    Bottom,

    /** 侧边导航栏：条目纵向排列。 */
    Rail,
}

/**
 * 导航条目：标识、文字与图标。
 *
 * @param id 条目标识，用于与选中项比较。
 * @param label 显示文字。
 * @param icon 图标。
 */
public data class MaiNavigationItem(
    public val id: String,
    public val label: String,
    public val icon: MaiIconRef,
)

/**
 * 导航套件：底栏与侧栏的键帽条目（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 组件不读窗口尺寸，布局形态由 [layout] 给出；不接收 NavKey，只接收条目与回调。条目是 58dp
 * 键帽，标签 11sp、单行省略；选中项顶面为强调色、底座加高 2dp，选中状态由可选择语义表达。
 *
 * @param items 条目列表。
 * @param selectedId 当前条目标识。
 * @param onSelect 选择回调。
 * @param modifier 修饰符。
 * @param layout 布局形态。
 * @param contentPadding 容器内边距；外壳把系统栏的安全区加在这里。
 */
@Composable
public fun MaiNavigationSuite(
    items: List<MaiNavigationItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    layout: MaiNavigationLayout = MaiNavigationLayout.Bottom,
    contentPadding: PaddingValues = PaddingValues(MaiComponentMetrics.navPadding),
) {
    when (layout) {
        MaiNavigationLayout.Bottom -> {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Bottom,
                modifier = modifier.fillMaxWidth().testTag(MaiTestTags.NAVIGATION_SUITE),
                contentPadding = contentPadding,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiComponentMetrics.navItemSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEach { item ->
                        NavigationKeycap(
                            item = item,
                            selected = item.id == selectedId,
                            onClick = { onSelect(item.id) },
                            labelStyle = navLabelStyle(),
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(MaiSize.navKeycap),
                        )
                    }
                }
            }
        }

        MaiNavigationLayout.Rail -> {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Start,
                modifier =
                    modifier
                        .width(MaiComponentMetrics.navRailWidth)
                        .fillMaxHeight()
                        .testTag(MaiTestTags.NAVIGATION_SUITE),
                contentPadding = contentPadding,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiComponentMetrics.navItemSpacing)) {
                    items.forEach { item ->
                        NavigationKeycap(
                            item = item,
                            selected = item.id == selectedId,
                            onClick = { onSelect(item.id) },
                            labelStyle = navLabelStyle(),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(MaiSize.navKeycap),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 单个键帽条目，供 expanded 抽屉复用同一套条目渲染（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * @param item 条目。
 * @param selected 是否选中。
 * @param onClick 选择回调。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiNavigationEntry(
    item: MaiNavigationItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalMaiThemeTokens.current
    NavigationKeycap(
        item = item,
        selected = selected,
        onClick = onClick,
        labelStyle = navEntryLabelStyle(),
        modifier =
            modifier
                .fillMaxWidth()
                .height(MaiSize.navKeycap),
        accent = tokens.color.accent,
    )
}

/** 导航选中态额外底座厚度：仅带物理键帽厚度的主题叠加，平面主题保持为零。 */
internal fun resolveNavigationExtraDepth(
    selected: Boolean,
    keycapDepth: Dp,
    selectedExtraDepth: Dp = MaiComponentMetrics.navSelectedExtraDepth,
): Dp = if (selected && keycapDepth > 0.dp) selectedExtraDepth else 0.dp

/** 导航条目的键帽：图标与单行标签在可见顶面内垂直居中，选中时顶面与底座换成强调色。 */
@Composable
private fun NavigationKeycap(
    item: MaiNavigationItem,
    selected: Boolean,
    onClick: () -> Unit,
    labelStyle: TextStyle,
    modifier: Modifier,
    accent: Color = MaiColor.accent,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tokens = LocalMaiThemeTokens.current
    val indicatorColor: Color = accent
    val onIndicatorColor: Color = tokens.color.onAccent
    val topInset: Dp = resolveKeycapFaceTopInset(hasTexture = tokens.texture != null, lineWidth = tokens.depth.lineWidth)
    val extraDepth: Dp =
        resolveNavigationExtraDepth(
            selected = selected,
            keycapDepth = tokens.depth.keycapDepth,
        )
    MaiSurfaceStyled(
        kind = MaiSurfaceKind.Keycap,
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .testTag(MaiTestTags.navigationEntry(item.id))
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Tab,
                    onClick = onClick,
                ),
        interactionSource = interactionSource,
        interactive = true,
        fillColor = if (selected) indicatorColor else null,
        sideColor = if (selected) tokens.color.accentSide else null,
        extraDepth = extraDepth,
        contentPadding =
            PaddingValues(
                start = MaiSpacing.inline / 2,
                top = topInset,
                end = MaiSpacing.inline / 2,
                bottom = 0.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MaiIcon(
                ref = item.icon,
                contentDescription = null,
                tint = if (selected) onIndicatorColor else MaiColor.content,
                modifier = Modifier.size(MaiComponentMetrics.navIconSize),
            )
            Spacer(modifier = Modifier.height(MaiComponentMetrics.navIconLabelSpacing))
            Text(
                text = item.label,
                style = labelStyle.copy(color = if (selected) onIndicatorColor else MaiColor.content),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 底栏与侧栏共用 11sp 标签样式；收敛行高并关闭额外字体留白，使图文在键帽顶面内光学居中。 */
@Composable
private fun navLabelStyle(): TextStyle =
    MaiTypography.label.copy(
        fontSize = MaiComponentMetrics.navLabelSize,
        lineHeight = MaiComponentMetrics.navLabelLineHeight,
        fontWeight = FontWeight.Bold,
        color = MaiColor.content,
        lineHeightStyle =
            LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None,
            ),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

/** 宽屏侧导航条目使用的标签样式，保持紧凑行高与对称垂直居中。 */
@Composable
private fun navEntryLabelStyle(): TextStyle =
    MaiTypography.label.copy(
        lineHeight = MaiComponentMetrics.navEntryLabelLineHeight,
        lineHeightStyle =
            LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None,
            ),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

private val previewItems: List<MaiNavigationItem> =
    listOf(
        MaiNavigationItem(id = "home", label = "首页", icon = MaiIcons.Navigation.home),
        MaiNavigationItem(id = "chat", label = "麦麦聊天", icon = MaiIcons.Domain.chat),
        MaiNavigationItem(id = "logs", label = "麦麦日志", icon = MaiIcons.Domain.logs),
    )

@MaiPreviews
@Composable
private fun MaiNavigationSuiteBottomPreview() {
    MaiPreviewSurface {
        MaiNavigationSuite(items = previewItems, selectedId = "home", onSelect = {})
    }
}

@MaiPreviews
@Composable
private fun MaiNavigationSuiteRailPreview() {
    MaiPreviewSurface {
        MaiNavigationSuite(
            items = previewItems,
            selectedId = "chat",
            onSelect = {},
            layout = MaiNavigationLayout.Rail,
        )
    }
}
