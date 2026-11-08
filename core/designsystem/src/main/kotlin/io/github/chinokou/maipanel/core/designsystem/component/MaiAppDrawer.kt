package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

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
 * 使用 Material 3 的 [DrawerState] 与 [ModalNavigationDrawer]：遮罩点击、返回与水平拖动都经同一套
 * 开合语义，收起状态由调用方核对。宽度取 `min(320dp, 可用宽度 - 56dp)`，右侧留出可点击的遮罩区域；
 * 内容按 [WindowInsets.safeDrawing] 留出系统栏与显示缺口的空间，字号放大时可以滚动。
 *
 * 载体是面板材质，形状取靠窗口边缘一侧的圆角令牌：原版按令牌收圆两个外侧角，千禧的角值为零，因此保持
 * 方角。设计系统只接收条目、选中状态与回调，菜单状态与导航分派由应用外壳持有。
 *
 * @param drawerState 抽屉状态，由调用方持有并在选择条目后关闭。
 * @param entries 菜单条目。
 * @param modifier 修饰符，应用在整个抽屉与背景内容上。
 * @param content 背景内容。
 */
@Composable
public fun MaiAppDrawer(
    drawerState: DrawerState,
    entries: List<MaiAppMenuEntry>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        scrimColor = MaiColor.floatShadow,
        modifier = modifier,
        drawerContent = {
            BoxWithConstraints {
                val drawerWidth: Dp = min(MaxDrawerWidth, maxWidth - DrawerEdgeMargin)
                MaiSurface(
                    kind = MaiSurfaceKind.Panel,
                    shape = drawerShape(),
                    modifier =
                        Modifier
                            .width(drawerWidth)
                            .fillMaxHeight()
                            .testTag(MaiTestTags.APP_DRAWER),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(MaiSpacing.page))
                        entries.forEach { entry: MaiAppMenuEntry ->
                            MaiListRow(
                                title = entry.label,
                                leading = { MaiIcon(ref = entry.icon, contentDescription = null) },
                                trailing =
                                    if (entry.selected) {
                                        {
                                            MaiIcon(ref = MaiIcons.Status.success, contentDescription = null)
                                        }
                                    } else {
                                        null
                                    },
                                onClick = entry.onClick,
                                modifier = Modifier.testTag(MaiTestTags.appDrawerItem(entry.id)),
                            )
                        }
                        Spacer(modifier = Modifier.height(MaiSpacing.page))
                    }
                }
            }
        },
        content = content,
    )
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
private val MaxDrawerWidth: Dp = 320.dp

/** 抽屉外侧保留的可点击遮罩宽度。 */
private val DrawerEdgeMargin: Dp = 56.dp
