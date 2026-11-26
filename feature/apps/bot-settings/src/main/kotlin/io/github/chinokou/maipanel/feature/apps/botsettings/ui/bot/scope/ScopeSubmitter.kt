package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.form.model.FieldDiff

/** 一次提交：分区、请求体与写出范围由实现提供（docs/ARCHITECTURE.md §11.8）。 */
internal interface SubmitUnit {
    val id: String
    val sections: Set<String>
    val order: Int

    /** 本单元是否有修改；没有修改的单元不提交。 */
    val dirty: Boolean

    /** 写入前的准备：本地校验、重读基线并比较指纹。 */
    suspend fun prepare(confirmedBaseline: Boolean): PrepareOutcome

    /** 执行写入。 */
    suspend fun write(): WriteOutcome
}

/** 写入前的准备结果。 */
internal sealed interface PrepareOutcome {
    /** 可以写入。 */
    data object Ready : PrepareOutcome

    /** 服务端基线已变化；[entries] 是本单元的差异。 */
    data class BaselineChanged(
        val entries: List<FieldDiff>,
    ) : PrepareOutcome

    /** 本地校验失败；[errors] 是字段级原因。 */
    data class Invalid(
        val errors: List<String>,
    ) : PrepareOutcome

    /** 重读基线失败。 */
    data class Unavailable(
        val error: ApiError,
    ) : PrepareOutcome
}

/** 写入结果。 */
internal sealed interface WriteOutcome {
    /** 写入成功。 */
    data object Success : WriteOutcome

    /** 写入失败；失败按单元记录。 */
    data class Failure(
        val error: ApiError,
    ) : WriteOutcome

    /** 服务端 422 字段错误已映射到字段；不计入失败单元。 */
    data object Validation : WriteOutcome
}

/**
 * 串行提交驱动（docs/ARCHITECTURE.md §11.8）。
 *
 * 按 [SubmitUnit.order] 升序逐个准备并写入；某个单元失败不停止后续单元。全部结束后记录失败集合、
 * 待确认基线与失败页面，并给出一次性跳转目标。没有修改的单元由调用方先行过滤。
 */
internal class ScopeSubmitter(
    private val core: EditScopeCore,
    private val failedPageIdsOf: (failures: List<ScopeFailure>, dirtyPageIds: Set<String>) -> Set<String>,
    private val jumpOf: (failure: ScopeFailure) -> ScopeJump?,
) {
    /** 提交 [units]；[confirmedBaseline] 为 true 时跳过基线比较。 */
    suspend fun submit(
        units: List<SubmitUnit>,
        confirmedBaseline: Boolean,
    ): ScopeSubmitOutcome {
        if (units.isEmpty()) {
            return ScopeSubmitOutcome()
        }
        core.beginSubmit()
        val failures: MutableList<ScopeFailure> = mutableListOf()
        val pending: MutableList<BaselineChange> = mutableListOf()
        var validationFailed: Boolean = false
        var written: Int = 0
        val ordered: List<SubmitUnit> = units.sortedBy { unit -> unit.order }
        ordered.forEach { unit ->
            when (val prepare: PrepareOutcome = unit.prepare(confirmedBaseline)) {
                PrepareOutcome.Ready -> {
                    when (val result: WriteOutcome = unit.write()) {
                        WriteOutcome.Success -> {
                            written += 1
                        }

                        is WriteOutcome.Failure -> {
                            failures += ScopeFailure(unitId = unit.id, sections = unit.sections, error = result.error)
                        }

                        WriteOutcome.Validation -> {
                            validationFailed = true
                        }
                    }
                }

                is PrepareOutcome.BaselineChanged -> {
                    pending += BaselineChange(unitId = unit.id, sections = unit.sections, entries = prepare.entries)
                }

                is PrepareOutcome.Invalid -> {
                    validationFailed = true
                }

                is PrepareOutcome.Unavailable -> {
                    failures += ScopeFailure(unitId = unit.id, sections = unit.sections, error = prepare.error)
                }
            }
        }
        val dirtyPageIds: Set<String> = core.current.dirtyPageIds
        core.finishSubmit(
            failures = failures,
            pendingBaseline = pending,
            validationFailed = validationFailed,
            failedPageIds = failedPageIdsOf(failures, dirtyPageIds),
            savedSuccessfully = written > 0 && failures.isEmpty() && pending.isEmpty() && !validationFailed,
        )
        return ScopeSubmitOutcome(
            failures = failures,
            jump = failures.firstOrNull()?.let(jumpOf),
            awaitingConfirmation = pending.isNotEmpty(),
            validationFailed = validationFailed,
        )
    }
}

/** 用两个函数拼出一个提交单元；源文件域与共享组域使用。 */
internal fun submitUnit(
    id: String,
    sections: Set<String>,
    order: Int,
    dirty: Boolean = true,
    prepare: suspend (Boolean) -> PrepareOutcome = { PrepareOutcome.Ready },
    write: suspend () -> WriteOutcome,
): SubmitUnit =
    LambdaSubmitUnit(
        id = id,
        sections = sections,
        order = order,
        dirty = dirty,
        prepareBlock = prepare,
        writeBlock = write,
    )

private class LambdaSubmitUnit(
    override val id: String,
    override val sections: Set<String>,
    override val order: Int,
    override val dirty: Boolean,
    private val prepareBlock: suspend (Boolean) -> PrepareOutcome,
    private val writeBlock: suspend () -> WriteOutcome,
) : SubmitUnit {
    override suspend fun prepare(confirmedBaseline: Boolean): PrepareOutcome = prepareBlock(confirmedBaseline)

    override suspend fun write(): WriteOutcome = writeBlock()
}
