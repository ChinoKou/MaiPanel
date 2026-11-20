package io.github.chinokou.maipanel.feature.apps.modelmanager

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
import io.github.chinokou.maipanel.feature.config.ui.model.ModelConfigRoute

@Module
@InstallIn(SingletonComponent::class)
object ModelManagerModule {
    @Provides
    @IntoSet
    fun application(): PanelApplication = modelConfigApplication
}

private val modelConfigApplication =
    panelApplication<ConfigDestination.ModelConfig>(
        ModuleDescriptor(
            id = "model-config",
            group = AreaGroup.Configure,
            title = R.string.config_model_title,
            shortTitle = R.string.config_model_short_title,
            icon = MaiIcons.Domain.models,
            keywords = R.array.config_model_keywords,
            entry = ConfigDestination.ModelConfig,
            defaultNavPinned = false,
        ),
    ) { onBack -> ModelConfigRoute(onBack = onBack) }
