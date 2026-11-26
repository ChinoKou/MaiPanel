package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ConfigRepository
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_PAGE_ID
import kotlinx.coroutines.flow.StateFlow

/**
 * 源文件编辑域（docs/ARCHITECTURE.md §11.8）。
 *
 * 读取原文、保存前显示整份差异与风险确认；服务端 TOML 或整树校验失败时保留本地文本并显示服务端
 * 消息，不自行解析 TOML。这是删除配置键的唯一通道。
 */
internal class SourceEditScope(
    override val spec: EditScopeSpec,
    private val repository: ConfigRepository,
) : EditScope {
    private val core: EditScopeCore = EditScopeCore(spec)
    private var text: String = ""
    private var baseline: String = ""
    private var pendingDiff: RawDiffUi? = null

    override val id: EditScopeId
        get() = spec.id

    override val kind: EditScopeKind = EditScopeKind.Source

    override val state: StateFlow<EditScopeUiState>
        get() = core.state

    private val pageId: String
        get() = spec.tree.firstEditablePage()?.id ?: SOURCE_PAGE_ID

    private val submitter: ScopeSubmitter =
        ScopeSubmitter(
            core = core,
            failedPageIdsOf = { failures, dirtyPageIds ->
                if (failures.isNotEmpty() && pageId in dirtyPageIds) setOf(pageId) else emptySet()
            },
            jumpOf = { _ -> ScopeJump(pageId = pageId) },
        )

    override suspend fun activate() {
        core.beginLoad()
        text = ""
        baseline = ""
        pendingDiff = null
        when (val result = repository.botRaw()) {
            is ApiResult.Failure -> {
                core.failLoad(result.error)
            }

            is ApiResult.Success -> {
                text = result.value
                baseline = result.value
                core.loaded(EditScopeContent.Source(text = text))
                publishDraft()
            }
        }
    }

    override fun deactivate() {
        text = ""
        baseline = ""
        pendingDiff = null
        core.reset()
    }

    override fun discard() {
        text = baseline
        pendingDiff = null
        core.clearFailures()
        core.clearPendingBaseline()
        core.content(EditScopeContent.Source(text = text))
        publishDraft()
    }

    override suspend fun refresh() {
        core.setRefreshing(true)
        try {
            when (val result = repository.botRaw()) {
                is ApiResult.Failure -> {
                    core.failLoad(result.error)
                }

                is ApiResult.Success -> {
                    val serverText: String = result.value
                    baseline = serverText
                    if (!isDirty()) {
                        text = serverText
                    }
                    pendingDiff = null
                    core.loaded(EditScopeContent.Source(text = text))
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
        if (!isDirty()) {
            return ScopeSubmitOutcome()
        }
        if (!confirmedBaseline) {
            pendingDiff = diffOf(baseline = baseline, text = text)
            core.content(EditScopeContent.Source(text = text, diff = pendingDiff))
            return ScopeSubmitOutcome(awaitingConfirmation = pendingDiff != null)
        }
        val unit: SubmitUnit =
            submitUnit(
                id = SOURCE_UNIT_ID,
                sections = emptySet(),
                order = 0,
                write = {
                    when (val result: ApiResult<Unit> = repository.saveBotRaw(text)) {
                        is ApiResult.Failure -> {
                            WriteOutcome.Failure(result.error)
                        }

                        is ApiResult.Success -> {
                            baseline = text
                            pendingDiff = null
                            core.content(EditScopeContent.Source(text = text))
                            WriteOutcome.Success
                        }
                    }
                },
            )
        val outcome: ScopeSubmitOutcome = submitter.submit(units = listOf(unit), confirmedBaseline = true)
        publishDraft()
        return outcome
    }

    override fun handle(command: EditScopeCommand) {
        when (command) {
            is EditScopeCommand.ReplaceText -> {
                text = command.text
                core.content(EditScopeContent.Source(text = text, diff = pendingDiff))
                publishDraft()
            }

            is EditScopeCommand.ShowPage -> {
                core.content(EditScopeContent.Source(text = text, diff = pendingDiff))
            }

            EditScopeCommand.DismissPendingSave -> {
                pendingDiff = null
                core.content(EditScopeContent.Source(text = text))
            }

            EditScopeCommand.DismissFeedback -> {
                core.dismissSavedFeedback()
            }

            else -> {
                throw IllegalArgumentException("源文件编辑域不接受该命令：$command")
            }
        }
    }

    override fun dispose() {
        deactivate()
    }

    private fun isDirty(): Boolean = text != baseline

    private fun publishDraft() {
        val dirty: Boolean = isDirty()
        core.publishDraft(dirtyPageIds = if (dirty) setOf(pageId) else emptySet(), hasDraft = dirty)
    }

    private companion object {
        private const val SOURCE_UNIT_ID: String = "source"
    }
}

/**
 * 生成整份文本的差异摘要。
 *
 * 公共前缀与后缀之外的区域是变化区块；区块内的每一行按删除与新增列出，最多保留 [MAX_DIFF_LINES] 行。
 * 文本没有变化时返回空摘要。
 */
internal fun diffOf(
    baseline: String,
    text: String,
): RawDiffUi? {
    if (baseline == text) {
        return null
    }
    val oldLines: List<String> = baseline.split('\n')
    val newLines: List<String> = text.split('\n')
    var prefix: Int = 0
    while (prefix < oldLines.size && prefix < newLines.size && oldLines[prefix] == newLines[prefix]) {
        prefix += 1
    }
    var suffix: Int = 0
    while (suffix < oldLines.size - prefix &&
        suffix < newLines.size - prefix &&
        oldLines[oldLines.size - 1 - suffix] == newLines[newLines.size - 1 - suffix]
    ) {
        suffix += 1
    }
    val removed: List<String> = oldLines.subList(prefix, oldLines.size - suffix)
    val added: List<String> = newLines.subList(prefix, newLines.size - suffix)
    val lines: List<String> =
        buildList {
            removed.forEach { line -> add("-$line") }
            added.forEach { line -> add("+$line") }
        }.take(MAX_DIFF_LINES)
    return RawDiffUi(addedLines = added.size, removedLines = removed.size, lines = lines)
}

private const val MAX_DIFF_LINES: Int = 200
