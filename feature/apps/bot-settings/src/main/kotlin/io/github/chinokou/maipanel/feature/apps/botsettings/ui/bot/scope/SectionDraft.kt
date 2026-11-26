package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.FieldError
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.fingerprint
import io.github.chinokou.maipanel.core.form.model.viewState
import io.github.chinokou.maipanel.core.form.model.withoutPasswordValues
import io.github.chinokou.maipanel.core.form.model.wrapInRoot
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ConfigRepository
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * 一个分区的内存草稿（docs/ARCHITECTURE.md §11.8）。
 *
 * 只保留表单、基线、差异与服务端字段错误映射：没有回调、协程与仓库。写入前由 [SectionSubmitUnit]
 * 重读分区并比较基线指纹；基线变化时用新基线重建草稿并保留修改值。
 */
internal class SectionDraft(
    val section: String,
    schema: ConfigSchemaDto,
    initialSection: JsonObject,
    private val onChanged: () -> Unit,
) {
    private val nestedSchema: ConfigSchemaDto = schema.nested[section] ?: ConfigSchemaDto()
    private val rootPath: FieldPath = FieldPath(listOf(section))
    private var baselineSection: JsonObject = initialSection
    private var form: FormState = newForm(initialSection)

    /** 待确认的服务端新值；不为空时界面显示差异确认。 */
    var pendingDiff: List<FieldDiff> = emptyList()
        private set

    /** 当前分区的最新表单投影。 */
    fun formView() = form.viewState()

    /** 当前分区未保存的字段路径，按字段定义顺序。 */
    fun modifiedPaths(): List<FieldPath> = form.modifiedPaths()

    /** 当前分区是否有未保存修改。 */
    fun isDirty(): Boolean = modifiedPaths().isNotEmpty()

    /** 当前分区是否有本地校验错误。 */
    fun hasLocalErrors(includeAdvancedErrors: Boolean): Boolean = form.hasLocalErrors(includeAdvanced = includeAdvancedErrors)

    /** 当前基线的指纹。 */
    fun baselineFingerprint(): String = baselineSection.fingerprint()

    /** 字段变化；修改只保存在内存中。 */
    fun updateField(
        path: FieldPath,
        value: JsonElement,
    ) {
        form = form.update(path, value)
        notifyChanged()
    }

    /** 服务端基线变化：用新基线重建草稿，保留修改值并登记差异。 */
    fun applyServerBaseline(sectionObject: JsonObject) {
        baselineSection = sectionObject
        form = form.rebase(baselineOf(sectionObject))
        pendingDiff = form.diffEntries()
        notifyChanged()
    }

    /** 刷新：用新基线重建草稿并保留修改值，不显示差异面板。 */
    fun rebase(sectionObject: JsonObject) {
        baselineSection = sectionObject
        form = form.rebase(baselineOf(sectionObject))
        pendingDiff = emptyList()
        notifyChanged()
    }

    /** 写入成功：草稿回到服务端返回的分区，差异清空。 */
    fun acceptSaved(sectionObject: JsonObject) {
        baselineSection = sectionObject
        form = newForm(sectionObject)
        pendingDiff = emptyList()
        notifyChanged()
    }

    /** 放弃本地修改，回到基线。 */
    fun discard() {
        form = newForm(baselineSection)
        pendingDiff = emptyList()
        notifyChanged()
    }

    /** 关闭差异确认。 */
    fun clearPendingDiff() {
        pendingDiff = emptyList()
        notifyChanged()
    }

    /** 服务端 422 字段错误落到对应字段。 */
    fun applyServerErrors(errors: List<FieldError>) {
        form = form.applyServerErrors(errors = errors, sectionRoot = section)
        notifyChanged()
    }

    /** 提交体：从基线出发只替换修改过的路径，外层包分区根键。 */
    fun submissionOf(): JsonObject {
        val submitted: JsonElement? = form.toSubmission()[section]
        return submitted as? JsonObject ?: JsonObject(emptyMap())
    }

    private fun newForm(sectionObject: JsonObject): FormState =
        FormState(
            baseline = baselineOf(sectionObject),
            fields = formFieldsOf(schema = nestedSchema, root = rootPath),
        )

    private fun baselineOf(sectionObject: JsonObject): JsonObject = wrapInRoot(section, sectionObject.withoutPasswordValues(nestedSchema))

    private fun notifyChanged() {
        onChanged()
    }
}

/**
 * 一个分区的提交单元。
 *
 * 写入前重读主配置并比较分区指纹；指纹变化时登记基线差异并跳过本次写入。写入成功后再读一次主配置，
 * 用服务端返回的分区作为新基线。
 */
internal class SectionSubmitUnit(
    private val draft: SectionDraft,
    private val repository: ConfigRepository,
    private val includeAdvancedErrors: Boolean,
    override val order: Int,
) : SubmitUnit {
    override val id: String = draft.section
    override val sections: Set<String> = setOf(draft.section)
    override val dirty: Boolean
        get() = draft.isDirty()

    override suspend fun prepare(confirmedBaseline: Boolean): PrepareOutcome {
        if (draft.hasLocalErrors(includeAdvancedErrors)) {
            return PrepareOutcome.Invalid(errors = emptyList())
        }
        if (confirmedBaseline) {
            return PrepareOutcome.Ready
        }
        return when (val latest: ApiResult<JsonObject> = readSection()) {
            is ApiResult.Failure -> {
                PrepareOutcome.Unavailable(error = latest.error)
            }

            is ApiResult.Success -> {
                if (latest.value.fingerprint() != draft.baselineFingerprint()) {
                    draft.applyServerBaseline(latest.value)
                    PrepareOutcome.BaselineChanged(entries = draft.pendingDiff)
                } else {
                    PrepareOutcome.Ready
                }
            }
        }
    }

    override suspend fun write(): WriteOutcome =
        when (val result: ApiResult<Unit> = repository.updateBotSection(draft.section, draft.submissionOf())) {
            is ApiResult.Failure -> {
                val error: ApiError = result.error
                if (error is ApiError.Validation) {
                    draft.applyServerErrors(error.fieldErrors)
                    WriteOutcome.Validation
                } else {
                    WriteOutcome.Failure(error)
                }
            }

            is ApiResult.Success -> {
                when (val latest: ApiResult<JsonObject> = readSection()) {
                    is ApiResult.Failure -> {
                        WriteOutcome.Failure(latest.error)
                    }

                    is ApiResult.Success -> {
                        draft.acceptSaved(latest.value)
                        WriteOutcome.Success
                    }
                }
            }
        }

    private suspend fun readSection(): ApiResult<JsonObject> =
        when (val result = repository.botConfig()) {
            is ApiResult.Failure -> {
                result
            }

            is ApiResult.Success -> {
                ApiResult.Success(result.value.config[draft.section] as? JsonObject ?: JsonObject(emptyMap()))
            }
        }
}
