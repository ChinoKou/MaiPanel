package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.contract.config.widgetHint
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.schema.ConfigOverrides
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedFieldSurface
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPages
import org.junit.Assert.assertTrue
import org.junit.Test

/** 目录与实际 schema 的一致性（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
class DisplayCoverageTest {
    private val schema: ConfigSchemaDto = testSchema()

    @Test
    fun navigationSectionsExistInSchema() {
        testCatalog.tabs().forEach { tab ->
            tab.tree.sectionOrder().forEach { section ->
                assertTrue("页签 ${tab.id} 的分区在 schema 中不存在：$section", schema.nested.containsKey(section))
            }
        }
    }

    @Test
    fun customWidgetFieldsAreCovered() {
        val registryKeys: Set<String> = configFieldEditors().keys
        val rules = testCatalog.tab(ALL_SECTIONS_TAB_ID)?.rules
        val uncovered: MutableList<String> = mutableListOf()
        customWidgetLeaves(schema = schema, prefix = emptyList()).forEach { pair ->
            val fieldPath: String = pair.first
            val path: FieldPath = FieldPath.parse(fieldPath)
            if (rules != null && path in rules.hiddenFields) {
                return@forEach
            }
            if (rules != null && fieldPath.split('.').first() in rules.hiddenSections) {
                return@forEach
            }
            val coveredByRegistry: Boolean =
                registryKeys.contains(fieldPath) ||
                    registryKeys.any { key -> key.startsWith("$fieldPath[].") || key == "$fieldPath[]" }
            val coveredByOverride: Boolean =
                ConfigOverrides.controls.keys.any { overridePath -> overridePath.toString() == fieldPath }
            val defaultControl: FormControl? =
                formFieldsOf(schema = schema, root = FieldPath(listOf(ROOT)), language = ZH_CN)
                    .singleOrNull { candidate ->
                        candidate.path.segments
                            .drop(1)
                            .joinToString(".") == fieldPath
                    }?.control
            val coveredByGeneric: Boolean = defaultControl != null && defaultControl !is FormControl.RawJson
            if (!coveredByRegistry && !coveredByOverride && !coveredByGeneric) {
                uncovered.add(fieldPath)
            }
        }
        assertTrue("以下 custom 字段没有专用编辑器或覆盖条目：$uncovered", uncovered.isEmpty())
    }

    @Test
    fun composedPagesCoverCustomWidgetFields() {
        val registryKeys: Set<String> = configFieldEditors().keys
        ComposedPages.all.forEach { spec ->
            spec.declaredPaths.forEach { path ->
                val field: FieldSchemaDto = fieldSchemaOf(path = path) ?: return@forEach
                if (field.widgetHint() != CUSTOM_WIDGET) {
                    return@forEach
                }
                val pathText: String = path.toString()
                val coveredByRegistry: Boolean =
                    registryKeys.contains(pathText) ||
                        registryKeys.any { key -> key.startsWith("$pathText[].") || key == "$pathText[]" }
                val coveredByOverride: Boolean =
                    ConfigOverrides.controls.keys.any { overridePath -> overridePath.toString() == pathText }
                val coveredBySurface: Boolean =
                    spec
                        .blockOf(path)
                        ?.groups
                        ?.firstOrNull { group -> path in group.paths }
                        ?.surface != ComposedFieldSurface.Form
                val section: String = path.segments.first()
                val defaultControl: FormControl? =
                    formFieldsOf(
                        schema = requireNotNull(schema.nested[section]),
                        root = FieldPath(listOf(section)),
                        language = ZH_CN,
                    ).firstOrNull { candidate -> candidate.path == path }?.control
                val coveredByGeneric: Boolean = defaultControl != null && defaultControl !is FormControl.RawJson
                assertTrue(
                    "组合页 ${spec.pageId} 的 custom 字段 $path 没有专用编辑器、覆盖条目、通用控件或专用表面",
                    coveredByRegistry || coveredByOverride || coveredByGeneric || coveredBySurface,
                )
            }
        }
    }

    private fun fieldSchemaOf(path: FieldPath): FieldSchemaDto? {
        var current: ConfigSchemaDto = schema.nested[path.segments.first()] ?: return null
        val rest: List<String> = path.segments.drop(1)
        rest.forEachIndexed { index, segment ->
            val field: FieldSchemaDto = current.fields.firstOrNull { candidate -> candidate.name == segment } ?: return null
            if (index == rest.lastIndex) {
                return field
            }
            current = current.nested[field.name] ?: return null
        }
        return null
    }

    private fun customWidgetLeaves(
        schema: ConfigSchemaDto,
        prefix: List<String>,
    ): List<Pair<String, FieldSchemaDto>> =
        schema.fields.flatMap { field ->
            if (field.hidden == true) {
                return@flatMap emptyList()
            }
            val path: List<String> = prefix + field.name
            val nested: ConfigSchemaDto? = schema.nested[field.name]
            if (field.type == OBJECT_TYPE && nested != null) {
                customWidgetLeaves(schema = nested, prefix = path)
            } else if (field.widgetHint() == CUSTOM_WIDGET) {
                listOf(path.joinToString(separator = ".") to field)
            } else {
                emptyList()
            }
        }

    private companion object {
        private const val ROOT: String = "_root"
        private const val ZH_CN: String = "zh_CN"
        private const val OBJECT_TYPE: String = "object"
        private const val CUSTOM_WIDGET: String = "custom"
    }
}
