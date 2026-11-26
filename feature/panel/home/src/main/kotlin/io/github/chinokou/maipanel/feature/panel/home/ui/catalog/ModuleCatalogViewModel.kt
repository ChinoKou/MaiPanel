package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayout
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.NavMountResult
import io.github.chinokou.maipanel.feature.panel.home.domain.moveItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * "全部应用"页的 ViewModel（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 全部、首页排序与导航排序三个页签共用同一份草稿与保存状态：首页显隐开关、抽屉排列、
 * 导航栏固定/移除与导航栏排列先写入内存草稿，由右上角保存状态胶囊统一提交写入或放弃。
 *
 * @param layoutRepository 布局与设置的唯一读取及写入源。
 */
@HiltViewModel
internal class ModuleCatalogViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<ModuleCatalogUiState> = MutableStateFlow(ModuleCatalogUiState())

        /** 页面状态。 */
        val state: StateFlow<ModuleCatalogUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                layoutRepository.layout.collect { layout: HomeLayout -> applyLayout(layout) }
            }
        }

        /** 切换一个应用是否显示在首页应用区；仅修改共享草稿，待统一保存生效。 */
        fun setModuleVisible(
            moduleId: String,
            visible: Boolean,
        ) {
            updateDraft { working ->
                applyVisibilityToDraft(current = working, moduleId = moduleId, visible = visible)
            }
        }

        /** 移动首页应用区排序草稿。 */
        fun moveDrawerModule(
            from: Int,
            to: Int,
        ) {
            updateDraft { working ->
                working.copy(drawerModules = moveItem(working.drawerModules, from = from, to = to))
            }
        }

        /** 上移一个首页应用区的条目。 */
        fun moveDrawerModuleUp(moduleId: String) {
            updateDraft { working ->
                val moved: List<ModuleDescriptor> =
                    moveModuleInListByDelta(working.drawerModules, moduleId = moduleId, delta = -1)
                        ?: return@updateDraft working
                working.copy(drawerModules = moved)
            }
        }

        /** 下移一个首页应用区的条目。 */
        fun moveDrawerModuleDown(moduleId: String) {
            updateDraft { working ->
                val moved: List<ModuleDescriptor> =
                    moveModuleInListByDelta(working.drawerModules, moduleId = moduleId, delta = 1)
                        ?: return@updateDraft working
                working.copy(drawerModules = moved)
            }
        }

        /** 按完整标识序列重排首页应用区草稿。 */
        fun reorderDrawerModules(orderedIds: List<String>) {
            updateDraft { working ->
                val reordered: List<ModuleDescriptor> =
                    reorderModulesByIds(working.drawerModules, orderedIds = orderedIds)
                        ?: return@updateDraft working
                working.copy(drawerModules = reordered)
            }
        }

        /** 在共享草稿中固定应用到导航栏；超限、重复或不可挂载时显示提示且不改动草稿。 */
        fun mountNavModule(moduleId: String) {
            mutableState.update { current ->
                val working: CatalogLayoutDraft = current.workingDraft()
                when (val outcome: DraftNavMountOutcome = applyMountNavToDraft(current = working, moduleId = moduleId)) {
                    is DraftNavMountOutcome.Updated -> {
                        current.withNormalizedDraft(nextDraft = outcome.draft, clearNavMessage = true)
                    }

                    is DraftNavMountOutcome.Rejected -> {
                        val message: Int =
                            when (outcome.reason) {
                                NavMountResult.Mounted -> R.string.home_catalog_nav_dismiss
                                NavMountResult.LimitReached -> R.string.home_catalog_nav_limit
                                NavMountResult.NotMountable -> R.string.home_catalog_nav_not_mountable
                                NavMountResult.Duplicate -> R.string.home_catalog_nav_duplicate
                            }
                        current.copy(navMessage = message)
                    }
                }
            }
        }

        /** 在共享草稿中将应用从导航栏移除。 */
        fun unmountNavModule(moduleId: String) {
            updateDraft(clearNavMessage = true) { working ->
                applyUnmountNavToDraft(current = working, moduleId = moduleId)
            }
        }

        /** 移动导航栏应用排序草稿。 */
        fun moveNavModule(
            from: Int,
            to: Int,
        ) {
            updateDraft { working ->
                working.copy(navModules = moveItem(working.navModules, from = from, to = to))
            }
        }

        /** 上移一个导航栏条目。 */
        fun moveNavModuleUp(moduleId: String) {
            updateDraft { working ->
                val moved: List<ModuleDescriptor> =
                    moveModuleInListByDelta(working.navModules, moduleId = moduleId, delta = -1)
                        ?: return@updateDraft working
                working.copy(navModules = moved)
            }
        }

        /** 下移一个导航栏条目。 */
        fun moveNavModuleDown(moduleId: String) {
            updateDraft { working ->
                val moved: List<ModuleDescriptor> =
                    moveModuleInListByDelta(working.navModules, moduleId = moduleId, delta = 1)
                        ?: return@updateDraft working
                working.copy(navModules = moved)
            }
        }

        /** 按完整标识序列重排导航栏挂载应用草稿。 */
        fun reorderNavModules(orderedIds: List<String>) {
            updateDraft { working ->
                val reordered: List<ModuleDescriptor> =
                    reorderModulesByIds(working.navModules, orderedIds = orderedIds)
                        ?: return@updateDraft working
                working.copy(navModules = reordered)
            }
        }

        /** 统一提交保存三个页签共享的草稿。 */
        fun saveChanges() {
            val current: ModuleCatalogUiState = mutableState.value
            if (current.saveState == CatalogSaveState.Saving || !current.hasUnsavedChanges) {
                return
            }
            val pendingDraft: CatalogLayoutDraft = current.draft ?: return
            val navChanged: Boolean =
                pendingDraft.navModules.map { module -> module.id } !=
                    current.navModules.map { module -> module.id }
            mutableState.update { state ->
                state.copy(saveState = CatalogSaveState.Saving, navMessage = null)
            }
            viewModelScope.launch {
                layoutRepository.update { layout ->
                    layout.copy(
                        drawerModules = pendingDraft.drawerModules,
                        hiddenModules = pendingDraft.hiddenModules,
                        navModuleIds = pendingDraft.navModules.map { module -> module.id },
                        navModulesCustomized = layout.navModulesCustomized || navChanged,
                    )
                }
                mutableState.update { state ->
                    state.copy(
                        draft = null,
                        saveState = CatalogSaveState.Saved,
                        navMessage = null,
                    )
                }
            }
        }

        /** 放弃当前未保存的全部草稿更改。 */
        fun discardChanges() {
            mutableState.update { state ->
                state.copy(
                    draft = null,
                    saveState = CatalogSaveState.Synced,
                    navMessage = null,
                )
            }
        }

        /** 关闭挂载被拒绝的提示。 */
        fun dismissNavMessage() {
            mutableState.update { state -> state.copy(navMessage = null) }
        }

        private fun updateDraft(
            clearNavMessage: Boolean = false,
            transform: (CatalogLayoutDraft) -> CatalogLayoutDraft,
        ) {
            mutableState.update { current ->
                val nextDraft: CatalogLayoutDraft = transform(current.workingDraft())
                current.withNormalizedDraft(nextDraft = nextDraft, clearNavMessage = clearNavMessage)
            }
        }

        private fun ModuleCatalogUiState.workingDraft(): CatalogLayoutDraft =
            draft ?: CatalogLayoutDraft(
                drawerModules = drawerModules,
                hiddenModules = hiddenModules,
                navModules = navModules,
            )

        private fun ModuleCatalogUiState.withNormalizedDraft(
            nextDraft: CatalogLayoutDraft,
            clearNavMessage: Boolean = false,
        ): ModuleCatalogUiState {
            val normalized: CatalogLayoutDraft? =
                nextDraft.takeIf { candidate ->
                    candidate.hasChangesAgainst(
                        savedDrawer = drawerModules,
                        savedHidden = hiddenModules,
                        savedNav = navModules,
                    )
                }
            return copy(
                draft = normalized,
                saveState = if (normalized != null) CatalogSaveState.Synced else saveState,
                navMessage = if (clearNavMessage) null else navMessage,
            )
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                val allModules: List<ModuleDescriptor> = layout.drawerModules + layout.hiddenModules
                val moduleById: Map<String, ModuleDescriptor> = allModules.associateBy { module -> module.id }
                val savedNav: List<ModuleDescriptor> = layout.navModuleIds.mapNotNull { id -> moduleById[id] }
                val normalizedDraft: CatalogLayoutDraft? =
                    state.draft?.takeIf { candidate ->
                        candidate.hasChangesAgainst(
                            savedDrawer = layout.drawerModules,
                            savedHidden = layout.hiddenModules,
                            savedNav = savedNav,
                        )
                    }
                state.copy(
                    drawerModules = layout.drawerModules,
                    hiddenModules = layout.hiddenModules,
                    navModules = savedNav,
                    draft = normalizedDraft,
                )
            }
        }
    }
