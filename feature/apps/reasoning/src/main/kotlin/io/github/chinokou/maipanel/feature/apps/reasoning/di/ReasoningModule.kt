package io.github.chinokou.maipanel.feature.apps.reasoning.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.PanelApplication
import io.github.chinokou.maipanel.core.navigation.apps.panelApplication
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import io.github.chinokou.maipanel.feature.apps.reasoning.data.ReasoningConstants
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningRoute

/** 推理过程应用模块的依赖注入声明（docs/ARCHITECTURE.md §7.2、§12）。 */
@Module
@InstallIn(SingletonComponent::class)
public object ReasoningModule {
    /** 向模块注册表提供“推理过程”应用。 */
    @Provides
    @IntoSet
    public fun reasoningApplication(): PanelApplication = reasoningPanelApplication
}

private val reasoningPanelApplication: PanelApplication =
    panelApplication(
        id = ReasoningConstants.APP_ID,
        group = AreaGroup.Run,
        title = R.string.reasoning_title,
        shortTitle = R.string.reasoning_short_title,
        icon = MaiIcons.Domain.brain,
        keywords = R.array.reasoning_keywords,
        defaultOrder = 4,
        defaultHomeVisible = true,
        defaultNavPinned = false,
        storageDomainId = null,
    ) { onBack ->
        val navigator = LocalMaiNavigator.current
        ReasoningRoute(onBack = onBack, onNavigate = navigator::navigate)
    }
