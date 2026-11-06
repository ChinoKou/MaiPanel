package io.github.chinokou.maipanel.feature.home.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeEditController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayout
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.home.domain.NavMountController
import io.github.chinokou.maipanel.feature.home.domain.NavMountResult
import io.github.chinokou.maipanel.feature.home.ui.home.moveItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * "全部模块"页的 ViewModel（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 开关、卡片排序、底栏的挂载与卸载立即写入设置；抽屉排序与底栏排序先改草稿，"保存"写入、"取消"
 * 只丢弃本次拖动。挂载被拒绝时给出提示，提示在一次操作后被替换。
 *
 * @param layoutRepository 布局与设置的写入点。
 * @param navMountController 底栏挂载与卸载。
 * @param editController "编辑首页"的跨页面请求。
 */
@HiltViewModel
internal class ModuleCatalogViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
        private val navMountController: NavMountController,
        private val editController: HomeEditController,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<ModuleCatalogUiState> = MutableStateFlow(ModuleCatalogUiState())

        /** 页面状态。 */
        val state: StateFlow<ModuleCatalogUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                layoutRepository.layout.collect { layout: HomeLayout -> applyLayout(layout) }
            }
        }

        /** 移动抽屉排序的草稿；第一次移动时从当前顺序建立草稿。 */
        fun moveDrawerModule(
            from: Int,
            to: Int,
        ) {
            val current: ModuleCatalogUiState = mutableState.value
            val draft: List<ModuleDescriptor> = current.draftOrder ?: current.drawerModules
            mutableState.update { state -> state.copy(draftOrder = moveItem(draft, from = from, to = to)) }
        }

        /** 上移一个抽屉模块（拖动之外的替代动作）。 */
        fun moveDrawerModuleUp(moduleId: String) {
            val current: ModuleCatalogUiState = mutableState.value
            val draft: List<ModuleDescriptor> = current.draftOrder ?: current.drawerModules
            val index: Int = draft.indexOfFirst { module -> module.id == moduleId }
            if (index <= 0) {
                return
            }
            moveDrawerModule(from = index, to = index - 1)
        }

        /** 下移一个抽屉模块（拖动之外的替代动作）。 */
        fun moveDrawerModuleDown(moduleId: String) {
            val current: ModuleCatalogUiState = mutableState.value
            val draft: List<ModuleDescriptor> = current.draftOrder ?: current.drawerModules
            val index: Int = draft.indexOfFirst { module -> module.id == moduleId }
            if (index < 0 || index >= draft.lastIndex) {
                return
            }
            moveDrawerModule(from = index, to = index + 1)
        }

        /** 保存抽屉排序；没有草稿时不做任何事。 */
        fun saveDrawerOrder() {
            val draft: List<ModuleDescriptor> = mutableState.value.draftOrder ?: return
            mutableState.update { state -> state.copy(draftOrder = null) }
            viewModelScope.launch {
                layoutRepository.update { layout -> layout.copy(drawerModules = draft) }
            }
        }

        /** 取消抽屉排序：只丢弃本次草稿。 */
        fun cancelDrawerOrder() {
            mutableState.update { state -> state.copy(draftOrder = null) }
        }

        /** 显示或隐藏一个模块；立即写入。默认不显示在首页的模块在显示时记入首页顺序。 */
        fun setModuleVisible(
            moduleId: String,
            visible: Boolean,
        ) {
            viewModelScope.launch {
                layoutRepository.update { layout ->
                    if (visible) {
                        val module: ModuleDescriptor =
                            (layout.drawerModules + layout.hiddenModules).firstOrNull { candidate -> candidate.id == moduleId }
                                ?: return@update layout
                        layout.copy(
                            drawerModules =
                                if (layout.drawerModules.any { candidate -> candidate.id == moduleId }) {
                                    layout.drawerModules
                                } else {
                                    layout.drawerModules + module
                                },
                            hiddenModules = layout.hiddenModules.filterNot { candidate -> candidate.id == moduleId },
                        )
                    } else {
                        val module: ModuleDescriptor =
                            layout.drawerModules.firstOrNull { candidate -> candidate.id == moduleId }
                                ?: return@update layout
                        layout.copy(
                            drawerModules = layout.drawerModules.filterNot { candidate -> candidate.id == moduleId },
                            hiddenModules = layout.hiddenModules + module,
                        )
                    }
                }
            }
        }

        /** 显示或隐藏一张卡片；立即写入。 */
        fun setCardVisible(
            cardId: String,
            visible: Boolean,
        ) {
            viewModelScope.launch {
                layoutRepository.update { layout ->
                    if (visible) {
                        val card: HomeCard = layout.hiddenCards.firstOrNull { candidate -> candidate.id == cardId } ?: return@update layout
                        layout.copy(
                            cards = layout.cards + card,
                            hiddenCards = layout.hiddenCards.filterNot { candidate -> candidate.id == cardId },
                        )
                    } else {
                        val card: HomeCard = layout.cards.firstOrNull { candidate -> candidate.id == cardId } ?: return@update layout
                        layout.copy(
                            cards = layout.cards.filterNot { candidate -> candidate.id == cardId },
                            hiddenCards = layout.hiddenCards + card,
                        )
                    }
                }
            }
        }

        /** 卡片排序的替代动作：上移或下移一张卡片；立即写入。 */
        fun moveCard(
            cardId: String,
            up: Boolean,
        ) {
            val current: ModuleCatalogUiState = mutableState.value
            val ordered: List<HomeCard> = current.cards + current.hiddenCards
            val index: Int = ordered.indexOfFirst { card -> card.id == cardId }
            if (index < 0) {
                return
            }
            val target: Int = if (up) index - 1 else index + 1
            val moved: List<HomeCard> = moveItem(ordered, from = index, to = target)
            if (moved === ordered) {
                return
            }
            val hiddenIds: Set<String> = current.hiddenCards.map { card -> card.id }.toSet()
            viewModelScope.launch {
                layoutRepository.update { layout ->
                    layout.copy(
                        cards = moved.filterNot { card -> card.id in hiddenIds },
                        hiddenCards = moved.filter { card -> card.id in hiddenIds },
                    )
                }
            }
        }

        /** 把一个模块加入底栏；结果在写入完成后返回，被拒绝时给出提示。 */
        fun mountNavModule(moduleId: String) {
            viewModelScope.launch {
                val result: NavMountResult = navMountController.mount(moduleId)
                val message: Int? =
                    when (result) {
                        NavMountResult.Mounted -> null
                        NavMountResult.LimitReached -> R.string.home_catalog_nav_limit
                        NavMountResult.NotMountable -> R.string.home_catalog_nav_not_mountable
                        NavMountResult.Duplicate -> R.string.home_catalog_nav_duplicate
                    }
                mutableState.update { state -> state.copy(navMessage = message) }
            }
        }

        /** 把一个模块移出底栏；立即写入。 */
        fun unmountNavModule(moduleId: String) {
            viewModelScope.launch { navMountController.unmount(moduleId) }
        }

        /** 上移一个底栏条目（拖动之外的替代动作）；第一次移动时从当前顺序建立草稿。 */
        fun moveNavModuleUp(moduleId: String) {
            val current: ModuleCatalogUiState = mutableState.value
            val draft: List<ModuleDescriptor> = current.draftNavOrder ?: current.navModules
            val index: Int = draft.indexOfFirst { module -> module.id == moduleId }
            if (index <= 0) {
                return
            }
            mutableState.update { state -> state.copy(draftNavOrder = moveItem(draft, from = index, to = index - 1)) }
        }

        /** 下移一个底栏条目（拖动之外的替代动作）。 */
        fun moveNavModuleDown(moduleId: String) {
            val current: ModuleCatalogUiState = mutableState.value
            val draft: List<ModuleDescriptor> = current.draftNavOrder ?: current.navModules
            val index: Int = draft.indexOfFirst { module -> module.id == moduleId }
            if (index < 0 || index >= draft.lastIndex) {
                return
            }
            mutableState.update { state -> state.copy(draftNavOrder = moveItem(draft, from = index, to = index + 1)) }
        }

        /** 保存底栏排序；没有草稿时不做任何事。 */
        fun saveNavOrder() {
            val draft: List<ModuleDescriptor> = mutableState.value.draftNavOrder ?: return
            mutableState.update { state -> state.copy(draftNavOrder = null) }
            viewModelScope.launch {
                layoutRepository.update { layout -> layout.copy(navModuleIds = draft.map { module -> module.id }) }
            }
        }

        /** 取消底栏排序：只丢弃本次草稿。 */
        fun cancelNavOrder() {
            mutableState.update { state -> state.copy(draftNavOrder = null) }
        }

        /** 关闭挂载被拒绝的提示。 */
        fun dismissNavMessage() {
            mutableState.update { state -> state.copy(navMessage = null) }
        }

        /** 请求首页进入编辑态；导航由调用方拉回首页。 */
        fun requestHomeEdit() {
            editController.request()
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                val allModules: List<ModuleDescriptor> = layout.drawerModules + layout.hiddenModules
                val moduleById: Map<String, ModuleDescriptor> = allModules.associateBy { module -> module.id }
                val navModules: List<ModuleDescriptor> = layout.navModuleIds.mapNotNull { id -> moduleById[id] }
                val navIds: Set<String> = navModules.map { module -> module.id }.toSet()
                state.copy(
                    drawerModules = layout.drawerModules,
                    hiddenModules = layout.hiddenModules,
                    cards = layout.cards,
                    hiddenCards = layout.hiddenCards,
                    navModules = navModules,
                    mountableModules =
                        allModules.filter { module -> module.mountable && module.id !in navIds },
                    draftNavOrder = state.draftNavOrder?.takeIf { draft -> draft.map { module -> module.id } == layout.navModuleIds },
                )
            }
        }
    }
