package io.github.chinokou.maipanel.core.form.model

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 表单基线的默认值构造（docs/ARCHITECTURE.md §11.8）。 */
class FormDefaultsTest {
    @Test
    fun defaultsFillMissingFieldsAndSkipPasswords() {
        val schema: ConfigSchemaDto =
            ConfigSchemaDto(
                fields =
                    listOf(
                        FieldSchemaDto(name = "nickname", type = "string", default = JsonPrimitive("麦麦")),
                        FieldSchemaDto(name = "enabled", type = "boolean", default = JsonPrimitive(true)),
                        FieldSchemaDto(name = "api_key", type = "string", widget = "password", default = JsonPrimitive("saved")),
                        FieldSchemaDto(name = "missing", type = "string"),
                        FieldSchemaDto(name = "count", type = "integer"),
                        FieldSchemaDto(name = "container", type = "object"),
                    ),
                nested =
                    mapOf(
                        "container" to
                            ConfigSchemaDto(
                                fields = listOf(FieldSchemaDto(name = "flag", type = "boolean", default = JsonPrimitive(false))),
                            ),
                    ),
            )

        val defaults: JsonObject = schemaDefaults(schema)

        assertEquals("麦麦", defaults["nickname"]?.jsonPrimitive?.content)
        assertEquals("布尔默认值", true, defaults["enabled"]?.jsonPrimitive?.content?.toBoolean())
        assertTrue("密码字段不写默认值", "api_key" !in defaults)
        assertFalse("没有默认值的字段保持缺失", "missing" in defaults)
        assertFalse("没有默认值的数字字段保持缺失", "count" in defaults)
        assertEquals(
            "嵌套对象默认值",
            false,
            defaults["container"]
                ?.jsonObject
                ?.get("flag")
                ?.jsonPrimitive
                ?.content
                ?.toBoolean(),
        )
    }

    @Test
    fun overlayKeepsExistingValues() {
        val schema: ConfigSchemaDto =
            ConfigSchemaDto(fields = listOf(FieldSchemaDto(name = "nickname", type = "string", default = JsonPrimitive("麦麦"))))
        val baseline: JsonObject = JsonObject(mapOf("nickname" to JsonPrimitive("麦子"), "unknown" to JsonPrimitive("保留")))

        val merged: JsonObject = withSchemaDefaults(baseline, schema)

        assertEquals("麦子", merged["nickname"]?.jsonPrimitive?.content)
        assertEquals("保留", merged["unknown"]?.jsonPrimitive?.content)
    }

    @Test
    fun wrapUsesFixedRoot() {
        val wrapped: JsonObject = wrapInRoot("bot", JsonObject(mapOf("nickname" to JsonPrimitive("麦麦"))))

        assertEquals(setOf("bot"), wrapped.keys)
        assertEquals(
            "麦麦",
            wrapped["bot"]
                ?.jsonObject
                ?.get("nickname")
                ?.jsonPrimitive
                ?.content,
        )
        assertEquals(JsonObject(emptyMap()), wrapInRoot("bot", null)["bot"]?.jsonObject)
    }

    @Test
    fun formStateUsesRootPathAndStripsPasswordBaseline() {
        val schema: ConfigSchemaDto =
            ConfigSchemaDto(
                fields =
                    listOf(
                        FieldSchemaDto(name = "nickname", type = "string", default = JsonPrimitive("麦麦")),
                        FieldSchemaDto(name = "api_key", type = "string", widget = "password"),
                    ),
            )
        val baseline: JsonObject = JsonObject(mapOf("api_key" to JsonPrimitive("saved"), "nickname" to JsonPrimitive("麦子")))
        val state: FormState =
            FormState(
                baseline = wrapInRoot("bot", baseline.withoutPasswordValues(schema)),
                fields =
                    io.github.chinokou.maipanel.core.form.schema
                        .formFieldsOf(schema, FieldPath(listOf("bot"))),
            )

        assertNull(state.currentValue(FieldPath(listOf("bot", "api_key"))))
        assertEquals("麦子", state.currentValue(FieldPath(listOf("bot", "nickname")))?.jsonPrimitive?.content)
        val submitted: JsonObject = (state.toSubmission()["bot"] as? JsonObject) ?: error("缺少 bot 节")
        assertTrue("未修改的密码不参与提交", "api_key" !in submitted)
    }

    @Test
    fun withoutPasswordValuesRecursesIntoObjectsAndArrays() {
        val schema: ConfigSchemaDto =
            ConfigSchemaDto(
                fields = listOf(FieldSchemaDto(name = "providers", type = "array")),
                nested =
                    mapOf(
                        "providers" to
                            ConfigSchemaDto(
                                fields = listOf(FieldSchemaDto(name = "api_key", type = "string", widget = "password")),
                            ),
                    ),
            )
        val baseline: JsonObject =
            JsonObject(
                mapOf(
                    "providers" to
                        kotlinx.serialization.json.JsonArray(
                            listOf(JsonObject(mapOf("api_key" to JsonPrimitive("secret"), "name" to JsonPrimitive("P")))),
                        ),
                ),
            )

        val cleaned: JsonObject = baseline.withoutPasswordValues(schema)
        val provider: JsonObject =
            (cleaned["providers"] as kotlinx.serialization.json.JsonArray).single().jsonObject

        assertEquals(setOf("name"), provider.keys)
    }
}
