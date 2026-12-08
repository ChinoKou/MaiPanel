package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfig
import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfigStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 内存实现的 [AppLearningConfigStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppLearningConfigStore(
    initial: AppLearningConfig = AppLearningConfig(),
) : AppLearningConfigStore {
    private val state: MutableStateFlow<AppLearningConfig> = MutableStateFlow(initial)

    override val config: Flow<AppLearningConfig> = state.asStateFlow()

    override suspend fun update(transform: (AppLearningConfig) -> AppLearningConfig) {
        state.update(transform)
    }
}
