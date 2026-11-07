package io.github.chinokou.maipanel.feature.chat.diagnostics

import androidx.compose.runtime.Composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.feature.chat.ui.chat.ChatScreen
import io.github.chinokou.maipanel.feature.chat.ui.chat.ChatUiState

/** 与当前生产聊天页面相同的空状态和 Workspace 模板。 */
internal class ChatBenchmarkWorkload : BenchmarkWorkload {
    override val id: String = "chat"
    override val contentMetadata: Map<String, String> = mapOf("messageCount" to "0", "content" to "production-empty-v1")

    @Composable
    override fun Content(
        onBack: () -> Unit,
        onNavigate: (String) -> Unit,
    ) {
        ChatScreen(state = ChatUiState(), onBack = null)
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object ChatBenchmarkModule {
    @Provides
    @IntoSet
    fun workload(): BenchmarkWorkload = ChatBenchmarkWorkload()
}
