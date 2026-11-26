package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** 一次布局写入：写回的布局与调用方要的结果。 */
internal data class HomeLayoutUpdate<T>(
    val layout: HomeLayout,
    val result: T,
)

/**
 * 首页布局的状态来源（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 构造时校验模块与卡片集合：标识重复或字段缺失属于装配缺陷，直接终止（docs/ARCHITECTURE.md §10.2）。
 * 注入的设置、模块集合与卡片集合合并为 [layout]；[update] 与 [updateWithResult] 在仓库内串行执行，
 * 读取最新的设置、应用传入的变换后一次性写回，避免两份布局互相覆盖。内部作用域与进程同寿命，随应用
 * 结束释放。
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
        private val writeMutex: Mutex = Mutex()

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

        /** 以 [transform] 修改布局并写入，不返回结果。 */
        suspend fun update(transform: (HomeLayout) -> HomeLayout) {
            updateWithResult { layout -> HomeLayoutUpdate(layout = transform(layout), result = Unit) }
        }

        /**
         * 以 [transform] 修改布局并写入，返回变换给出的结果。
         *
         * 变换在写入临界区里对最新布局执行，结果只在写入完成后返回；布局没有变化时不写设置，
         * 调用方不会因为一次被拒绝的操作改写设置文件。写入失败时异常向上抛出。
         *
         * @param transform 返回新布局与调用方要的结果。
         */
        suspend fun <T> updateWithResult(transform: (HomeLayout) -> HomeLayoutUpdate<T>): T =
            writeMutex.withLock {
                val current: HomeLayout = controller.resolve(preferencesStore.preferences.first(), modules, cards)
                val update: HomeLayoutUpdate<T> = transform(current)
                if (update.layout != current) {
                    preferencesStore.update { preferences -> controller.toPreferences(preferences, update.layout) }
                }
                update.result
            }
    }
