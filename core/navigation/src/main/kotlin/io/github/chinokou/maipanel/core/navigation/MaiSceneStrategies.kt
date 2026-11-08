package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.scene.SceneStrategy

/**
 * 场景策略列表（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 依次为底部面板、对话框、列表-详情；浮层策略在前，否则浮层条目会被普通场景接管。
 * [onOverlayRemoved] 在底部面板离开组合时收到面板的目的地；回调经 [rememberUpdatedState] 取最新值，
 * 策略实例不随组合重建，已显示的面板不会因为重新组合而重新创建场景。
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
public fun rememberMaiSceneStrategies(onOverlayRemoved: (Destination) -> Unit = {}): List<SceneStrategy<NavKey>> {
    val latestRemoved: State<(Destination) -> Unit> = rememberUpdatedState(onOverlayRemoved)
    val bottomSheet: SceneStrategy<NavKey> =
        remember {
            BottomSheetSceneStrategy(onOverlayRemoved = { destination -> latestRemoved.value(destination) })
        }
    return listOf(
        bottomSheet,
        remember { DialogSceneStrategy<NavKey>() },
        rememberListDetailSceneStrategy<NavKey>(),
    )
}
