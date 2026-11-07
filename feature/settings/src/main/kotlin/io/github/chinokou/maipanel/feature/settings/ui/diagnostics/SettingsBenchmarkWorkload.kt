package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.feature.settings.ui.settings.SettingsBenchmarkContent
import javax.inject.Inject

/** 固定设置输入沿用生产页面与真实滚动容器。 */
internal class SettingsBenchmarkWorkload
    @Inject
    constructor() : BenchmarkWorkload {
        override val id: String = "settings"
        override val contentMetadata: Map<String, String> = mapOf("settingsGroups" to "6", "input" to "settings-fixed-v1")

        @Composable
        override fun Content(
            onBack: () -> Unit,
            onNavigate: (String) -> Unit,
        ) {
            SettingsBenchmarkContent(onBack = onBack)
        }
    }
