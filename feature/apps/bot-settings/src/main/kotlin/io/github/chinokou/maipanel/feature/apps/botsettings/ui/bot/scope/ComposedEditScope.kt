package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ConfigRepository
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sectionObjectOrEmpty
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.platformOptionsOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageSpec
import kotlinx.coroutines.flow.StateFlow

/**
 * 组合编辑域（docs/ARCHITECTURE.md §11.8）。
 *
 * 每个声明分区一份 [SectionDraft]；激活时读取一次主配置。草稿、基线比较、串行提交、失败收集与胶囊
 * 复用 [SectionDraft]、[SectionSubmitUnit]、[ScopeSubmitter] 与 [EditScopeCore]；本类负责路径归属校验、
 * 块状态派生与内容装配。提交单元顺序即页面声明的分区顺序。
 */
internal class ComposedEditScope(
    override val spec: EditScopeSpec,
    private val schema: ConfigSchemaDto,
    private val repository: ConfigRepository,
    private val page: ComposedPageSpec,
) : EditScope {
    private val core: EditScopeCore = EditScopeCore(spec)
    private val drafts: MutableMap<String, SectionDraft> = linkedMapOf()

    override val id: EditScopeId
        get() = spec.id

    override val kind: EditScopeKind = EditScopeKind.Composed

    override val state: StateFlow<EditScopeUiState>
        get() = core.state

    private val submitter: ScopeSubmitter =
        ScopeSubmitter(
            core = core,
            failedPageIdsOf = { failures, dirtyPageIds -> core.failedPageIds(failures, dirtyPageIds) },
            jumpOf = { failure -> core.jumpOf(failure) { section -> drafts[section]?.modifiedPaths().orEmpty() } },
        )

    override suspend fun activate() {
        core.beginLoad()
        val config =
            when (val result = repository.botConfig()) {
                is ApiResult.Failure -> {
                    core.failLoad(result.error)
                    return
                }

                is ApiResult.Success -> {
                    result.value.config
                }
            }
        drafts.clear()
        page.sections.forEach { section ->
            drafts[section] =
                SectionDraft(
                    section = section,
                    schema = schema,
                    initialSection = config.sectionObjectOrEmpty(section),
                    onChanged = ::onDraftChanged,
                )
        }
        core.platformOptions(platformOptionsOf(config))
        core.loaded(composedContent())
        publishDraft()
    }

    override fun deactivate() {
        drafts.clear()
        core.reset()
    }

    override fun discard() {
        drafts.values.forEach { draft -> draft.discard() }
        core.clearFailures()
        core.clearPendingBaseline()
        publishContent()
        publishDraft()
    }

    override suspend fun refresh() {
        core.setRefreshing(true)
        try {
            when (val result = repository.botConfig()) {
                is ApiResult.Failure -> {
                    core.failLoad(result.error)
                }

                is ApiResult.Success -> {
                    drafts.forEach { (section, draft) -> draft.rebase(result.value.config.sectionObjectOrEmpty(section)) }
                    core.platformOptions(platformOptionsOf(result.value.config))
                    core.loaded(composedContent())
                    publishDraft()
                }
            }
        } finally {
            core.setRefreshing(false)
        }
    }

    override suspend fun submit(
        includeAdvancedErrors: Boolean,
        confirmedBaseline: Boolean,
    ): ScopeSubmitOutcome {
        // 本域渲染的全部是规格声明过的字段，其中包含 schema 标记为 advanced 的项；本地校验必须包含
        // 高级字段，避免折叠块里的字段错误被漏掉（docs/ARCHITECTURE.md §11.8 第 3 条）。
        val order: List<String> = spec.tree.sectionOrder()
        val candidates: List<SectionSubmitUnit> =
            order.mapIndexedNotNull { index, section ->
                drafts[section]?.let { draft ->
                    SectionSubmitUnit(
                        draft = draft,
                        repository = repository,
                        includeAdvancedErrors = true,
                        order = index,
                    )
                }
            }
        val units: List<SubmitUnit> = candidates.filter { unit -> unit.dirty }
        val outcome: ScopeSubmitOutcome = submitter.submit(units = units, confirmedBaseline = confirmedBaseline)
        publishDraft()
        publishContent()
        return outcome
    }

    override fun handle(command: EditScopeCommand) {
        when (command) {
            is EditScopeCommand.ShowPage -> {
                publishContent()
            }

            is EditScopeCommand.UpdateField -> {
                updateField(command)
            }

            EditScopeCommand.DismissPendingSave -> {
                drafts.values.forEach { draft -> draft.clearPendingDiff() }
                core.clearPendingBaseline()
                publishContent()
            }

            EditScopeCommand.DismissFeedback -> {
                core.dismissSavedFeedback()
            }

            else -> {
                throw IllegalArgumentException("组合编辑域不接受该命令：$command")
            }
        }
    }

    override fun dispose() {
        deactivate()
    }

    private fun updateField(command: EditScopeCommand.UpdateField) {
        val path: FieldPath = command.path
        if (!page.owns(path)) {
            throw IllegalArgumentException("组合页 ${page.pageId.value} 不接受规格之外的字段：$path")
        }
        val section: String =
            path.segments.firstOrNull()
                ?: throw IllegalArgumentException("字段路径没有分区：$path")
        if (section !in page.sections) {
            throw IllegalArgumentException("组合页 ${page.pageId.value} 没有分区 $section 的草稿")
        }
        val draft: SectionDraft =
            drafts[section] ?: throw IllegalArgumentException("组合页 ${page.pageId.value} 没有分区 $section 的草稿")
        draft.updateField(path = path, value = command.value)
    }

    private fun onDraftChanged() {
        publishContent()
        publishDraft()
    }

    private fun publishDraft() {
        val modifiedBySection: Map<String, List<FieldPath>> = drafts.mapValues { (_, draft) -> draft.modifiedPaths() }
        core.publishDraft(
            dirtyPageIds = core.dirtyPageIds(modifiedBySection),
            hasDraft = modifiedBySection.values.any { paths -> paths.isNotEmpty() },
        )
    }

    private fun publishContent() {
        if (core.current.load is ContentState.Content) {
            core.content(composedContent())
        }
    }

    private fun composedContent(): EditScopeContent.Composed {
        val forms: Map<String, FormViewState> =
            page.sections.mapNotNull { section -> drafts[section]?.let { draft -> section to draft.formView() } }.toMap()
        val modifiedBySection: Map<String, Set<FieldPath>> =
            drafts.mapValues { (_, draft) -> draft.modifiedPaths().toSet() }
        val failedSections: Set<String> =
            core.current.failures
                .flatMap { failure -> failure.sections }
                .toSet()
        val blocks: Map<String, ComposedBlockUi> =
            page.blocks.associate { block ->
                val dirty: Boolean =
                    block.groups.any { group ->
                        val modified: Set<FieldPath> = modifiedBySection[group.section].orEmpty()
                        group.paths.any { path -> path in modified }
                    }
                block.id to
                    ComposedBlockUi(
                        dirty = dirty,
                        failed = dirty && block.sections.any { section -> section in failedSections },
                        invalid = block.paths.any { path -> isInvalid(forms = forms, path = path) },
                    )
            }
        return EditScopeContent.Composed(
            pageId = page.pageId,
            sections =
                page.sections.mapNotNull { section ->
                    forms[section]?.let { form -> ComposedSectionUi(section = section, form = form) }
                },
            blocks = blocks,
            pendingDiff = drafts.values.flatMap { draft -> draft.pendingDiff },
        )
    }

    private fun isInvalid(
        forms: Map<String, FormViewState>,
        path: FieldPath,
    ): Boolean {
        val section: String = path.segments.firstOrNull() ?: return false
        val state = forms[section]?.fieldView(path)?.state ?: return false
        return state.localError != null || state.serverError != null
    }
}
