package io.github.chinokou.maipanel.core.form.schema

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaResponseDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.contract.config.LabelSource
import io.github.chinokou.maipanel.core.contract.config.localizedLabel
import io.github.chinokou.maipanel.core.contract.config.widgetHint
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormField
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 真实 schema 的表单缺口断言（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
class SchemaGapTest {
    private val schema: ConfigSchemaDto = realSchema()

    @Test
    fun everyLeafFieldBecomesFormField() {
        val expected: Set<String> = leafPaths(schema = schema, prefix = listOf(ROOT)).toSet()
        val actual: Set<String> =
            formFieldsOf(schema = schema, root = FieldPath(listOf(ROOT)), language = ZH_CN)
                .map { field -> (listOf(ROOT) + field.path.segments.drop(1)).joinToString(separator = ".") }
                .toSet()
        assertEquals("每个叶字段都应生成表单字段", expected, actual)
    }

    @Test
    fun everyLabelHasRealSource() {
        val fields: List<FormField> = formFieldsOf(schema = schema, root = FieldPath(listOf(ROOT)), language = ZH_CN)
        val placeholders: List<String> =
            fields
                .filter { field -> field.presentation?.labelSource == LabelSource.Placeholder }
                .map { field -> field.path.segments.joinToString(separator = ".") }
        assertTrue("占位标签视为缺失：$placeholders", placeholders.isEmpty())
    }

    @Test
    fun overrideLabelsStillNeededAndBilingual() {
        ConfigOverrides.labels.forEach { (path, values) ->
            assertTrue("覆盖表标签缺少中文：$path", values["zh_CN"]?.isNotBlank() == true)
            assertTrue("覆盖表标签缺少英文：$path", values["en_US"]?.isNotBlank() == true)
            val field: FormField? =
                generatedInSections()
                    .singleOrNull { candidate -> candidate.path == path }
            assertTrue("覆盖表路径在 schema 中不存在：$path", field != null)
            assertEquals(
                "后端已补上该标签，覆盖表条目应删除：$path",
                LabelSource.Override,
                field?.presentation?.labelSource,
            )
        }
    }

    @Test
    fun correctedLabelsStillNeededAndBilingual() {
        ConfigOverrides.correctedLabels.forEach { (path, values) ->
            assertTrue("校正标签缺少中文：$path", values["zh_CN"]?.isNotBlank() == true)
            assertTrue("校正标签缺少英文：$path", values["en_US"]?.isNotBlank() == true)
            val field: FormField? =
                generatedInSections()
                    .singleOrNull { candidate -> candidate.path == path }
            assertTrue("校正路径在 schema 中不存在：$path", field != null)
            assertEquals(
                "校正标签未生效：$path",
                LabelSource.Override,
                field?.presentation?.labelSource,
            )
            val backendLabel: String? =
                leafFieldAt(path)
                    .localizedLabel()["zh_CN"]
                    ?.takeIf { label -> label.isNotBlank() && label != path.segments.last() }
            assertTrue("校正项没有可校正的后端标签：$path", backendLabel != null)
            assertTrue("后端标签已与校正值相同，应删除：$path", backendLabel != values["zh_CN"])
        }
    }

    @Test
    fun overrideControlsStillNeeded() {
        ConfigOverrides.controls.forEach { (path, control) ->
            val field: FormField? =
                generatedInSections()
                    .singleOrNull { candidate -> candidate.path == path }
            assertTrue("覆盖表控件路径在 schema 中不存在：$path", field != null)
            assertEquals("覆盖表控件未生效：$path", control, field?.control)
            val schemaField: FieldSchemaDto = leafFieldAt(path)
            assertEquals("后端已声明控件，覆盖表条目应删除：$path", "custom", schemaField.widgetHint())
        }
    }

    @Test
    fun overrideSectionLabelsStillNeeded() {
        ConfigOverrides.sectionLabels.forEach { (path, values) ->
            assertTrue("覆盖表分组标签缺少中文：$path", values["zh_CN"]?.isNotBlank() == true)
            assertTrue("覆盖表分组标签缺少英文：$path", values["en_US"]?.isNotBlank() == true)
            val nested: ConfigSchemaDto? = nestedAt(path)
            assertTrue("覆盖表分组路径在 schema 中不存在：$path", nested != null)
            assertTrue("后端已补上分组标签，覆盖表条目应删除：$path", nested?.uiLabel.isNullOrBlank())
        }
    }

    private fun rooted(path: FieldPath): FieldPath = FieldPath(listOf(ROOT) + path.segments)

    /**
     * 覆盖表按分区路径声明；这里按分区生成字段，路径与生产入口（分区 schema + 分区根）一致。
     */
    private fun generatedInSections(): List<FormField> =
        schema.fields.flatMap { top ->
            if (top.hidden == true) {
                return@flatMap emptyList()
            }
            val nested: ConfigSchemaDto? = schema.nested[top.name]
            if (top.type == OBJECT_TYPE && nested != null) {
                formFieldsOf(schema = nested, root = FieldPath(listOf(top.name)), language = ZH_CN)
            } else {
                emptyList()
            }
        }

    private fun leafPaths(
        schema: ConfigSchemaDto,
        prefix: List<String>,
    ): List<String> =
        schema.fields.flatMap { field ->
            if (field.hidden == true) {
                return@flatMap emptyList()
            }
            val path: List<String> = prefix + field.name
            val nested: ConfigSchemaDto? = schema.nested[field.name]
            if (field.type == OBJECT_TYPE && nested != null) {
                leafPaths(schema = nested, prefix = path)
            } else {
                listOf(path.joinToString(separator = "."))
            }
        }

    private fun leafFieldAt(path: FieldPath): FieldSchemaDto {
        var current: ConfigSchemaDto = schema
        path.segments.forEachIndexed { index, segment ->
            val field: FieldSchemaDto =
                requireNotNull(current.fields.firstOrNull { candidate -> candidate.name == segment }) {
                    "缺少字段：$path"
                }
            if (index < path.segments.lastIndex) {
                current = requireNotNull(current.nested[segment]) { "缺少嵌套 schema：$path" }
            } else {
                return field
            }
        }
        error("路径为空：$path")
    }

    private fun nestedAt(path: FieldPath): ConfigSchemaDto? {
        var current: ConfigSchemaDto = schema
        path.segments.forEach { segment ->
            current = current.nested[segment] ?: return null
        }
        return current
    }

    private fun realSchema(): ConfigSchemaDto {
        val dto: ConfigSchemaResponseDto =
            ContractJson.decodeFromString(
                ConfigSchemaResponseDto.serializer(),
                Fixtures.read("config", "bot-schema-real"),
            )
        return dto.schema
    }

    private companion object {
        private const val ZH_CN: String = "zh_CN"
        private const val OBJECT_TYPE: String = "object"
        private const val ROOT: String = "_root"
    }
}
