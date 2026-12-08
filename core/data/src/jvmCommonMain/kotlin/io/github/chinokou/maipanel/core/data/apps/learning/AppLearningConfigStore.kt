package io.github.chinokou.maipanel.core.data.apps.learning

import kotlinx.coroutines.flow.Flow

/** 学习应用设备全局配置（`app_learning_config`）仓库接口。 */
public interface AppLearningConfigStore {
    public val config: Flow<AppLearningConfig>

    public suspend fun update(transform: (AppLearningConfig) -> AppLearningConfig)
}
