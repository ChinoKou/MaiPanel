package io.github.chinokou.maipanel.feature.config.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.config.ConfigDestination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.feature.config.R
import io.github.chinokou.maipanel.feature.config.navigation.configEntries

/**
 * 配置能力区域的依赖注入（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 两个模块共享一个条目安装器，各自的模块描述分别进入抽屉与“全部应用”；两者都不进入底栏。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ConfigModule {
    /** 两个页面的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.configEntries() }

    /** “麦麦设置”的模块描述。 */
    @Provides
    @IntoSet
    fun botSettingsModule(): ModuleDescriptor =
        ModuleDescriptor(
            id = "maibot-settings",
            group = AreaGroup.Configure,
            title = R.string.config_bot_title,
            shortTitle = R.string.config_bot_short_title,
            icon = MaiIcons.BotSettings.module,
            keywords = R.array.config_bot_keywords,
            entry = ConfigDestination.BotSettings,
            defaultHomeVisible = true,
            mountable = false,
        )

    /** “模型配置”的模块描述。 */
    @Provides
    @IntoSet
    fun modelConfigModule(): ModuleDescriptor =
        ModuleDescriptor(
            id = "model-config",
            group = AreaGroup.Configure,
            title = R.string.config_model_title,
            shortTitle = R.string.config_model_short_title,
            icon = MaiIcons.Domain.models,
            keywords = R.array.config_model_keywords,
            entry = ConfigDestination.ModelConfig,
            defaultHomeVisible = true,
            mountable = false,
        )
}
