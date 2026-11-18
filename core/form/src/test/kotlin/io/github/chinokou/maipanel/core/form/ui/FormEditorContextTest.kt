package io.github.chinokou.maipanel.core.form.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 专用编辑器上下文的默认值与类型化读取（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
class FormEditorContextTest {
    private object OptionsKey : FormEditorKey<List<String>>("options")

    private val labelKey: FormEditorKey<String> = FormEditorKey("label")

    @Test
    fun emptyContextReturnsNull() {
        assertNull(FormEditorContext.Empty[OptionsKey])
    }

    @Test
    fun builderReadsValueByKeyType() {
        val context: FormEditorContext =
            FormEditorContextBuilder()
                .put(OptionsKey, listOf("qq", "telegram"))
                .put(labelKey, "学习规则")
                .build()
        assertEquals(listOf("qq", "telegram"), context[OptionsKey])
        assertEquals("学习规则", context[labelKey])
        assertNull(context[FormEditorKey<Int>("missing")])
    }

    @Test
    fun laterPutOverwritesSameKey() {
        val context: FormEditorContext =
            FormEditorContextBuilder()
                .put(OptionsKey, listOf("qq"))
                .put(OptionsKey, listOf("telegram"))
                .build()
        assertEquals(listOf("telegram"), context[OptionsKey])
    }

    @Test
    fun keysWithSameNameButDifferentTypesStaySeparate() {
        val intKey: FormEditorKey<Int> = FormEditorKey("value")
        val stringKey: FormEditorKey<String> = FormEditorKey("value")
        val context: FormEditorContext =
            FormEditorContextBuilder()
                .put(intKey, 3)
                .put(stringKey, "三")
                .build()
        assertEquals(3, context[intKey])
        assertEquals("三", context[stringKey])
    }

    @Test
    fun formAndEditorDeclareEditorContext() {
        val formHasContext: Boolean =
            Class
                .forName("io.github.chinokou.maipanel.core.form.ui.MaiFormKt")
                .declaredMethods
                .filter { method -> method.name == "MaiForm" }
                .any { method -> method.parameterTypes.contains(FormEditorContext::class.java) }
        assertTrue("MaiForm 公开重载应接收 editorContext", formHasContext)
        val editorHasContext: Boolean =
            FormFieldEditor::class.java.declaredMethods
                .first { method -> method.name == "Editor" }
                .parameterTypes
                .contains(FormEditorContext::class.java)
        assertTrue("FormFieldEditor.Editor 应接收 context", editorHasContext)
    }
}
