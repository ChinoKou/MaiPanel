package io.github.chinokou.maipanel.core.ui.diagnostics

import androidx.compose.runtime.Composable

/** 固定输入由功能装配到同一生产 Screen；app 负责 Navigation 3 宿主。 */
public interface BenchmarkWorkload {
    public val id: String
    public val contentMetadata: Map<String, String>

    @Composable
    public fun Content(
        onBack: () -> Unit,
        onNavigate: (String) -> Unit,
    )
}
