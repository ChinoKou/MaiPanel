package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ChatTargetOption
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageId
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.PageTree
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.PathIndex
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.WriteScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonElement

/** 编辑域的稳定标识；与所属页签同值。 */
@JvmInline
internal value class EditScopeId(
    val value: String,
)

/** 编辑域的类型。 */
internal enum class EditScopeKind {
    /** 按分区编辑的图形域。 */
    Graphical,

    /** 整份原文编辑的源文件域。 */
    Source,

    /** 三类共享组的独立草稿。 */
    SharedGroups,

    /** 自由排版的组合页：字段按页面声明的块与组渲染，写入仍按顶层分区。 */
    Composed,
}

/** 编辑域的静态结构：页面树、可写分区与路径索引，来自目录。 */
internal data class EditScopeSpec(
    val id: EditScopeId,
    val kind: EditScopeKind,
    val tree: PageTree,
    /** 本域编辑的全部分区，含由 `uiParent` 带入的子分区。 */
    val sections: Set<String>,
    /** 本域声明的写出范围；共享组域用它标出页面覆盖的三个分区。 */
    val writeScopes: List<WriteScope> = emptyList(),
) {
    /** 修改路径到页面的索引，随静态页面树构造一份。 */
    val pathIndex: PathIndex = PathIndex(tree.allPages())
}

/**
 * 一个编辑域（docs/ARCHITECTURE.md §11.8）。
 *
 * 持有草稿、基线、页面内容、脏状态、失败集合、保存流与胶囊；不持有组与页签选择、展开状态、
 * 抽屉与丢失确认。方法名避开 Android `Lifecycle` 的 `onResume`/`onPause`：进入用 [activate]，
 * 离开用 [deactivate]。
 */
internal interface EditScope {
    val id: EditScopeId
    val kind: EditScopeKind
    val spec: EditScopeSpec
    val state: StateFlow<EditScopeUiState>

    /** 进入本域：读取基线，装配页面内容；草稿为空。 */
    suspend fun activate()

    /** 离开本域：丢弃草稿、失败与待确认差异，不触发网络。 */
    fun deactivate()

    /** 放弃本域修改，保留页面位置。 */
    fun discard()

    /** 重读基线；未保存修改保留。 */
    suspend fun refresh()

    /** 串行提交；[confirmedBaseline] 为 true 时只重提待确认的单元。 */
    suspend fun submit(
        includeAdvancedErrors: Boolean,
        confirmedBaseline: Boolean = false,
    ): ScopeSubmitOutcome

    /** 处理本域命令；不属于本域的命令按编程错误抛出。 */
    fun handle(command: EditScopeCommand)

    /** 释放状态流。 */
    fun dispose()
}

/** 编辑域唯一的状态出口。 */
internal data class EditScopeUiState(
    val load: ContentState<Unit> = ContentState.Loading,
    val content: EditScopeContent = EditScopeContent.None,
    /** 有未保存修改的页面标识；只在本域内有效。 */
    val dirtyPageIds: Set<String> = emptySet(),
    /** 提交失败且自身有修改的页面标识。 */
    val failedPageIds: Set<String> = emptySet(),
    /** 按提交单元记录的失败。 */
    val failures: List<ScopeFailure> = emptyList(),
    /** 写入前发现的基线变化，等待用户确认。 */
    val pendingBaseline: List<BaselineChange> = emptyList(),
    val capsule: CapsuleState = CapsuleState.Synced,
    val refreshing: Boolean = false,
    /** 是否有任何草稿；含不属于任何页面的隐藏字段修改。 */
    val hasDraft: Boolean = false,
    /** 本地校验失败；字段级错误仍由表单显示。 */
    val validationFailed: Boolean = false,
    /** 从整棵配置解析的平台列表；只读，不进入草稿与提交。 */
    val platformOptions: List<String> = emptyList(),
)

/** 本域当前页面的内容；按域类型分开。 */
internal sealed interface EditScopeContent {
    /** 没有可显示的内容。 */
    data object None : EditScopeContent

    /** 图形域当前页面的分区表单。 */
    data class Graphical(
        val section: String? = null,
        val form: FormViewState? = null,
        /** 当前页所属分区的待确认基线差异。 */
        val pendingDiff: List<FieldDiff> = emptyList(),
    ) : EditScopeContent

    /** 源文件域的文本与待确认差异。 */
    data class Source(
        val text: String,
        val diff: RawDiffUi? = null,
    ) : EditScopeContent

    /** 共享组域的类别、分组与候选聊天。 */
    data class SharedGroups(
        val kind: SharedGroupKind = SharedGroupKind.Expression,
        val groups: List<SharedGroupUi> = emptyList(),
        val chats: List<ChatTargetOption> = emptyList(),
        val search: String = "",
        val addTargetGroupIndex: Int? = null,
    ) : EditScopeContent

    /** 组合页的分区表单投影、块状态与待确认差异。 */
    data class Composed(
        val pageId: ComposedPageId,
        /** 每个声明分区一份表单投影，供块内的字段组按路径过滤。 */
        val sections: List<ComposedSectionUi> = emptyList(),
        /** 块标识与块状态；块顺序与文案来自静态规格。 */
        val blocks: Map<String, ComposedBlockUi> = emptyMap(),
        /** 本域全部待确认基线差异，页面只弹一次确认。 */
        val pendingDiff: List<FieldDiff> = emptyList(),
    ) : EditScopeContent
}

/** 组合页里一个声明分区的表单投影。 */
internal data class ComposedSectionUi(
    val section: String,
    val form: FormViewState,
)

/** 组合页里一个块的动态状态。 */
internal data class ComposedBlockUi(
    /** 块内任一字段相对基线有修改。 */
    val dirty: Boolean = false,
    /** 块内有修改且所属分区在失败单元里。 */
    val failed: Boolean = false,
    /** 块内字段有本地校验错误或服务端 422 错误。 */
    val invalid: Boolean = false,
)

/** 一个共享组。 */
internal data class SharedGroupUi(
    val index: Int,
    val targets: List<SharedTargetUi> = emptyList(),
)

/** 共享组里的一个目标聊天；[displayName] 为空表示聊天流列表里没有对应项。 */
internal data class SharedTargetUi(
    val platform: String,
    val itemId: String,
    val ruleType: String,
    val displayName: String,
)

/** 整份 TOML 的差异摘要；[lines] 是有变化的行，前缀 `+`、`-`。 */
internal data class RawDiffUi(
    val addedLines: Int,
    val removedLines: Int,
    val lines: List<String>,
)

/** 一个提交单元的失败。 */
internal data class ScopeFailure(
    val unitId: String,
    val sections: Set<String>,
    val error: ApiError,
)

/** 一个提交单元的基线变化。 */
internal data class BaselineChange(
    val unitId: String,
    val sections: Set<String>,
    val entries: List<FieldDiff>,
)

/** 提交结束后一次性跳转目标。 */
internal data class ScopeJump(
    val pageId: String,
    val field: FieldPath? = null,
)

/** 一次提交的结果。 */
internal data class ScopeSubmitOutcome(
    val failures: List<ScopeFailure> = emptyList(),
    val jump: ScopeJump? = null,
    /** 是否在等待差异确认；确认后以 `confirmedBaseline = true` 重提。 */
    val awaitingConfirmation: Boolean = false,
    val validationFailed: Boolean = false,
)

/** 一个域的保存胶囊状态；优先级为失败、提交中、未保存、保存成功、已同步。 */
internal sealed interface CapsuleState {
    /** 最近一次提交失败。 */
    data class Failed(
        val error: ApiError,
    ) : CapsuleState

    /** 正在提交。 */
    data object Submitting : CapsuleState

    /** 有未保存修改。 */
    data object Unsaved : CapsuleState

    /** 本次提交刚成功。 */
    data object Saved : CapsuleState

    /** 没有草稿与失败。 */
    data object Synced : CapsuleState
}

/** 界面到域的编辑命令；协调器只转给当前域。 */
internal sealed interface EditScopeCommand {
    /** 切换当前页；分支节点不处理。 */
    data class ShowPage(
        val pageId: String,
    ) : EditScopeCommand

    /** 字段值变化。 */
    data class UpdateField(
        val path: FieldPath,
        val value: JsonElement,
    ) : EditScopeCommand

    /** 源文件文本变化。 */
    data class ReplaceText(
        val text: String,
    ) : EditScopeCommand

    /** 关闭差异确认。 */
    data object DismissPendingSave : EditScopeCommand

    /** 关闭保存结果提示。 */
    data object DismissFeedback : EditScopeCommand

    /** 共享组：切换类别。 */
    data class SelectSharedKind(
        val kind: SharedGroupKind,
    ) : EditScopeCommand

    /** 共享组：搜索候选聊天。 */
    data class SearchSharedChats(
        val text: String,
    ) : EditScopeCommand

    /** 共享组：打开某个分组的添加聊天。 */
    data class OpenAddTarget(
        val groupIndex: Int,
    ) : EditScopeCommand

    /** 共享组：关闭添加聊天。 */
    data object CloseAddTarget : EditScopeCommand

    /** 共享组：加入一个聊天。 */
    data class AddTarget(
        val option: ChatTargetOption,
    ) : EditScopeCommand

    /** 共享组：移除一个聊天。 */
    data class RemoveTarget(
        val groupIndex: Int,
        val targetKey: String,
    ) : EditScopeCommand

    /** 共享组：新增空分组。 */
    data object AddGroup : EditScopeCommand

    /** 共享组：删除分组。 */
    data class RemoveGroup(
        val index: Int,
    ) : EditScopeCommand
}
