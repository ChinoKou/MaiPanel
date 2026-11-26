package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.ui.state.ContentState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 编辑域的公共状态层（docs/ARCHITECTURE.md §11.8）。
 *
 * 负责状态发布、脏页面与失败页面的派生、待确认基线与胶囊优先级的计算。实现只提交语义操作，
 * 不直接写状态流。
 */
internal class EditScopeCore(
    val spec: EditScopeSpec,
) {
    private val mutableState: MutableStateFlow<EditScopeUiState> = MutableStateFlow(EditScopeUiState())

    /** 本域唯一的状态出口。 */
    val state: StateFlow<EditScopeUiState> = mutableState.asStateFlow()

    /** 当前状态快照。 */
    val current: EditScopeUiState
        get() = mutableState.value

    private var submitting: Boolean = false
    private var saved: Boolean = false

    /** 回到进入本域之前的状态：草稿、失败与待确认差异全部为空。 */
    fun reset() {
        submitting = false
        saved = false
        mutableState.value = EditScopeUiState()
    }

    /** 开始读取基线。 */
    fun beginLoad() {
        update { state -> state.copy(load = ContentState.Loading, content = EditScopeContent.None) }
    }

    /** 读取基线失败。 */
    fun failLoad(error: ApiError) {
        update { state -> state.copy(load = ContentState.Failed(error)) }
    }

    /** 读取基线成功，装配页面内容。 */
    fun loaded(content: EditScopeContent) {
        update { state -> state.copy(load = ContentState.Content(Unit), content = content) }
    }

    /** 发布平台列表；只读字段，不使用草稿也不触发脏状态。 */
    fun platformOptions(options: List<String>) {
        update { state -> state.copy(platformOptions = options) }
    }

    /** 只更新当前页面内容。 */
    fun content(content: EditScopeContent) {
        update { state -> state.copy(content = content) }
    }

    /** 发布草稿派生结果；[dirtyPageIds] 与 [hasDraft] 由实现按本域的草稿计算。 */
    fun publishDraft(
        dirtyPageIds: Set<String>,
        hasDraft: Boolean,
    ) {
        if (hasDraft) {
            saved = false
        }
        update { state -> state.copy(dirtyPageIds = dirtyPageIds, hasDraft = hasDraft) }
    }

    /** 开始一次串行提交：清空上一轮的失败与待确认差异。 */
    fun beginSubmit() {
        submitting = true
        saved = false
        update { state ->
            state.copy(
                failures = emptyList(),
                failedPageIds = emptySet(),
                pendingBaseline = emptyList(),
                validationFailed = false,
            )
        }
    }

    /** 提交结束：记录本轮失败、待确认基线与失败页面，并按结果更新胶囊。 */
    fun finishSubmit(
        failures: List<ScopeFailure>,
        pendingBaseline: List<BaselineChange>,
        validationFailed: Boolean,
        failedPageIds: Set<String>,
        savedSuccessfully: Boolean,
    ) {
        submitting = false
        saved = savedSuccessfully
        update { state ->
            state.copy(
                failures = failures,
                pendingBaseline = pendingBaseline,
                failedPageIds = failedPageIds,
                validationFailed = validationFailed,
            )
        }
    }

    /** 清除失败与失败页面；页内放弃修改时使用。 */
    fun clearFailures() {
        update { state -> state.copy(failures = emptyList(), failedPageIds = emptySet()) }
    }

    /** 清除待确认基线。 */
    fun clearPendingBaseline() {
        update { state -> state.copy(pendingBaseline = emptyList()) }
    }

    /** 移除一个提交单元的待确认基线。 */
    fun removePendingBaseline(unitId: String) {
        update { state -> state.copy(pendingBaseline = state.pendingBaseline.filterNot { change -> change.unitId == unitId }) }
    }

    /** 关闭保存成功提示；失败状态保留到下次保存成功或放弃修改。 */
    fun dismissSavedFeedback() {
        saved = false
        update { state -> state }
    }

    /** 刷新进行中标记。 */
    fun setRefreshing(refreshing: Boolean) {
        update { state -> state.copy(refreshing = refreshing) }
    }

    /** 各分区修改路径投影出的脏页面。 */
    fun dirtyPageIds(modifiedPathsBySection: Map<String, List<FieldPath>>): Set<String> =
        spec.pathIndex.dirtyPageIds(modifiedPathsBySection)

    /** 失败且自身有修改的页面：写出范围命中失败分区，且页面在脏集合里。 */
    fun failedPageIds(
        failures: List<ScopeFailure>,
        dirtyPageIds: Set<String>,
    ): Set<String> {
        val failedSections: Set<String> = failures.flatMap { failure -> failure.sections }.toSet()
        return spec.tree
            .allPages()
            .filter { page ->
                page.writeScopes.any { scope -> scope.section in failedSections } && page.id in dirtyPageIds
            }.map { page -> page.id }
            .toSet()
    }

    /** 第一个失败单元的主页面，以及该页写范围内的一个修改项。 */
    fun jumpOf(
        failure: ScopeFailure,
        modifiedPathsOf: (String) -> List<FieldPath>,
    ): ScopeJump? {
        val section: String =
            spec.tree.sectionOrder().firstOrNull { name -> name in failure.sections }
                ?: failure.sections.firstOrNull()
                ?: return null
        val page =
            spec.tree.primaryPageOf(section)
                ?: spec.tree.firstEditablePage()
                ?: return null
        val field: FieldPath? = spec.pathIndex.modifiedPathsOn(page, modifiedPathsOf(section)).firstOrNull()
        return ScopeJump(pageId = page.id, field = field)
    }

    private fun update(
        refreshCapsule: Boolean = true,
        transform: (EditScopeUiState) -> EditScopeUiState,
    ) {
        mutableState.update { current ->
            val next: EditScopeUiState = transform(current)
            if (refreshCapsule) next.copy(capsule = capsuleOf(next)) else next
        }
    }

    private fun capsuleOf(state: EditScopeUiState): CapsuleState =
        when {
            state.failures.isNotEmpty() -> CapsuleState.Failed(state.failures.first().error)
            submitting -> CapsuleState.Submitting
            state.hasDraft -> CapsuleState.Unsaved
            saved -> CapsuleState.Saved
            else -> CapsuleState.Synced
        }
}
