package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.config.BotConfigDto
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.form.ui.FormEditorContextBuilder
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ChatTargetOption
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ConfigRepository
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sectionObjectOrEmpty
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sharedGroupsOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.COMMON_GROUP_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPages
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.DisplayPage
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.DisplayPageKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.OVERVIEW_ROW_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_PAGE_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsCatalog
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsCatalogBuilder
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsCatalogRules
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsGroup
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsTab
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.ComposedEditScope
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScope
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeCommand
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeId
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeSpec
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeUiState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.GraphicalEditScope
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.ScopeSubmitOutcome
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.SharedGroupsEditScope
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.SourceEditScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * 麦麦设置的协调器（docs/ARCHITECTURE.md §11.8）。
 *
 * 负责读取 schema、生成目录、当前组与页签、每页签的当前页面、展开状态、抽屉、切换守卫、面包屑、
 * 胶囊读取与提交入口。编辑域只提供自身状态；协调器不判断域的类型，只把命令转给当前域。
 */
internal class EditScopeCoordinator(
    private val repository: ConfigRepository,
    private val coroutineScope: CoroutineScope,
) {
    private val mutableState: MutableStateFlow<BotSettingsUiState> = MutableStateFlow(BotSettingsUiState())

    /** 页面状态。 */
    val state: StateFlow<BotSettingsUiState> = mutableState.asStateFlow()

    private val guard: ScopeSwitchGuard = ScopeSwitchGuard()
    private val scopes: MutableMap<String, EditScope> = linkedMapOf()
    private val selectedPageByTab: MutableMap<String, String> = mutableMapOf()

    private var schema: ConfigSchemaDto? = null
    private var catalog: SettingsCatalog = SettingsCatalog(emptyList())
    private var content: ContentState<Unit> = ContentState.Loading
    private var currentGroupId: String? = null
    private var currentTabId: String? = null
    private var expandedGroupId: String? = null
    private var expandedTabId: String? = null
    private var selectedPageId: String? = null
    private var expandedPageIds: Set<String> = emptySet()
    private var drawerOpen: Boolean = false
    private var drawerFocusRowId: String? = null
    private var drawerFocusToken: Long = 0L
    private var advanced: Boolean = false
    private var refreshing: Boolean = false
    private var snapshotRefreshing: Boolean = false
    private var snapshotLoading: Boolean = false
    private var snapshotDirty: Boolean = true
    private var snapshotGeneration: Long = 0L
    private var overviewSnapshot: OverviewSnapshot = OverviewSnapshot()
    private var focusFieldToken: Long = 0L
    private var focusBlockId: String? = null
    private var pendingLaunchTarget: PendingLaunchTarget? = null
    private var saving: Boolean = false
    private var loadStarted: Boolean = false
    private var disposed: Boolean = false

    private data class PendingLaunchTarget(
        val tabId: String,
        val pageId: String?,
        val blockId: String?,
    )

    /** 读取 schema，生成目录并选中概览一级行。 */
    fun load() {
        if (loadStarted) {
            return
        }
        loadStarted = true
        coroutineScope.launch {
            content = ContentState.Loading
            publish()
            when (val result = repository.botSchema()) {
                is ApiResult.Failure -> {
                    content = ContentState.Failed(result.error)
                    publish()
                }

                is ApiResult.Success -> {
                    schema = result.value
                    catalog = SettingsCatalogBuilder.build(schema = result.value, rules = SettingsCatalogRules.Default)
                    content = ContentState.Content(Unit)
                    currentGroupId = null
                    currentTabId = null
                    expandedGroupId = null
                    expandedTabId = null
                    selectedPageId = null
                    publish()
                    ensureOverviewSnapshot()
                    val queued: PendingLaunchTarget? = pendingLaunchTarget
                    pendingLaunchTarget = null
                    if (queued != null) {
                        selectOverviewTarget(
                            tabId = queued.tabId,
                            pageId = queued.pageId,
                            sharedKind = null,
                            blockId = queued.blockId,
                        )
                    }
                }
            }
        }
    }

    /** schema 读取失败后重试。 */
    fun retryLoad() {
        if (content is ContentState.Content) {
            return
        }
        loadStarted = false
        content = ContentState.Loading
        publish()
        load()
    }

    /** 点击组行：只切换展开状态，不切换编辑域；展开时当前页签默认展开页面行。 */
    fun toggleGroup(groupId: String) {
        val group: SettingsGroup = catalog.group(groupId) ?: return
        expandedGroupId = if (expandedGroupId == groupId) null else groupId
        if (expandedGroupId == groupId) {
            val tab: SettingsTab? = currentTab()
            expandedTabId =
                tab
                    ?.takeIf { current -> group.tabs.any { candidate -> candidate.id == current.id } && current.hasPageRows() }
                    ?.id
        }
        publish()
    }

    /** 点击多页页签：只展开或收起页面行，不切换编辑域；同组内同时只展开一个页签。 */
    fun toggleTab(tabId: String) {
        val tab: SettingsTab = catalog.tab(tabId) ?: return
        if (!tab.hasPageRows()) {
            return
        }
        expandedTabId = if (expandedTabId == tabId) null else tabId
        publish()
    }

    /** 进入概览一级行：有未保存修改时先确认并销毁当前编辑域，随后显示概览。 */
    fun selectOverview() {
        if (currentTabId == null) {
            drawerOpen = false
            publish()
            return
        }
        guard.request(dirty = currentScopeHasDraft(), blocked = saving) {
            performOverviewSwitch()
        }
        publish()
    }

    /** 进入单页页签（记忆、共享组与源文件编辑）：切换编辑域并关闭抽屉。 */
    fun selectTab(tabId: String) {
        if (tabId == currentTabId) {
            drawerOpen = false
            publish()
            return
        }
        requestSwitch(tabId = tabId)
    }

    /** 概览里的页签跳转：进入该页签的第一个可编辑页面。 */
    fun selectOverviewTab(tabId: String) {
        selectOverviewTarget(tabId = tabId, pageId = null, sharedKind = null)
    }

    /** 跨应用外部直达目标；目录尚未加载完成时暂存并在加载成功后立即跳转与高亮。 */
    fun applyLaunchTarget(
        tabId: String,
        pageId: String? = null,
        blockId: String? = null,
    ) {
        if (content !is ContentState.Content) {
            pendingLaunchTarget = PendingLaunchTarget(tabId = tabId, pageId = pageId, blockId = blockId)
            return
        }
        selectOverviewTarget(
            tabId = tabId,
            pageId = pageId,
            sharedKind = null,
            blockId = blockId,
        )
    }

    /** 概览里的精准跳转：进入指定页签的指定可编辑页面、共享组分类与目标区块；分支目标顺延至首个可编辑子页。 */
    fun selectOverviewTarget(
        tabId: String,
        pageId: String? = null,
        sharedKind: SharedGroupKind? = null,
        blockId: String? = null,
    ) {
        val tab: SettingsTab = catalog.tab(tabId) ?: return
        selectedPageByTab.remove(tabId)
        val resolvedPageId: String? = resolveEditablePageId(tab = tab, pageId = pageId)
        val afterActivate: EditScopeCommand? = sharedKind?.let { kind -> EditScopeCommand.SelectSharedKind(kind = kind) }
        if (tab.id == currentTabId) {
            drawerOpen = false
            val scope: EditScope? = currentScope()
            if (resolvedPageId != null && resolvedPageId != selectedPageId) {
                selectedPageId = resolvedPageId
                selectedPageByTab[tab.id] = resolvedPageId
                expandedPageIds = expandedPageIds + tab.tree.ancestorIds(resolvedPageId)
                expandedTabId = tab.id
                scope?.handle(EditScopeCommand.ShowPage(resolvedPageId))
            }
            if (afterActivate != null && scope?.state?.value?.load is ContentState.Content) {
                scope.handle(afterActivate)
            }
            if (blockId != null && scope?.state?.value?.load is ContentState.Content) {
                focusBlockId = blockId
                focusFieldToken += 1
            }
            publish()
            return
        }
        requestSwitch(
            tabId = tab.id,
            pageId = resolvedPageId,
            afterActivate = afterActivate,
            targetBlockId = blockId,
        )
    }

    /** 页面行：切换编辑域并选中页面，同时关闭紧凑宽度抽屉；同一页签内只换页不确认。 */
    fun selectPage(
        tabId: String,
        pageId: String,
    ) {
        val tab: SettingsTab = catalog.tab(tabId) ?: return
        val page =
            tab.tree.page(pageId)
                ?: return
        if (page.children.isNotEmpty()) {
            toggleExpanded(pageId)
            return
        }
        if (page.writeScopes.isEmpty() && page.kind != DisplayPageKind.SpecialPage) {
            return
        }
        if (currentTabId != tabId) {
            requestSwitch(tabId = tabId, pageId = pageId)
            return
        }
        selectedPageId = pageId
        selectedPageByTab[tab.id] = pageId
        expandedPageIds = expandedPageIds + tab.tree.ancestorIds(pageId)
        expandedTabId = tab.id
        drawerOpen = false
        currentScope()?.handle(EditScopeCommand.ShowPage(pageId))
        publish()
    }

    /** 展开或收起一个分支页面。 */
    fun toggleExpanded(pageId: String) {
        expandedPageIds =
            if (pageId in expandedPageIds) {
                expandedPageIds - pageId
            } else {
                expandedPageIds + pageId
            }
        publish()
    }

    /** 打开侧栏并定位到当前页面。 */
    fun openDrawer() {
        drawerOpen = true
        drawerFocusRowId = focusRowId()
        drawerFocusToken += 1
        publish()
    }

    /** 打开或关闭侧栏。 */
    fun toggleDrawer() {
        if (drawerOpen) {
            closeDrawer()
        } else {
            openDrawer()
        }
    }

    /** 关闭侧栏。 */
    fun closeDrawer() {
        drawerOpen = false
        publish()
    }

    /** 高级字段开关；只影响当前图形域的表单渲染与本地校验范围。 */
    fun toggleAdvanced() {
        advanced = !advanced
        publish()
    }

    /** 保存当前编辑域。 */
    fun save() {
        val scope: EditScope = currentScope() ?: return
        if (saving) {
            return
        }
        startSubmit(scope = scope, confirmedBaseline = false)
    }

    /** 确认差异后只重提待确认的单元。 */
    fun confirmPendingSave() {
        val scope: EditScope = currentScope() ?: return
        if (saving) {
            return
        }
        startSubmit(scope = scope, confirmedBaseline = true)
    }

    /** 关闭差异确认，保留草稿。 */
    fun dismissPendingSave() {
        routeCommand(EditScopeCommand.DismissPendingSave)
    }

    /** 关闭保存结果提示；失败状态保留。 */
    fun dismissFeedback() {
        routeCommand(EditScopeCommand.DismissFeedback)
    }

    /** 重新读取当前编辑域；停留在概览一级行时刷新只读配置摘要。 */
    fun refresh() {
        val scope: EditScope? = currentScope()
        if (scope == null) {
            if (currentTabId == null) {
                loadOverviewSnapshot(force = true, userRefresh = true)
            }
            return
        }
        if (refreshing || saving) {
            return
        }
        refreshing = true
        publish()
        coroutineScope.launch {
            try {
                scope.refresh()
            } finally {
                refreshing = false
                publish()
            }
        }
    }

    /** 点保存胶囊状态区：定位当前页的修改项，没有修改项时打开侧栏定位到有修改的页面。 */
    fun handleStatusClick() {
        val scope: EditScope = currentScope() ?: return
        val tab: SettingsTab = currentTab() ?: return
        val scopeState: EditScopeUiState = scope.state.value
        if (!scopeState.hasDraft && scopeState.failures.isEmpty()) {
            return
        }
        val dirtyPageIds: Set<String> = scopeState.dirtyPageIds
        val otherDirtyPage: String? = dirtyPageIds.firstOrNull { pageId -> pageId != selectedPageId }
        if (selectedPageId != null && selectedPageId in dirtyPageIds && otherDirtyPage == null) {
            focusBlockId = null
            focusFieldToken += 1
            publish()
            return
        }
        val targetPageId: String? = otherDirtyPage ?: selectedPageId ?: dirtyPageIds.firstOrNull()
        if (targetPageId != null) {
            expandedPageIds = expandedPageIds + tab.tree.ancestorIds(targetPageId)
            drawerFocusRowId = pageRowId(tabId = tab.id, pageId = targetPageId)
        } else {
            drawerFocusRowId = focusRowId()
        }
        drawerOpen = true
        drawerFocusToken += 1
        publish()
    }

    /** 离开页面；有未保存修改时先确认。 */
    fun requestExit(action: () -> Unit) {
        guard.request(dirty = currentScopeHasDraft(), blocked = saving) {
            deactivateAllScopes()
            action()
        }
        publish()
    }

    /** 确认放弃修改并执行待执行动作。 */
    fun confirmLoss() {
        guard.confirm()
        publish()
    }

    /** 取消本次操作，保留修改。 */
    fun cancelLoss() {
        guard.cancel()
        publish()
    }

    /** 应用进入后台时按未保存状态弹确认；确认后执行返回动作并离开设置页。 */
    fun requestBackgroundLossCheck(onExit: () -> Unit) {
        if (saving || guard.awaitingConfirmation) {
            return
        }
        if (!currentScopeHasDraft()) {
            return
        }
        guard.request(dirty = true, blocked = false) {
            deactivateAllScopes()
            onExit()
        }
        publish()
    }

    /** 字段值变化。 */
    fun updateField(
        path: FieldPath,
        value: JsonElement,
    ) {
        routeCommand(EditScopeCommand.UpdateField(path = path, value = value))
    }

    /** 源文件文本变化。 */
    fun updateSourceText(text: String) {
        routeCommand(EditScopeCommand.ReplaceText(text = text))
    }

    /** 共享组：切换类别。 */
    fun selectSharedKind(kind: SharedGroupKind) {
        routeCommand(EditScopeCommand.SelectSharedKind(kind = kind))
    }

    /** 共享组：搜索候选聊天。 */
    fun updateSharedSearch(text: String) {
        routeCommand(EditScopeCommand.SearchSharedChats(text = text))
    }

    /** 共享组：打开添加聊天。 */
    fun openAddTarget(groupIndex: Int) {
        routeCommand(EditScopeCommand.OpenAddTarget(groupIndex = groupIndex))
    }

    /** 共享组：关闭添加聊天。 */
    fun closeAddTarget() {
        routeCommand(EditScopeCommand.CloseAddTarget)
    }

    /** 共享组：加入一个聊天。 */
    fun addTarget(option: ChatTargetOption) {
        routeCommand(EditScopeCommand.AddTarget(option = option))
    }

    /** 共享组：移除一个聊天。 */
    fun removeTarget(
        groupIndex: Int,
        targetKey: String,
    ) {
        routeCommand(EditScopeCommand.RemoveTarget(groupIndex = groupIndex, targetKey = targetKey))
    }

    /** 共享组：新增分组。 */
    fun addGroup() {
        routeCommand(EditScopeCommand.AddGroup)
    }

    /** 共享组：删除分组。 */
    fun removeGroup(index: Int) {
        routeCommand(EditScopeCommand.RemoveGroup(index = index))
    }

    /** 释放全部编辑域。 */
    fun dispose() {
        disposed = true
        deactivateAllScopes()
        scopes.values.forEach { scope -> scope.dispose() }
        scopes.clear()
        guard.clear()
    }

    private fun requestSwitch(
        tabId: String,
        pageId: String? = null,
        afterActivate: EditScopeCommand? = null,
        targetBlockId: String? = null,
    ) {
        if (tabId == currentTabId) {
            return
        }
        val tab: SettingsTab = catalog.tab(tabId) ?: return
        guard.request(dirty = currentScopeHasDraft(), blocked = saving) {
            performSwitch(
                tabId = tab.id,
                pageId = pageId,
                afterActivate = afterActivate,
                targetBlockId = targetBlockId,
            )
        }
        publish()
    }

    private fun performOverviewSwitch() {
        currentScope()?.deactivate()
        currentGroupId = null
        currentTabId = null
        selectedPageId = null
        expandedTabId = null
        expandedPageIds = emptySet()
        focusBlockId = null
        drawerOpen = false
        publish()
        ensureOverviewSnapshot()
    }

    private fun performSwitch(
        tabId: String,
        pageId: String? = null,
        afterActivate: EditScopeCommand? = null,
        targetBlockId: String? = null,
    ) {
        val tab: SettingsTab = catalog.tab(tabId) ?: return
        currentScope()?.deactivate()
        val group = catalog.groupOfTab(tab.id)
        currentGroupId = group?.id
        expandedGroupId = group?.id
        currentTabId = tab.id
        expandedTabId = tab.id
        drawerOpen = false
        selectedPageId = null
        expandedPageIds = emptySet()
        focusBlockId = null
        val scope: EditScope = scopeOf(tab)
        val remembered: String? = pageId ?: selectedPageByTab[tab.id]
        val target = remembered?.let { id -> tab.tree.page(id) }?.takeIf { page -> page.children.isEmpty() } ?: tab.tree.firstEditablePage()
        publish()
        coroutineScope.launch {
            scope.activate()
            if (disposed || currentTabId != tab.id) {
                return@launch
            }
            if (target != null) {
                selectedPageId = target.id
                selectedPageByTab[tab.id] = target.id
                expandedPageIds = tab.tree.ancestorIds(target.id)
                scope.handle(EditScopeCommand.ShowPage(target.id))
            }
            if (afterActivate != null && scope.state.value.load is ContentState.Content) {
                scope.handle(afterActivate)
            }
            if (targetBlockId != null && scope.state.value.load is ContentState.Content) {
                focusBlockId = targetBlockId
                focusFieldToken += 1
            }
            publish()
        }
    }

    private fun startSubmit(
        scope: EditScope,
        confirmedBaseline: Boolean,
    ) {
        saving = true
        publish()
        coroutineScope.launch {
            try {
                val outcome: ScopeSubmitOutcome = scope.submit(includeAdvancedErrors = advanced, confirmedBaseline = confirmedBaseline)
                if (!outcome.validationFailed && !outcome.awaitingConfirmation) {
                    snapshotDirty = true
                }
                applyJump(scope = scope, outcome = outcome)
            } finally {
                saving = false
                val queued: (() -> Unit)? = guard.onSubmitFinished()
                publish()
                queued?.invoke()
                publish()
            }
        }
    }

    /** 提交结束后只应用一次跳转：第一个失败单元的主页面与其中一个修改项。 */
    private fun applyJump(
        scope: EditScope,
        outcome: ScopeSubmitOutcome,
    ) {
        if (scope !== currentScope()) {
            return
        }
        val jump = outcome.jump ?: return
        val tab: SettingsTab = currentTab() ?: return
        if (tab.tree.page(jump.pageId) == null) {
            return
        }
        selectedPageId = jump.pageId
        selectedPageByTab[tab.id] = jump.pageId
        expandedPageIds = expandedPageIds + tab.tree.ancestorIds(jump.pageId)
        expandedTabId = tab.id
        if (jump.field != null) {
            focusBlockId = null
            focusFieldToken += 1
        }
    }

    private fun routeCommand(command: EditScopeCommand) {
        val scope: EditScope = currentScope() ?: return
        scope.handle(command)
        publish()
    }

    /** 丢弃当前域草稿后重新加载，留在同一页签与页面。 */
    private fun currentScope(): EditScope? = currentTabId?.let { tabId -> scopes[tabId] }

    private fun currentTab(): SettingsTab? = catalog.tab(currentTabId ?: return null)

    private fun currentScopeHasDraft(): Boolean {
        val state: EditScopeUiState = currentScope()?.state?.value ?: return false
        return state.hasDraft || state.pendingBaseline.isNotEmpty()
    }

    private fun scopeOf(tab: SettingsTab): EditScope = scopes.getOrPut(tab.id) { createScope(tab) }

    private fun createScope(tab: SettingsTab): EditScope {
        val schema: ConfigSchemaDto = schema ?: error("目录尚未生成，不能创建编辑域")
        val scopeKind: EditScopeKind = tab.scopeKind
        val spec =
            EditScopeSpec(
                id = EditScopeId(tab.id),
                kind = scopeKind,
                tree = tab.tree,
                sections = tab.tree.sectionOrder().toSet(),
                writeScopes = tab.writeScopes,
            )
        return when (scopeKind) {
            EditScopeKind.Graphical -> {
                GraphicalEditScope(spec = spec, schema = schema, repository = repository)
            }

            EditScopeKind.Source -> {
                SourceEditScope(spec = spec, repository = repository)
            }

            EditScopeKind.SharedGroups -> {
                SharedGroupsEditScope(spec = spec, repository = repository)
            }

            EditScopeKind.Composed -> {
                ComposedEditScope(
                    spec = spec,
                    schema = schema,
                    repository = repository,
                    page = ComposedPages.ofTab(tab.id),
                )
            }
        }
    }

    private fun deactivateAllScopes() {
        scopes.values.forEach { scope -> scope.deactivate() }
    }

    private fun focusRowId(): String? {
        if (currentTabId == null) {
            return overviewRowId()
        }
        val groupId: String = currentGroupId ?: return null
        if (expandedGroupId != groupId) {
            return groupRowId(groupId)
        }
        val tab: SettingsTab = currentTab() ?: return groupRowId(groupId)
        val group: SettingsGroup? = catalog.groupOfTab(tab.id)
        if (group?.hidesTabRow() == true) {
            val pageId: String? = selectedPageId
            return if (pageId != null) pageRowId(tabId = tab.id, pageId = pageId) else groupRowId(groupId)
        }
        val pageId: String? = selectedPageId
        if (tab.hasPageRows() && expandedTabId == tab.id && pageId != null) {
            return pageRowId(tabId = tab.id, pageId = pageId)
        }
        return tabRowId(tabId = tab.id)
    }

    private fun breadcrumbOf(tab: SettingsTab?): List<SettingsLabel> {
        if (tab == null) {
            return listOf(SettingsLabel.Fixed(FixedLabel.Overview))
        }
        val labels: MutableList<SettingsLabel> = mutableListOf()
        val group: SettingsGroup? = catalog.groupOfTab(tab.id)
        val tabRowVisible: Boolean = group != null && (group.tabs.size > 1 || tab.singlePage)
        if (tabRowVisible) {
            labels += SettingsLabel.Fixed(tab.label)
        }
        val pageId: String? = selectedPageId
        if (pageId != null && !tab.singlePage) {
            tab.tree.pathTo(pageId).map { page -> page.label }.filter { label -> label.isNotBlank() }.forEach { label ->
                labels += SettingsLabel.Schema(label)
            }
        }
        return labels
    }

    private fun resolveEditablePageId(
        tab: SettingsTab,
        pageId: String?,
    ): String? {
        if (pageId != null) {
            val page: DisplayPage? = tab.tree.page(pageId)
            if (page != null) {
                if (page.kind != DisplayPageKind.Branch && (page.writeScopes.isNotEmpty() || page.kind == DisplayPageKind.SpecialPage)) {
                    return page.id
                }
                val child: DisplayPage? =
                    page.depthFirst().firstOrNull { candidate ->
                        candidate.kind != DisplayPageKind.Branch &&
                            (candidate.writeScopes.isNotEmpty() || candidate.kind == DisplayPageKind.SpecialPage)
                    }
                if (child != null) {
                    return child.id
                }
            }
        }
        return tab.tree.firstEditablePage()?.id
    }

    private fun ensureOverviewSnapshot() {
        if (!snapshotDirty && overviewSnapshot.loadState == OverviewSnapshotState.Ready) {
            return
        }
        loadOverviewSnapshot(force = false, userRefresh = false)
    }

    private fun loadOverviewSnapshot(
        force: Boolean,
        userRefresh: Boolean,
    ) {
        if (snapshotLoading && !force) {
            return
        }
        if (userRefresh && (refreshing || snapshotRefreshing || saving)) {
            return
        }
        val generation: Long = ++snapshotGeneration
        snapshotLoading = true
        if (overviewSnapshot.loadState != OverviewSnapshotState.Ready || snapshotDirty) {
            overviewSnapshot = overviewSnapshot.copy(loadState = OverviewSnapshotState.Loading)
        }
        if (userRefresh) {
            snapshotRefreshing = true
        }
        publish()
        coroutineScope.launch {
            try {
                val result: ApiResult<BotConfigDto> = repository.botConfig()
                if (disposed || generation != snapshotGeneration) {
                    return@launch
                }
                when (result) {
                    is ApiResult.Success -> {
                        overviewSnapshot = extractOverviewSnapshot(result.value.config)
                        snapshotDirty = false
                    }

                    is ApiResult.Failure -> {
                        overviewSnapshot =
                            if (overviewSnapshot.loadState == OverviewSnapshotState.Ready && !snapshotDirty) {
                                overviewSnapshot
                            } else {
                                OverviewSnapshot(loadState = OverviewSnapshotState.Unavailable)
                            }
                    }
                }
            } finally {
                if (generation == snapshotGeneration) {
                    snapshotLoading = false
                    if (userRefresh) {
                        snapshotRefreshing = false
                    }
                    if (!disposed) {
                        publish()
                    }
                }
            }
        }
    }

    private fun buildOverview(): OverviewContent {
        val common: SettingsGroup = catalog.group(COMMON_GROUP_ID) ?: return OverviewContent(emptyList(), emptyList())
        val tabs: List<OverviewTabRow> = common.tabs.map { tab -> buildOverviewTab(tab) }
        val configuredTabs: List<SettingsTab> = common.tabs.filterNot { tab -> tab.scopeKind == EditScopeKind.SharedGroups }
        val preferredTabBySection: Map<String, String> =
            buildMap {
                configuredTabs
                    .sortedBy { tab -> tab.sections.size }
                    .forEach { tab ->
                        tab.sections.forEach { section -> putIfAbsent(section, tab.id) }
                    }
            }
        val sections: List<OverviewSectionRow> =
            configuredTabs.flatMap { tab ->
                buildOverviewSections(tab).filter { row -> preferredTabBySection[row.section] == tab.id }
            }
        return OverviewContent(
            tabs = tabs,
            sections = sections,
            snapshot = overviewSnapshot,
            allSectionsTarget = shortcutTargetOf(ALL_SECTIONS_TAB_ID),
            sourceTarget = shortcutTargetOf(SOURCE_TAB_ID),
        )
    }

    private fun buildOverviewTab(tab: SettingsTab): OverviewTabRow {
        val cachedScope: EditScope? = scopes[tab.id]
        val cachedState: EditScopeUiState? = cachedScope?.state?.value
        val status: ScopeStatus =
            when {
                cachedScope == null -> ScopeStatus.NotOpened
                cachedState?.failures?.isNotEmpty() == true -> ScopeStatus.Failed
                cachedState?.hasDraft == true -> ScopeStatus.Unsaved
                else -> ScopeStatus.Synced
            }
        val editablePages: List<DisplayPage> = tab.tree.allPages().filter { page -> page.kind != DisplayPageKind.Branch }
        val primarySection: String? = tab.sections.firstOrNull()
        val shortcuts: List<OverviewPageShortcut> =
            if (tab.scopeKind == EditScopeKind.SharedGroups) {
                val targetId: String = tab.tree.firstEditablePage()?.id ?: SHARED_GROUPS_PAGE_ID
                SharedGroupKind.entries.map { kind ->
                    OverviewPageShortcut(
                        tabId = tab.id,
                        pageId = targetId,
                        label = "",
                        sharedKind = kind,
                    )
                }
            } else {
                editablePages.map { page ->
                    OverviewPageShortcut(
                        tabId = tab.id,
                        pageId = page.id,
                        label = page.label,
                        fieldCount = page.fields.size,
                    )
                }
            }
        return OverviewTabRow(
            tabId = tab.id,
            label = tab.label,
            sectionCount = tab.sections.size,
            pageCount = editablePages.size,
            status = status,
            targetPageId = tab.tree.firstEditablePage()?.id,
            fieldCount = editablePages.sumOf { page -> page.fields.size },
            primarySection = primarySection,
            description = classDocSummary(section = primarySection),
            pages = shortcuts,
        )
    }

    private fun buildOverviewSections(tab: SettingsTab): List<OverviewSectionRow> {
        val editablePages: List<DisplayPage> = tab.tree.allPages().filter { page -> page.kind != DisplayPageKind.Branch }
        return tab.tree.sectionOrder().map { section ->
            val fieldCount: Int =
                editablePages
                    .filter { page -> page.writeScopes.any { scope -> scope.section == section } }
                    .sumOf { page -> page.fields.size }
            OverviewSectionRow(
                section = section,
                label = tab.sectionLabels[section].orEmpty(),
                tabId = tab.id,
                targetPageId = tab.tree.primaryPageOf(section)?.id ?: tab.tree.firstEditablePage()?.id,
                fieldCount = fieldCount,
                description = classDocSummary(section = section),
            )
        }
    }

    private fun shortcutTargetOf(tabId: String): OverviewShortcutTarget? {
        val tab: SettingsTab = catalog.tab(tabId) ?: return null
        return OverviewShortcutTarget(
            tabId = tab.id,
            pageId = tab.tree.firstEditablePage()?.id,
            sectionCount = tab.sections.size,
            pageCount = tab.tree.allPages().count { page -> page.kind != DisplayPageKind.Branch },
        )
    }

    private fun classDocSummary(section: String?): String =
        section
            ?.let { key -> schema?.nested?.get(key)?.classDoc }
            ?.trim()
            ?.trimEnd('。', '.', '；', ';')
            .orEmpty()

    private fun publish() {
        val scope: EditScope? = currentScope()
        val scopeState: EditScopeUiState? = scope?.state?.value
        val tab: SettingsTab? = currentTab()
        val editorContext: FormEditorContext =
            FormEditorContextBuilder()
                .put(PlatformOptionsKey, scopeState?.platformOptions.orEmpty())
                .build()
        val nav =
            NavigationState(
                currentGroupId = currentGroupId,
                currentTabId = currentTabId,
                selectedPageId = selectedPageId,
                expandedGroupId = expandedGroupId,
                expandedTabId = expandedTabId,
                expandedPageIds = expandedPageIds,
            )
        val badges =
            NavigationBadges(
                dirtyTabId = currentTabId?.takeIf { scopeState != null && (scopeState.hasDraft || scopeState.failures.isNotEmpty()) },
                failedTabId = currentTabId?.takeIf { scopeState?.failures?.isNotEmpty() == true },
                dirtyPageIds = scopeState?.dirtyPageIds.orEmpty(),
                failedPageIds = scopeState?.failedPageIds.orEmpty(),
            )
        mutableState.value =
            BotSettingsUiState(
                content = content,
                currentGroupId = currentGroupId,
                currentTabId = currentTabId,
                expandedGroupId = expandedGroupId,
                expandedTabId = expandedTabId,
                selectedPageId = selectedPageId,
                selectedPage = selectedPageId?.let { pageId -> currentTab()?.tree?.page(pageId) },
                expandedPageIds = expandedPageIds,
                overviewRow = buildOverviewRow(nav = nav),
                navGroups = navTree(catalog = catalog, nav = nav, badges = badges),
                breadcrumb = breadcrumbOf(tab = tab),
                drawerOpen = drawerOpen,
                drawerFocusRowId = drawerFocusRowId,
                drawerFocusToken = drawerFocusToken,
                advanced = advanced,
                scope = if (scope != null && scopeState != null) scopeView(scope = scope, state = scopeState) else null,
                overview = if (currentTabId == null && content is ContentState.Content) buildOverview() else null,
                confirmLoss = guard.awaitingConfirmation,
                confirmLossTarget = tab?.label?.takeIf { guard.awaitingConfirmation },
                refreshing = refreshing || snapshotRefreshing || scopeState?.refreshing == true,
                focusFieldToken = focusFieldToken,
                focusBlockId = focusBlockId,
                editorContext = editorContext,
            )
    }

    private fun scopeView(
        scope: EditScope,
        state: EditScopeUiState,
    ): ScopeView =
        ScopeView(
            kind = scope.kind,
            load = state.load,
            content = state.content,
            dirtyPageIds = state.dirtyPageIds,
            failedPageIds = state.failedPageIds,
            failures = state.failures,
            pendingBaseline = state.pendingBaseline,
            capsule = state.capsule,
            hasDraft = state.hasDraft,
            validationFailed = state.validationFailed,
        )
}
