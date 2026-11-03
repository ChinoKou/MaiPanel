package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.scene.SceneStrategy

/**
 * 场景策略列表（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 依次为底部面板、对话框、列表-详情；浮层策略在前，否则浮层条目会被普通场景接管。
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
public fun rememberMaiSceneStrategies(): List<SceneStrategy<NavKey>> =
    listOf(
        remember { BottomSheetSceneStrategy() },
        remember { DialogSceneStrategy<NavKey>() },
        rememberListDetailSceneStrategy<NavKey>(),
    )
