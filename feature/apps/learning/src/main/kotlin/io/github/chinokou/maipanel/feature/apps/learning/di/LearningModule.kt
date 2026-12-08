package io.github.chinokou.maipanel.feature.apps.learning.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.PanelApplication
import io.github.chinokou.maipanel.core.navigation.apps.panelApplication
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.data.LearningConstants
import io.github.chinokou.maipanel.feature.apps.learning.ui.LearningRoute

/** 学习应用模块的依赖注入声明（docs/ARCHITECTURE.md §7.2、§12）。 */
@Module
@InstallIn(SingletonComponent::class)
public object LearningModule {
    /** 向应用注册表提供「学习」应用。 */
    @Provides
    @IntoSet
    public fun learningApplication(): PanelApplication = learningPanelApplication
}

private val learningPanelApplication: PanelApplication =
    panelApplication(
        id = LearningConstants.APP_ID,
        group = AreaGroup.Data,
        title = R.string.learning_area_title,
        shortTitle = R.string.learning_area_short_title,
        icon = MaiIcons.Domain.learning,
        keywords = R.array.learning_area_keywords,
        defaultOrder = 5,
        defaultHomeVisible = true,
        defaultNavPinned = false,
        storageDomainId = null,
    ) { onBack ->
        LearningRoute(onBack = onBack)
    }
