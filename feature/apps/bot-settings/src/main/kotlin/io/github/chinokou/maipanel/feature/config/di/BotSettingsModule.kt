package io.github.chinokou.maipanel.feature.config.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.config.ConfigDestination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.PanelApplication
import io.github.chinokou.maipanel.core.navigation.module.panelApplication
import io.github.chinokou.maipanel.feature.config.R
import io.github.chinokou.maipanel.feature.config.ui.bot.BotSettingsRoute

/**
 * 配置能力区域的依赖注入（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 每个应用提供自己的入口与页面内容。
 */
@Module
@InstallIn(SingletonComponent::class)
object BotSettingsModule {
    /** “麦麦设置”的模块描述。 */
    @Provides
    @IntoSet
    fun botSettingsModule(): PanelApplication = botSettingsApplication
}

private val botSettingsApplication =
    panelApplication<ConfigDestination.BotSettings>(
        ModuleDescriptor(
            id = "maibot-settings",
            group = AreaGroup.Configure,
            title = R.string.config_bot_title,
            shortTitle = R.string.config_bot_short_title,
            icon = MaiIcons.BotSettings.module,
            keywords = R.array.config_bot_keywords,
            entry = ConfigDestination.BotSettings,
            defaultHomeVisible = true,
            defaultNavPinned = false,
        ),
    ) { onBack -> BotSettingsRoute(onBack = onBack) }
