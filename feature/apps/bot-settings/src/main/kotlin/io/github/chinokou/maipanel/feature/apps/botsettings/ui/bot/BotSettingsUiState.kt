package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.DisplayPage
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.BaselineChange
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.CapsuleState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.ScopeFailure

/**
 * 麦麦设置页面的状态（docs/ARCHITECTURE.md §11.8）。
 *
 * 导航与目录来自协调器；编辑状态来自当前编辑域。概览是组之上的一级行，没有编辑域。
 */
internal data class BotSettingsUiState(
    val content: ContentState<Unit> = ContentState.Loading,
    val currentGroupId: String? = null,
    /** 当前页签；为空表示当前在概览一级行。 */
    val currentTabId: String? = null,
    /** 侧栏手风琴展开的组；与当前编辑域所在的组无关。 */
    val expandedGroupId: String? = null,
    /** 同组内展开页面行的页签；与当前编辑域所在的页签无关。 */
    val expandedTabId: String? = null,
    val selectedPageId: String? = null,
    /** 当前页面；概览与加载中为空。 */
    val selectedPage: DisplayPage? = null,
    val expandedPageIds: Set<String> = emptySet(),
    /** 概览一级行；目录读取完成前为空。 */
    val overviewRow: NavRow? = null,
    val navGroups: List<NavGroupBlock> = emptyList(),
    /** 概览、组文案、页签文案与页面路径文案；全部组省略页签段。 */
    val breadcrumb: List<SettingsLabel> = emptyList(),
    val drawerOpen: Boolean = false,
    val drawerFocusRowId: String? = null,
    val drawerFocusToken: Long = 0L,
    val advanced: Boolean = false,
    /** 当前页签的编辑域视图；概览为空。 */
    val scope: ScopeView? = null,
    /** 概览一级行的内容；编辑页签为空。 */
    val overview: OverviewContent? = null,
    val confirmLoss: Boolean = false,
    /** 放弃确认的域名；界面按它取文案。 */
    val confirmLossTarget: FixedLabel? = null,
    val refreshing: Boolean = false,
    /** 定位并加强高亮修改项的触发信号；单调递增。 */
    val focusFieldToken: Long = 0L,
    /** 组合页跳转到指定区块时的目标块标识；为空时按失败或修改顺序解析。 */
    val focusBlockId: String? = null,
    /** 专用编辑器读取的页面上下文；随当前编辑域的平台列表变化。 */
    val editorContext: FormEditorContext = FormEditorContext.Empty,
)

/** 当前编辑域的状态投影；界面只读这一份。 */
internal data class ScopeView(
    val kind: EditScopeKind,
    val load: ContentState<Unit>,
    val content: EditScopeContent,
    val dirtyPageIds: Set<String>,
    val failedPageIds: Set<String>,
    val failures: List<ScopeFailure>,
    val pendingBaseline: List<BaselineChange>,
    val capsule: CapsuleState,
    val hasDraft: Boolean,
    val validationFailed: Boolean,
) {
    /** 是否在等待差异确认。 */
    val awaitingConfirmation: Boolean
        get() = pendingBaseline.isNotEmpty()
}
