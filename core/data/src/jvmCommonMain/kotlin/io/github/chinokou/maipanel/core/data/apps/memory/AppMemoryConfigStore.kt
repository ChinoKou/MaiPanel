package io.github.chinokou.maipanel.core.data.apps.memory

import kotlinx.coroutines.flow.Flow

/** 长期记忆应用设备全局配置（`app_memory_config`）仓库接口。 */
public interface AppMemoryConfigStore {
    public val config: Flow<AppMemoryConfig>

    public suspend fun update(transform: (AppMemoryConfig) -> AppMemoryConfig)
}
