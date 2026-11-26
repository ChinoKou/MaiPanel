package io.github.chinokou.maipanel.feature.panel.connection.ui.setup

import androidx.compose.runtime.Composable

/**
 * 首次配置向导的 Route（docs/ARCHITECTURE.md §10.1）。
 *
 * 由 `ConnectionGate` 在会话处于 `SetupRequired` 时展示。
 */
@Composable
internal fun SetupWizardRoute() {
    SetupWizardScreen()
}
