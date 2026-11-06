package io.github.chinokou.maipanel.feature.home.domain

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 首页布局的状态来源（docs/ARCHITECTURE.md §11.2）。
 *
 * 构造时校验模块与卡片集合：标识重复或字段缺失属于装配缺陷，直接终止（docs/ARCHITECTURE.md §10.2）。
 * 注入的设置、模块集合与卡片集合合并为 [layout]；[update] 在写入前清除未登记的标识。内部作用域与进程
 * 同寿命，随应用结束释放。
 */
@Singleton
internal class HomeLayoutRepository
    @Inject
    constructor(
        private val preferencesStore: PreferencesStore,
        private val controller: HomeLayoutController,
        moduleDescriptors: Set<@JvmSuppressWildcards ModuleDescriptor>,
        homeCards: Set<@JvmSuppressWildcards HomeCard>,
        dispatchers: AppDispatchers,
    ) {
        private val modules: List<ModuleDescriptor> = moduleDescriptors.toList()
        private val cards: List<HomeCard> = homeCards.toList()
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)

        init {
            ModuleRegistry.validate(modules)
            HomeCardRegistry.validate(cards)
        }

        /** 当前布局。 */
        val layout: StateFlow<HomeLayout> =
            preferencesStore.preferences
                .map { preferences -> controller.resolve(preferences, modules, cards) }
                .stateIn(
                    scope = scope,
                    started = SharingStarted.Eagerly,
                    initialValue = controller.resolve(AppPreferences(), modules, cards),
                )

        /** 以 [transform] 修改设置并写入；写入前清除未登记的标识。 */
        suspend fun update(transform: (AppPreferences) -> AppPreferences) {
            preferencesStore.update { preferences ->
                controller.normalize(transform(preferences), modules, cards)
            }
        }
    }
