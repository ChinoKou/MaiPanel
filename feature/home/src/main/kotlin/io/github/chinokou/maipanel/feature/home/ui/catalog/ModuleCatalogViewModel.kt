package io.github.chinokou.maipanel.feature.home.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.home.domain.HomeEditController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayout
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.home.ui.home.moveItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * "全部模块"页的 ViewModel（docs/ARCHITECTURE.md §11.2）。
 *
 * 开关与卡片排序立即写入设置；抽屉排序先改草稿，"保存"写入、"取消"只丢弃本次拖动。
 */
@HiltViewModel
internal class ModuleCatalogViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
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
                layoutRepository.update { preferences ->
                    preferences.copy(homeModuleIds = draft.map { module -> module.id })
                }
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
                layoutRepository.update { preferences ->
                    if (visible) {
                        preferences.copy(
                            hiddenModuleIds = preferences.hiddenModuleIds - moduleId,
                            homeModuleIds = (preferences.homeModuleIds + moduleId).distinct(),
                        )
                    } else {
                        preferences.copy(hiddenModuleIds = preferences.hiddenModuleIds + moduleId)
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
                layoutRepository.update { preferences ->
                    preferences.copy(
                        hiddenCardIds =
                            if (visible) {
                                preferences.hiddenCardIds - cardId
                            } else {
                                preferences.hiddenCardIds + cardId
                            },
                    )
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
            viewModelScope.launch {
                layoutRepository.update { preferences ->
                    preferences.copy(homeCardIds = moved.map { card -> card.id })
                }
            }
        }

        /** 请求首页进入编辑态；导航由调用方拉回首页。 */
        fun requestHomeEdit() {
            editController.request()
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                state.copy(
                    drawerModules = layout.drawerModules,
                    hiddenModules = layout.hiddenModules,
                    cards = layout.cards,
                    hiddenCards = layout.hiddenCards,
                )
            }
        }
    }
