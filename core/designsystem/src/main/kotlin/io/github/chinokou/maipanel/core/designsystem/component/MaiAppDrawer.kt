package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import kotlinx.coroutines.launch

/** 应用菜单的一个条目（docs/ARCHITECTURE.md §10.2）。 */
public data class MaiAppMenuEntry(
    /** 稳定标识，测试与选中状态使用。 */
    public val id: String,
    /** 显示文字。 */
    public val label: String,
    /** 条目图标。 */
    public val icon: MaiIconRef,
    /** 是否为当前页面对应的条目。 */
    public val selected: Boolean = false,
    /** 点击回调；关闭菜单由调用方负责。 */
    public val onClick: () -> Unit,
)

/**
 * 应用菜单抽屉（docs/ARCHITECTURE.md §10.2）。
 *
 * 使用 Material 3 的 [DrawerState] 与 [ModalNavigationDrawer]：系统返回与抽屉外的遮罩区域关闭菜单，
 * 抽屉不响应滑动手势，只能经根页面顶部行的菜单按钮打开。宽度取 `min(280dp, 可用宽度 3/4)`，抽屉外的
 * 遮罩区域始终保留；内容按 [WindowInsets.safeDrawing] 留出系统栏与显示缺口的空间，字号放大时可以滚动。
 *
 * 载体是面板材质，形状取靠窗口边缘一侧的圆角令牌：原版按令牌收圆两个外侧角，千禧的角值为零，因此保持
 * 方角。设计系统只接收条目、选中状态与回调，菜单状态与导航分派由应用外壳持有。
 *
 * @param drawerState 抽屉状态，由调用方持有并在选择条目后关闭。
 * @param entries 菜单条目。
 * @param modifier 修饰符，应用在整个抽屉与背景内容上。
 * @param footer 固定在抽屉底部的操作槽；为空时只显示条目。
 * @param content 背景内容。
 */
@Composable
public fun MaiAppDrawer(
    drawerState: DrawerState,
    entries: List<MaiAppMenuEntry>,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        scrimColor = MaiColor.floatShadow,
        modifier = modifier,
        drawerContent = {
            DrawerContent(drawerState = drawerState, entries = entries, footer = footer)
        },
        content = content,
    )
}

/**
 * 抽屉的内容：铺满窗口的遮罩层与靠窗口边缘的面板。
 *
 * 遮罩层承接点击关闭菜单；Material 的遮罩在关闭手势时不处理点击，因此由这一层提供关闭操作，同时铺满
 * 窗口让抽屉的收起位置在窗口之外。面板在遮罩之上，点击条目不会落到遮罩层。
 *
 * @param drawerState 抽屉状态。
 * @param entries 菜单条目。
 * @param footer 固定在底部的操作槽。
 */
@Composable
private fun DrawerContent(
    drawerState: DrawerState,
    entries: List<MaiAppMenuEntry>,
    footer: (@Composable () -> Unit)?,
) {
    val scope = rememberCoroutineScope()
    val closeLabel: String = stringResource(R.string.mai_app_drawer_close)
    Box(modifier = Modifier.fillMaxSize()) {
        if (drawerState.isOpen) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .testTag(MaiTestTags.APP_DRAWER_SCRIM)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            scope.launch { drawerState.close() }
                        }.semantics { contentDescription = closeLabel },
            )
        }
        BoxWithConstraints(modifier = Modifier.align(Alignment.CenterStart)) {
            val drawerWidth: Dp = min(MaxDrawerWidth, maxWidth * DRAWER_WIDTH_FRACTION)
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Start,
                shape = drawerShape(),
                modifier =
                    Modifier
                        .width(drawerWidth)
                        .fillMaxHeight()
                        .testTag(MaiTestTags.APP_DRAWER),
            ) {
                val selectionFill = MaiColor.accent.copy(alpha = DRAWER_SELECTED_ALPHA)
                val selectionBarColor = MaiColor.selectionIndicator
                val selectionBarWidth = MaiComponentMetrics.drawerSelectionBarWidth
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(MaiSpacing.page))
                        entries.forEachIndexed { index: Int, entry: MaiAppMenuEntry ->
                            val itemModifier: Modifier =
                                if (entry.selected) {
                                    Modifier
                                        .fillMaxWidth()
                                        .background(selectionFill)
                                        .drawBehind {
                                            drawRect(
                                                color = selectionBarColor,
                                                size = Size(width = selectionBarWidth.toPx(), height = size.height),
                                            )
                                        }.testTag(MaiTestTags.appDrawerItem(entry.id))
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .testTag(MaiTestTags.appDrawerItem(entry.id))
                                }
                            MaiListRow(
                                title = entry.label,
                                leading = {
                                    MaiIcon(
                                        ref = entry.icon,
                                        contentDescription = null,
                                        tint = if (entry.selected) MaiColor.accentText else MaiColor.content,
                                    )
                                },
                                trailing =
                                    if (entry.selected) {
                                        {
                                            MaiIcon(
                                                ref = MaiIcons.Status.success,
                                                contentDescription = null,
                                                tint = MaiColor.accentText,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                onClick = entry.onClick,
                                modifier = itemModifier,
                            )
                            if (index < entries.lastIndex) {
                                MaiDivider(horizontalInset = MaiSpacing.page)
                            }
                        }
                        Spacer(modifier = Modifier.height(MaiSpacing.page))
                    }
                    if (footer != null) {
                        MaiDivider(engraved = true, horizontalInset = MaiSpacing.page)
                        Spacer(modifier = Modifier.height(MaiSpacing.field))
                        footer()
                        Spacer(modifier = Modifier.height(MaiSpacing.field))
                    }
                }
            }
        }
    }
}

/** 抽屉靠窗口边缘一侧的圆角；令牌的角值为零时是方角。 */
@Composable
private fun drawerShape(): Shape {
    val corner: Dp = LocalMaiThemeTokens.current.depth.cornerExtraLarge
    return if (corner == 0.dp) {
        RectangleShape
    } else {
        RoundedCornerShape(topStart = 0.dp, topEnd = corner, bottomEnd = corner, bottomStart = 0.dp)
    }
}

/** 抽屉的最大宽度。 */
private val MaxDrawerWidth: Dp = 280.dp

/** 抽屉占可用宽度的比例；窄窗口下同时受最大宽度约束。 */
private const val DRAWER_WIDTH_FRACTION: Float = 0.75f

/** 抽屉选中条目的底色不透明度。 */
private const val DRAWER_SELECTED_ALPHA: Float = 0.16f
