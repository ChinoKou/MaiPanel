package io.github.chinokou.maipanel.core.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/** 页面内部的详情和选择界面按层级消费系统返回。 */
@Composable
public fun MaiBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
) {
    BackHandler(enabled = enabled, onBack = onBack)
}
