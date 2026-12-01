package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ChatTargetOption
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ConfigRepository
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonElement
import javax.inject.Inject

/**
 * 麦麦设置页的薄壳 ViewModel（docs/ARCHITECTURE.md §11.8）。
 *
 * 只持有协调器并转发回调；导航、编辑域、丢失确认与胶囊全部由 [EditScopeCoordinator] 负责。
 */
@HiltViewModel
internal class BotSettingsViewModel
    @Inject
    constructor(
        repository: ConfigRepository,
    ) : ViewModel() {
        private val coordinator: EditScopeCoordinator =
            EditScopeCoordinator(repository = repository, coroutineScope = viewModelScope)

        /** 页面状态。 */
        val state: StateFlow<BotSettingsUiState> = coordinator.state

        init {
            coordinator.load()
        }

        fun retryLoad() {
            coordinator.retryLoad()
        }

        fun toggleGroup(groupId: String) {
            coordinator.toggleGroup(groupId = groupId)
        }

        fun toggleTab(tabId: String) {
            coordinator.toggleTab(tabId = tabId)
        }

        fun selectTab(tabId: String) {
            coordinator.selectTab(tabId = tabId)
        }

        fun selectOverview() {
            coordinator.selectOverview()
        }

        fun selectOverviewTab(tabId: String) {
            coordinator.selectOverviewTab(tabId = tabId)
        }

        fun applyLaunchTarget(
            tabId: String,
            pageId: String? = null,
            blockId: String? = null,
        ) {
            coordinator.applyLaunchTarget(
                tabId = tabId,
                pageId = pageId,
                blockId = blockId,
            )
        }

        fun selectOverviewTarget(
            tabId: String,
            pageId: String? = null,
            sharedKind: SharedGroupKind? = null,
            blockId: String? = null,
        ) {
            coordinator.selectOverviewTarget(
                tabId = tabId,
                pageId = pageId,
                sharedKind = sharedKind,
                blockId = blockId,
            )
        }

        fun selectPage(
            tabId: String,
            pageId: String,
        ) {
            coordinator.selectPage(tabId = tabId, pageId = pageId)
        }

        fun toggleExpanded(pageId: String) {
            coordinator.toggleExpanded(pageId)
        }

        fun openDrawer() {
            coordinator.openDrawer()
        }

        fun toggleDrawer() {
            coordinator.toggleDrawer()
        }

        fun closeDrawer() {
            coordinator.closeDrawer()
        }

        fun toggleAdvanced() {
            coordinator.toggleAdvanced()
        }

        fun requestExit(action: () -> Unit) {
            coordinator.requestExit(action)
        }

        fun requestBackgroundLossCheck(onExit: () -> Unit) {
            coordinator.requestBackgroundLossCheck(onExit = onExit)
        }

        fun confirmLoss() {
            coordinator.confirmLoss()
        }

        fun cancelLoss() {
            coordinator.cancelLoss()
        }

        fun save() {
            coordinator.save()
        }

        fun confirmPendingSave() {
            coordinator.confirmPendingSave()
        }

        fun dismissPendingSave() {
            coordinator.dismissPendingSave()
        }

        fun dismissFeedback() {
            coordinator.dismissFeedback()
        }

        fun refresh() {
            coordinator.refresh()
        }

        fun handleStatusClick() {
            coordinator.handleStatusClick()
        }

        fun updateField(
            path: FieldPath,
            value: JsonElement,
        ) {
            coordinator.updateField(path = path, value = value)
        }

        fun updateSourceText(text: String) {
            coordinator.updateSourceText(text = text)
        }

        fun selectSharedKind(kind: SharedGroupKind) {
            coordinator.selectSharedKind(kind = kind)
        }

        fun updateSharedSearch(text: String) {
            coordinator.updateSharedSearch(text = text)
        }

        fun openAddTarget(groupIndex: Int) {
            coordinator.openAddTarget(groupIndex = groupIndex)
        }

        fun closeAddTarget() {
            coordinator.closeAddTarget()
        }

        fun addTarget(option: ChatTargetOption) {
            coordinator.addTarget(option = option)
        }

        fun removeTarget(
            groupIndex: Int,
            targetKey: String,
        ) {
            coordinator.removeTarget(groupIndex = groupIndex, targetKey = targetKey)
        }

        fun addGroup() {
            coordinator.addGroup()
        }

        fun removeGroup(index: Int) {
            coordinator.removeGroup(index = index)
        }

        override fun onCleared() {
            coordinator.dispose()
            super.onCleared()
        }
    }
