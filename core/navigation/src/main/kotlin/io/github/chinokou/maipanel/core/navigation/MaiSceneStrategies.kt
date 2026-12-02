package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.SceneStrategy

/**
 * 场景策略列表（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 包含底部面板浮层场景策略；普通页面沿用默认单窗格场景。
 * [onOverlayRemoved] 在底部面板离开组合时收到面板的目的地；回调经 [rememberUpdatedState] 取最新值，
 * 策略实例不随组合重建，已显示的面板不会因为重新组合而重新创建场景。
 */
@Composable
public fun rememberMaiSceneStrategies(onOverlayRemoved: (Destination) -> Unit = {}): List<SceneStrategy<NavKey>> {
    val latestRemoved: State<(Destination) -> Unit> = rememberUpdatedState(onOverlayRemoved)
    val bottomSheet: SceneStrategy<NavKey> =
        remember {
            BottomSheetSceneStrategy(onOverlayRemoved = { destination -> latestRemoved.value(destination) })
        }
    return listOf(bottomSheet)
}
