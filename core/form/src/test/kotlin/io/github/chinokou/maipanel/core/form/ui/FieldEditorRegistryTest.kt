package io.github.chinokou.maipanel.core.form.ui

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 专用编辑器的路径作用域查找（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
class FieldEditorRegistryTest {
    private val editor: FormFieldEditor =
        object : FormFieldEditor {
            @Composable
            override fun Editor(
                view: FormFieldView,
                onChange: (JsonElement) -> Unit,
                context: FormEditorContext,
                showAdvanced: Boolean,
            ) {
            }
        }

    @Test
    fun rootFormMatchesFullPath() {
        val registry: Map<String, FormFieldEditor> = mapOf("bot.alias_names" to editor)
        assertEquals(editor, resolveFieldEditor(registry, prefix = "", path = FieldPath(listOf("bot", "alias_names"))))
        assertNull(resolveFieldEditor(registry, prefix = "", path = FieldPath(listOf("bot", "other"))))
    }

    @Test
    fun elementFormMatchesParentPathWithElementSegment() {
        val registry: Map<String, FormFieldEditor> = mapOf("expression.learning_list[].platform" to editor)
        val resolved: FormFieldEditor? =
            resolveFieldEditor(
                fieldEditors = registry,
                prefix = elementEditorPrefix(parentPrefix = "", path = FieldPath(listOf("expression", "learning_list"))),
                path = FieldPath(listOf("item", "platform")),
            )
        assertNotNull("元素层键应按「父路径 + []」命中", resolved)
        assertEquals(editor, resolved)
    }

    @Test
    fun nestedElementFormComposesPrefix() {
        val prefix: String =
            elementEditorPrefix(
                parentPrefix = "expression.learning_list[]",
                path = FieldPath(listOf("item", "nested")),
            )
        assertEquals("expression.learning_list[].nested[]", prefix)
    }

    @Test
    fun elementFormFallsBackToDirectPath() {
        val registry: Map<String, FormFieldEditor> = mapOf("item.name" to editor)
        assertEquals(
            editor,
            resolveFieldEditor(
                fieldEditors = registry,
                prefix = "expression.learning_list[]",
                path = FieldPath(listOf("item", "name")),
            ),
        )
        assertTrue(registry.containsKey("item.name"))
    }
}
