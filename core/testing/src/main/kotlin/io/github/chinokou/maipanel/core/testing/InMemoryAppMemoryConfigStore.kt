package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfig
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfigStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 内存实现的 [AppMemoryConfigStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppMemoryConfigStore(
    initial: AppMemoryConfig = AppMemoryConfig(),
) : AppMemoryConfigStore {
    private val state: MutableStateFlow<AppMemoryConfig> = MutableStateFlow(initial)

    override val config: Flow<AppMemoryConfig> = state.asStateFlow()

    override suspend fun update(transform: (AppMemoryConfig) -> AppMemoryConfig) {
        state.update(transform)
    }
}
