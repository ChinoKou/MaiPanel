package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfig
import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfigStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 内存实现的 [AppReasoningConfigStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppReasoningConfigStore(
    initial: AppReasoningConfig = AppReasoningConfig(),
) : AppReasoningConfigStore {
    private val state: MutableStateFlow<AppReasoningConfig> = MutableStateFlow(initial)

    override val config: Flow<AppReasoningConfig> = state.asStateFlow()

    override suspend fun update(transform: (AppReasoningConfig) -> AppReasoningConfig) {
        state.update(transform)
    }
}
