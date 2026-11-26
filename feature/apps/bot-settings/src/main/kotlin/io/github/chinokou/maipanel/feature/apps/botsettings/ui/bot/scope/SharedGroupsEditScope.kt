package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.chat.ChatStreamDto
import io.github.chinokou.maipanel.core.contract.config.BotConfigDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ChatTargetOption
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ConfigRepository
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroup
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupTarget
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.chatTargetOptions
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.encodeSharedGroups
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sectionObjectOrEmpty
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sharedGroupsOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject

/**
 * 共享组编辑域（docs/ARCHITECTURE.md §11.8）。
 *
 * 三类分组各有一份内存草稿与基线；保存时按 Expression、Jargon、Memory 三个提交单元串行写入，
 * 每个单元只带本类别的分组字段。目标聊天来自聊天流接口，只读。
 */
internal class SharedGroupsEditScope(
    override val spec: EditScopeSpec,
    private val repository: ConfigRepository,
) : EditScope {
    private val core: EditScopeCore = EditScopeCore(spec)
    private val baseline: MutableMap<SharedGroupKind, List<SharedGroup>> = emptyKindMap()
    private val draft: MutableMap<SharedGroupKind, List<SharedGroup>> = emptyKindMap()
    private var chats: List<ChatTargetOption> = emptyList()
    private var selectedKind: SharedGroupKind = SharedGroupKind.Expression
    private var search: String = ""
    private var addTargetGroupIndex: Int? = null

    override val id: EditScopeId
        get() = spec.id

    override val kind: EditScopeKind = EditScopeKind.SharedGroups

    override val state: StateFlow<EditScopeUiState>
        get() = core.state

    private val submitter: ScopeSubmitter =
        ScopeSubmitter(
            core = core,
            failedPageIdsOf = { failures, dirtyPageIds -> core.failedPageIds(failures, dirtyPageIds) },
            jumpOf = { _ ->
                spec.tree.firstEditablePage()?.let { page -> ScopeJump(pageId = page.id) }
            },
        )

    override suspend fun activate() {
        core.beginLoad()
        val config: BotConfigDto =
            when (val result = repository.botConfig()) {
                is ApiResult.Failure -> {
                    core.failLoad(result.error)
                    return
                }

                is ApiResult.Success -> {
                    result.value
                }
            }
        val sessions: List<ChatStreamDto> =
            when (val result = repository.chatSessions()) {
                is ApiResult.Failure -> {
                    core.failLoad(result.error)
                    return
                }

                is ApiResult.Success -> {
                    result.value
                }
            }
        chats = chatTargetOptions(sessions)
        SharedGroupKind.entries.forEach { groupKind ->
            baseline[groupKind] = serverGroups(config = config, kind = groupKind)
            draft[groupKind] = baseline[groupKind].orEmpty()
        }
        selectedKind = SharedGroupKind.Expression
        search = ""
        addTargetGroupIndex = null
        core.loaded(sharedContent())
        publishDraft()
    }

    override fun deactivate() {
        SharedGroupKind.entries.forEach { groupKind ->
            baseline[groupKind] = emptyList()
            draft[groupKind] = emptyList()
        }
        chats = emptyList()
        selectedKind = SharedGroupKind.Expression
        search = ""
        addTargetGroupIndex = null
        core.reset()
    }

    override fun discard() {
        SharedGroupKind.entries.forEach { groupKind -> draft[groupKind] = baseline[groupKind].orEmpty() }
        core.clearFailures()
        core.clearPendingBaseline()
        core.content(sharedContent())
        publishDraft()
    }

    override suspend fun refresh() {
        core.setRefreshing(true)
        try {
            val config: BotConfigDto =
                when (val result = repository.botConfig()) {
                    is ApiResult.Failure -> {
                        core.failLoad(result.error)
                        return
                    }

                    is ApiResult.Success -> {
                        result.value
                    }
                }
            val sessions: List<ChatStreamDto> =
                when (val result = repository.chatSessions()) {
                    is ApiResult.Failure -> {
                        core.failLoad(result.error)
                        return
                    }

                    is ApiResult.Success -> {
                        result.value
                    }
                }
            chats = chatTargetOptions(sessions)
            val dirtyKinds: Set<SharedGroupKind> = SharedGroupKind.entries.filter { groupKind -> isDirty(groupKind) }.toSet()
            SharedGroupKind.entries.forEach { groupKind ->
                baseline[groupKind] = serverGroups(config = config, kind = groupKind)
                if (groupKind !in dirtyKinds) {
                    draft[groupKind] = baseline[groupKind].orEmpty()
                }
            }
            core.loaded(sharedContent())
            publishDraft()
        } finally {
            core.setRefreshing(false)
        }
    }

    override suspend fun submit(
        includeAdvancedErrors: Boolean,
        confirmedBaseline: Boolean,
    ): ScopeSubmitOutcome {
        val units: List<SubmitUnit> =
            SharedGroupKind.entries
                .filter { groupKind -> isDirty(groupKind) }
                .map { groupKind -> unitOf(groupKind) }
        val outcome: ScopeSubmitOutcome = submitter.submit(units = units, confirmedBaseline = false)
        core.content(sharedContent())
        publishDraft()
        return outcome
    }

    override fun handle(command: EditScopeCommand) {
        when (command) {
            is EditScopeCommand.ShowPage -> {
                core.content(sharedContent())
            }

            EditScopeCommand.DismissPendingSave -> {
                core.clearPendingBaseline()
                core.content(sharedContent())
            }

            EditScopeCommand.DismissFeedback -> {
                core.dismissSavedFeedback()
            }

            is EditScopeCommand.SelectSharedKind -> {
                selectedKind = command.kind
                search = ""
                addTargetGroupIndex = null
                core.content(sharedContent())
            }

            is EditScopeCommand.SearchSharedChats -> {
                search = command.text
                core.content(sharedContent())
            }

            is EditScopeCommand.OpenAddTarget -> {
                addTargetGroupIndex = command.groupIndex
                search = ""
                core.content(sharedContent())
            }

            EditScopeCommand.CloseAddTarget -> {
                addTargetGroupIndex = null
                search = ""
                core.content(sharedContent())
            }

            is EditScopeCommand.AddTarget -> {
                val groupIndex: Int = addTargetGroupIndex ?: return
                val updated: List<SharedGroup> =
                    currentGroups().map { group ->
                        if (group.index == groupIndex && group.targets.none { target -> target.key == command.option.key }) {
                            group.copy(
                                targets =
                                    group.targets +
                                        SharedGroupTarget(
                                            platform = command.option.platform,
                                            itemId = command.option.targetId,
                                            ruleType = command.option.ruleType,
                                        ),
                            )
                        } else {
                            group
                        }
                    }
                addTargetGroupIndex = null
                search = ""
                updateDraft(updated)
            }

            is EditScopeCommand.RemoveTarget -> {
                val updated: List<SharedGroup> =
                    currentGroups().map { group ->
                        if (group.index == command.groupIndex) {
                            group.copy(targets = group.targets.filterNot { target -> target.key == command.targetKey })
                        } else {
                            group
                        }
                    }
                updateDraft(updated)
            }

            EditScopeCommand.AddGroup -> {
                updateDraft(currentGroups() + SharedGroup(index = currentGroups().size))
            }

            is EditScopeCommand.RemoveGroup -> {
                val remaining: List<SharedGroup> =
                    currentGroups()
                        .filterNot { group -> group.index == command.index }
                        .mapIndexed { newIndex, group -> group.copy(index = newIndex) }
                updateDraft(remaining)
            }

            is EditScopeCommand.UpdateField,
            is EditScopeCommand.ReplaceText,
            -> {
                throw IllegalArgumentException("共享组编辑域不接受该命令：$command")
            }
        }
    }

    override fun dispose() {
        deactivate()
    }

    private fun unitOf(groupKind: SharedGroupKind): SubmitUnit =
        submitUnit(
            id = groupKind.name,
            sections = setOf(groupKind.section),
            order = groupKind.ordinal,
            dirty = isDirty(groupKind),
            write = {
                val body: JsonObject = JsonObject(mapOf(groupKind.field to encodeSharedGroups(draft[groupKind].orEmpty())))
                when (val result: ApiResult<Unit> = repository.updateBotSection(groupKind.section, body)) {
                    is ApiResult.Failure -> {
                        WriteOutcome.Failure(result.error)
                    }

                    is ApiResult.Success -> {
                        baseline[groupKind] = draft[groupKind].orEmpty()
                        WriteOutcome.Success
                    }
                }
            },
        )

    private fun updateDraft(groups: List<SharedGroup>) {
        draft[selectedKind] = groups
        core.content(sharedContent())
        publishDraft()
    }

    private fun publishDraft() {
        val dirtyKinds: List<SharedGroupKind> = SharedGroupKind.entries.filter { groupKind -> isDirty(groupKind) }
        val modifiedBySection: Map<String, List<FieldPath>> =
            dirtyKinds.associate { groupKind ->
                groupKind.section to listOf(FieldPath(listOf(groupKind.section, groupKind.field)))
            }
        core.publishDraft(
            dirtyPageIds = core.dirtyPageIds(modifiedBySection),
            hasDraft = dirtyKinds.isNotEmpty(),
        )
    }

    private fun isDirty(groupKind: SharedGroupKind): Boolean = draft[groupKind].orEmpty() != baseline[groupKind].orEmpty()

    private fun currentGroups(): List<SharedGroup> = draft[selectedKind].orEmpty()

    private fun sharedContent(): EditScopeContent.SharedGroups =
        EditScopeContent.SharedGroups(
            kind = selectedKind,
            groups =
                currentGroups().map { group ->
                    SharedGroupUi(
                        index = group.index,
                        targets =
                            group.targets.map { target ->
                                SharedTargetUi(
                                    platform = target.platform,
                                    itemId = target.itemId,
                                    ruleType = target.ruleType,
                                    displayName = displayNameOf(target),
                                )
                            },
                    )
                },
            chats = chats,
            search = search,
            addTargetGroupIndex = addTargetGroupIndex,
        )

    private fun displayNameOf(target: SharedGroupTarget): String = chats.firstOrNull { option -> option.key == target.key }?.label.orEmpty()

    private fun serverGroups(
        config: BotConfigDto,
        kind: SharedGroupKind,
    ): List<SharedGroup> = sharedGroupsOf(config.config.sectionObjectOrEmpty(kind.section), kind)

    private fun emptyKindMap(): MutableMap<SharedGroupKind, List<SharedGroup>> =
        SharedGroupKind.entries.associateWith { emptyList<SharedGroup>() }.toMutableMap()
}
