package io.github.chinokou.maipanel.core.data.apps.reasoning

import kotlinx.coroutines.flow.Flow

/** 推理过程应用设备全局配置（`app_reasoning_config`）仓库接口。 */
public interface AppReasoningConfigStore {
    public val config: Flow<AppReasoningConfig>

    public suspend fun update(transform: (AppReasoningConfig) -> AppReasoningConfig)
}
