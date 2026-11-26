package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ConfigRepository
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sectionObjectOrEmpty
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.platformOptionsOf
import kotlinx.coroutines.flow.StateFlow

/**
 * 图形编辑域（docs/ARCHITECTURE.md §11.8）。
 *
 * 每个分区一份 [SectionDraft]；激活时读取一次主配置铺满本域全部分区。页面树来自静态目录，
 * 修改路径经 `PathIndex` 投影成脏页面。按页面树的分区顺序串行提交有修改的分区。
 */
internal class GraphicalEditScope(
    override val spec: EditScopeSpec,
    private val schema: ConfigSchemaDto,
    private val repository: ConfigRepository,
) : EditScope {
    private val core: EditScopeCore = EditScopeCore(spec)
    private val drafts: MutableMap<String, SectionDraft> = linkedMapOf()
    private var currentSection: String? = null

    override val id: EditScopeId
        get() = spec.id

    override val kind: EditScopeKind = EditScopeKind.Graphical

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
        spec.sections.forEach { section ->
            drafts[section] =
                SectionDraft(
                    section = section,
                    schema = schema,
                    initialSection = config.sectionObjectOrEmpty(section),
                    onChanged = { onDraftChanged(section) },
                )
        }
        currentSection = spec.tree.firstEditablePage()?.primarySection
        core.platformOptions(platformOptionsOf(config))
        core.loaded(graphicalContent())
        publishDraft()
    }

    override fun deactivate() {
        drafts.clear()
        currentSection = null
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
                    core.loaded(graphicalContent())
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
        val sectionOrder: List<String> = spec.tree.sectionOrder()
        val candidates: List<SectionSubmitUnit> =
            drafts.values.map { draft ->
                SectionSubmitUnit(
                    draft = draft,
                    repository = repository,
                    includeAdvancedErrors = includeAdvancedErrors,
                    order = sectionOrder.indexOf(draft.section).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE,
                )
            }
        val units: List<SubmitUnit> =
            if (confirmedBaseline) {
                candidates.filter { unit -> unit.id == currentSection }
            } else {
                candidates.filter { unit -> unit.dirty }
            }
        val outcome: ScopeSubmitOutcome = submitter.submit(units = units, confirmedBaseline = confirmedBaseline)
        publishDraft()
        publishContent()
        return outcome
    }

    override fun handle(command: EditScopeCommand) {
        when (command) {
            is EditScopeCommand.ShowPage -> {
                currentSection = spec.tree.page(command.pageId)?.primarySection
                publishContent()
            }

            is EditScopeCommand.UpdateField -> {
                val section: String =
                    command.path.segments.firstOrNull()
                        ?: throw IllegalArgumentException("字段路径没有分区：${command.path}")
                val draft: SectionDraft = drafts[section] ?: throw IllegalArgumentException("图形域没有分区 $section 的草稿")
                draft.updateField(path = command.path, value = command.value)
            }

            EditScopeCommand.DismissPendingSave -> {
                val section: String = currentSection ?: return
                drafts[section]?.clearPendingDiff()
                core.removePendingBaseline(section)
                publishContent()
            }

            EditScopeCommand.DismissFeedback -> {
                core.dismissSavedFeedback()
            }

            else -> {
                throw IllegalArgumentException("图形编辑域不接受该命令：$command")
            }
        }
    }

    override fun dispose() {
        drafts.clear()
        currentSection = null
        core.reset()
    }

    private fun onDraftChanged(section: String) {
        if (section == currentSection) {
            publishContent()
        }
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
            core.content(graphicalContent())
        }
    }

    private fun graphicalContent(): EditScopeContent.Graphical {
        val section: String = currentSection ?: return EditScopeContent.Graphical()
        val draft: SectionDraft = drafts[section] ?: return EditScopeContent.Graphical()
        return EditScopeContent.Graphical(
            section = section,
            form = draft.formView(),
            pendingDiff = draft.pendingDiff,
        )
    }
}
