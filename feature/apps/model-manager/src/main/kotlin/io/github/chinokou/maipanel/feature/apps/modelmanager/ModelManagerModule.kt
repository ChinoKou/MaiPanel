package io.github.chinokou.maipanel.feature.apps.modelmanager

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.PanelApplication
import io.github.chinokou.maipanel.core.navigation.apps.panelApplication
import io.github.chinokou.maipanel.feature.apps.modelmanager.ui.ModelConfigRoute

@Module
@InstallIn(SingletonComponent::class)
object ModelManagerModule {
    const val APP_ID: String = "model-config"

    @Provides
    @IntoSet
    fun application(): PanelApplication = modelConfigApplication
}

private val modelConfigApplication: PanelApplication =
    panelApplication(
        id = ModelManagerModule.APP_ID,
        group = AreaGroup.Configure,
        title = R.string.config_model_title,
        shortTitle = R.string.config_model_short_title,
        icon = MaiIcons.Domain.models,
        keywords = R.array.config_model_keywords,
        defaultOrder = 1,
        defaultHomeVisible = true,
        defaultNavPinned = false,
    ) { onBack -> ModelConfigRoute(onBack = onBack) }
