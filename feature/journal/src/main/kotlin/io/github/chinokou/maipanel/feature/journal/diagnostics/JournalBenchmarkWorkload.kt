package io.github.chinokou.maipanel.feature.journal.diagnostics

import androidx.compose.runtime.Composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.feature.journal.ui.journal.JournalScreen
import io.github.chinokou.maipanel.feature.journal.ui.journal.JournalUiState

/** 与当前生产日志页面相同的空状态和 Monitor 模板。 */
internal class JournalBenchmarkWorkload : BenchmarkWorkload {
    override val id: String = "journal"
    override val contentMetadata: Map<String, String> = mapOf("entryCount" to "0", "content" to "production-empty-v1")

    @Composable
    override fun Content(
        onBack: () -> Unit,
        onNavigate: (String) -> Unit,
    ) {
        JournalScreen(state = JournalUiState(), onBack = null)
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object JournalBenchmarkModule {
    @Provides
    @IntoSet
    fun workload(): BenchmarkWorkload = JournalBenchmarkWorkload()
}
