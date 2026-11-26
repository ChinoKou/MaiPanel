package io.github.chinokou.maipanel.feature.apps.botsettings

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.PanelApplication
import io.github.chinokou.maipanel.core.navigation.apps.panelApplication
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.BotSettingsRoute
import io.github.chinokou.maipanel.feature.config.R

@Module
@InstallIn(SingletonComponent::class)
object BotSettingsModule {
    const val APP_ID: String = "maibot-settings"

    @Provides
    @IntoSet
    fun application(): PanelApplication = botSettingsApplication
}

private val botSettingsApplication: PanelApplication =
    panelApplication(
        id = BotSettingsModule.APP_ID,
        group = AreaGroup.Configure,
        title = R.string.config_bot_title,
        shortTitle = R.string.config_bot_short_title,
        icon = MaiIcons.BotSettings.module,
        keywords = R.array.config_bot_keywords,
        defaultOrder = 0,
        defaultHomeVisible = true,
        defaultNavPinned = false,
    ) { onBack -> BotSettingsRoute(onBack = onBack) }
