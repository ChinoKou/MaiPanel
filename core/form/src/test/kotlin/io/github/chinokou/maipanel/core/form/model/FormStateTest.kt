package io.github.chinokou.maipanel.core.form.model

import io.github.chinokou.maipanel.core.common.result.FieldError
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 表单状态的行为（docs/ARCHITECTURE.md §11.8）。 */
class FormStateTest {
    private val nicknamePath: FieldPath = FieldPath(listOf("bot", "nickname"))
    private val platformPath: FieldPath = FieldPath(listOf("bot", "platform"))
    private val secretPath: FieldPath = FieldPath(listOf("bot", "api_key"))

    private val nicknameField: FormField = FormField(path = nicknamePath, label = "昵称", control = FormControl.Text)
    private val platformField: FormField = FormField(path = platformPath, label = "平台", control = FormControl.Text)
    private val secretField: FormField = FormField(path = secretPath, label = "密钥", control = FormControl.Password)

    @Test
    fun unknownKeysArePreserved() {
        val baseline: JsonObject = baseline(nickname = "麦麦", platform = "qq")
        val state: FormState = FormState(baseline = baseline, fields = listOf(nicknameField, platformField))

        val submission: JsonObject = state.update(nicknamePath, JsonPrimitive("麦子")).toSubmission()

        assertEquals(
            "麦子",
            submission["bot"]
                ?.jsonObject
                ?.get("nickname")
                ?.jsonPrimitive
                ?.content,
        )
        assertEquals(
            "qq",
            submission["bot"]
                ?.jsonObject
                ?.get("platform")
                ?.jsonPrimitive
                ?.content,
        )
        assertTrue("未知键应保留", "unknown_key" in submission["bot"]?.jsonObject.orEmpty())
        assertTrue("顶层未知键应保留", "inner" in submission)
    }

    @Test
    fun modifyingOneFieldOnlyChangesThatField() {
        val baseline: JsonObject = baseline(nickname = "麦麦", platform = "qq")
        val state: FormState = FormState(baseline = baseline, fields = listOf(nicknameField, platformField))

        val submission: JsonObject = state.update(nicknamePath, JsonPrimitive("麦子")).toSubmission()

        val expected: JsonObject =
            JsonObject(
                baseline +
                    (
                        "bot" to
                            JsonObject(baseline["bot"]?.jsonObject.orEmpty() + ("nickname" to JsonPrimitive("麦子")))
                    ),
            )
        assertEquals(expected, submission)
    }

    @Test
    fun updateReturnsNewInstance() {
        val baseline: JsonObject = baseline(nickname = "麦麦", platform = "qq")
        val state: FormState = FormState(baseline = baseline, fields = listOf(nicknameField, platformField))

        val updated: FormState = state.update(nicknamePath, JsonPrimitive("麦子"))

        assertNotSame(state, updated)
        assertEquals("麦麦", state.fieldState(nicknamePath)?.current?.textValue())
        assertEquals("麦子", updated.fieldState(nicknamePath)?.current?.textValue())
        assertEquals(listOf(nicknamePath), updated.modifiedPaths())
    }

    @Test
    fun serverValidationErrorsLocateFields() {
        val baseline: JsonObject = baseline(nickname = "麦麦", platform = "qq")
        val state: FormState = FormState(baseline = baseline, fields = listOf(nicknameField, platformField))

        val failed: FormState =
            state.applyServerErrors(
                listOf(
                    FieldError(location = listOf("body", "bot", "nickname"), message = "昵称不能为空", type = null),
                    FieldError(location = listOf("body"), message = "请求体不合法", type = null),
                ),
            )

        assertEquals("昵称不能为空", failed.fieldState(nicknamePath)?.serverError)
        assertTrue("定位不到的错误应放在顶部", failed.topErrors.contains("请求体不合法"))
    }

    @Test
    fun rebaseUpdatesUnmodifiedFieldsAndKeepsModifiedOnes() {
        val original: JsonObject = baseline(nickname = "麦麦", platform = "qq")
        val changed: FormState =
            FormState(baseline = original, fields = listOf(nicknameField, platformField))
                .update(nicknamePath, JsonPrimitive("麦子"))

        val nextBaseline: JsonObject = baseline(nickname = "小麦", platform = "telegram")
        val rebased: FormState = changed.rebase(nextBaseline)

        val nicknameState: FieldState = rebased.fieldState(nicknamePath) ?: error("缺少昵称状态")
        assertEquals("已修改字段保留当前值", "麦子", nicknameState.current?.textValue())
        assertEquals("已修改字段保留原基线", "麦麦", nicknameState.baseline?.textValue())
        val diff: FieldDiff = rebased.diffEntries().single { entry -> entry.path == nicknamePath }
        assertEquals("新基线进入差异面板", "小麦", diff.server?.textValue())
        val platformState: FieldState = rebased.fieldState(platformPath) ?: error("缺少平台状态")
        assertEquals("未修改字段取新基线", "telegram", platformState.current?.textValue())
        assertEquals("telegram", platformState.baseline?.textValue())
        assertFalse(rebased.isModified(platformPath))
    }

    @Test
    fun passwordValuesStayOutOfFieldState() {
        val baseline: JsonObject = baseline(nickname = "麦麦", platform = "qq")
        val state: FormState = FormState(baseline = baseline, fields = listOf(secretField))

        assertNull("密码控件不读取基线明文", state.fieldState(secretPath)?.current)
        val untouched: JsonObject = state.toSubmission()
        assertFalse("未修改时不提交密码字段", "api_key" in untouched["bot"]?.jsonObject.orEmpty())

        val edited: FormState = state.update(secretPath, JsonPrimitive("hunter2"))
        assertNull("密码值不进入字段状态", edited.fieldState(secretPath)?.current)
        assertTrue(edited.isModified(secretPath))
        assertEquals(
            "已修改时提交编码后的值",
            "hunter2",
            edited
                .toSubmission()["bot"]
                ?.jsonObject
                ?.get("api_key")
                ?.jsonPrimitive
                ?.content,
        )

        val cleared: FormState = edited.update(secretPath, JsonPrimitive(""))
        assertEquals(
            "清空提交空串",
            "",
            cleared
                .toSubmission()["bot"]
                ?.jsonObject
                ?.get("api_key")
                ?.jsonPrimitive
                ?.content,
        )
    }

    @Test
    fun requiredFieldsReportLocalError() {
        val field: FormField = FormField(path = nicknamePath, label = "昵称", control = FormControl.Text, required = true)
        val state: FormState = FormState(baseline = JsonObject(emptyMap()), fields = listOf(field))

        assertEquals(FormError.Required, state.fieldState(nicknamePath)?.localError)
        assertTrue(state.hasLocalErrors())
    }

    @Test
    fun requiredPasswordFieldIsNotAMissingValue() {
        val field: FormField = FormField(path = secretPath, label = "密钥", control = FormControl.Password, required = true)
        val state: FormState = FormState(baseline = JsonObject(emptyMap()), fields = listOf(field))

        assertNull("未修改的密码表示沿用服务端值，不报必填", state.fieldState(secretPath)?.localError)
        assertFalse(state.hasLocalErrors())
    }

    @Test
    fun numberAndRangeValidation() {
        val field: FormField =
            FormField(
                path = FieldPath(listOf("personality", "multiple_probability")),
                label = "概率",
                control = FormControl.Number(integer = false),
                minValue = 0.0,
                maxValue = 1.0,
            )
        val state: FormState = FormState(baseline = baseline(nickname = "麦麦", platform = "qq"), fields = listOf(field))
        val path: FieldPath = field.path

        assertEquals(FormError.AboveMaximum(1.0), state.update(path, JsonPrimitive("2")).fieldState(path)?.localError)
        assertEquals(FormError.BelowMinimum(0.0), state.update(path, JsonPrimitive("-1")).fieldState(path)?.localError)
        assertEquals(FormError.InvalidNumber("abc"), state.update(path, JsonPrimitive("abc")).fieldState(path)?.localError)
        assertNull(state.update(path, JsonPrimitive("0.5")).fieldState(path)?.localError)
    }

    @Test
    fun numberStepValidation() {
        val field: FormField =
            FormField(
                path = FieldPath(listOf("personality", "multiple_probability")),
                label = "概率",
                control = FormControl.Number(integer = false),
                step = 0.5,
            )
        val state: FormState = FormState(baseline = baseline(nickname = "麦麦", platform = "qq"), fields = listOf(field))
        val path: FieldPath = field.path

        assertEquals(FormError.NotMultiple(0.5), state.update(path, JsonPrimitive("0.3")).fieldState(path)?.localError)
        assertNull(state.update(path, JsonPrimitive("1.5")).fieldState(path)?.localError)
    }

    @Test
    fun rawJsonInvalidTextReportsPosition() {
        val field: FormField = FormField(path = FieldPath(listOf("bot", "platforms")), label = "平台", control = FormControl.RawJson)
        val baseline: JsonObject = buildJsonObject { put("bot", buildJsonObject { put("platforms", "[]") }) }
        val state: FormState = FormState(baseline = baseline, fields = listOf(field))

        val invalid: FormState = state.update(field.path, JsonPrimitive("[not json"))
        val error: FormError? = invalid.fieldState(field.path)?.localError
        assertTrue("非法 JSON 应报本地错误", error is FormError.InvalidJson)
        assertEquals(
            "[]",
            invalid
                .toSubmission()["bot"]
                ?.jsonObject
                ?.get("platforms")
                ?.textValue(),
        )

        val valid: FormState = invalid.update(field.path, JsonPrimitive("[\"qq\"]"))
        assertNull(valid.fieldState(field.path)?.localError)
        assertEquals(
            1,
            valid
                .toSubmission()["bot"]
                ?.jsonObject
                ?.get("platforms")
                ?.let { element -> element.stringList().size },
        )
    }

    @Test
    fun commaListSubmitsStringForStringSchema() {
        val field: FormField =
            FormField(
                path = platformPath,
                label = "平台",
                control = FormControl.CommaList,
                schemaType = "string",
            )
        val state: FormState = FormState(baseline = baseline(nickname = "麦麦", platform = ""), fields = listOf(field))

        val submitted: FormState = state.update(platformPath, JsonPrimitive("qq, telegram"))

        assertEquals(
            "字符串字段提交逗号分隔的原文",
            "qq, telegram",
            submitted
                .toSubmission()["bot"]
                ?.jsonObject
                ?.get("platform")
                ?.jsonPrimitive
                ?.content,
        )
    }

    @Test
    fun commaListSubmitsArrayForArraySchema() {
        val field: FormField =
            FormField(
                path = platformPath,
                label = "平台",
                control = FormControl.CommaList,
                schemaType = "array",
                itemsType = "string",
            )
        val state: FormState = FormState(baseline = baseline(nickname = "麦麦", platform = ""), fields = listOf(field))

        val submitted: FormState = state.update(platformPath, JsonPrimitive("qq, telegram"))

        val value: kotlinx.serialization.json.JsonElement? =
            submitted.toSubmission()["bot"]?.jsonObject?.get("platform")
        assertTrue("数组字段提交字符串数组", value is kotlinx.serialization.json.JsonArray)
    }

    @Test
    fun discreteSliderSubmitsBooleanForBooleanSchema() {
        val field: FormField =
            FormField(
                path = platformPath,
                label = "表达选择",
                control = FormControl.DiscreteSlider,
                schemaType = "boolean",
                options =
                    listOf(
                        io.github.chinokou.maipanel.core.designsystem.component
                            .MaiSelectOption(id = "false", label = "关"),
                        io.github.chinokou.maipanel.core.designsystem.component
                            .MaiSelectOption(id = "true", label = "开"),
                    ),
            )
        val state: FormState = FormState(baseline = baseline(nickname = "麦麦", platform = "false"), fields = listOf(field))

        val submitted: FormState = state.update(platformPath, JsonPrimitive("true"))

        assertEquals(
            "布尔枚举提交布尔值",
            true,
            submitted
                .toSubmission()["bot"]
                ?.jsonObject
                ?.get("platform")
                ?.jsonPrimitive
                ?.content
                ?.toBoolean(),
        )
    }

    @Test
    fun serverErrorsAreLocatedUnderSectionRoot() {
        val field: FormField = FormField(path = nicknamePath, label = "昵称", control = FormControl.Text)
        val state: FormState = FormState(baseline = baseline(nickname = "麦麦", platform = "qq"), fields = listOf(field))

        val failed: FormState =
            state.applyServerErrors(
                errors =
                    listOf(
                        FieldError(location = listOf("body", "nickname"), message = "不能为空", type = null),
                        FieldError(location = listOf("body", "unknown"), message = "无法定位", type = null),
                    ),
                sectionRoot = "bot",
            )

        assertEquals("不能为空", failed.fieldState(nicknamePath)?.serverError)
        assertTrue("定位不到的条目带上分区名", failed.topErrors.contains("bot：无法定位"))
    }

    @Test
    fun advancedFieldErrorsDoNotBlockWhenHidden() {
        val advancedField: FormField =
            FormField(path = platformPath, label = "平台", control = FormControl.Number(integer = true), advanced = true)
        val state: FormState = FormState(baseline = baseline(nickname = "麦麦", platform = "qq"), fields = listOf(advancedField))

        val invalid: FormState = state.update(platformPath, JsonPrimitive("不是数字"))

        assertTrue("高级字段本身有本地错误", invalid.hasLocalErrors(includeAdvanced = true))
        assertFalse("隐藏时高级字段错误不阻塞保存", invalid.hasLocalErrors(includeAdvanced = false))
    }

    @Test
    fun passwordProjectionExposesModifiedFlagWithoutSecretValue() {
        val secretPath = FieldPath(listOf("bot", "api_key"))
        val secretField = FormField(path = secretPath, label = "密钥", control = FormControl.Password)
        val state = FormState(baseline = baseline(nickname = "麦麦", platform = "qq"), fields = listOf(secretField))

        val initialView = state.viewState().fieldView(secretPath)
        assertFalse(initialView?.modified ?: true)
        assertNull(initialView?.state?.current)

        val edited = state.update(secretPath, JsonPrimitive("new-secret-value"))
        val editedView = edited.viewState().fieldView(secretPath)
        assertTrue(editedView?.modified ?: false)
        assertNull("投影视图永不携带密码明文", editedView?.state?.current)

        val cleared = edited.update(secretPath, JsonPrimitive(""))
        assertTrue("显式清空密码仍记为已修改待提交", cleared.viewState().fieldView(secretPath)?.modified ?: false)
        assertNull(
            "清空后的投影视图同样不携带密码值",
            cleared
                .viewState()
                .fieldView(secretPath)
                ?.state
                ?.current,
        )
    }

    private fun baseline(
        nickname: String,
        platform: String,
    ): JsonObject =
        buildJsonObject {
            put("inner", buildJsonObject { put("version", "1.3.19") })
            put(
                "bot",
                buildJsonObject {
                    put("nickname", nickname)
                    put("platform", platform)
                    put("unknown_key", buildJsonObject { put("x", 1) })
                },
            )
        }
}
