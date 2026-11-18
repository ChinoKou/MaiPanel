package io.github.chinokou.maipanel.core.form.ui

import io.github.chinokou.maipanel.core.designsystem.component.chunkSummaryGridRows
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 双列字符串列表与代码编辑之间的纯逻辑检查。 */
class MaiStringListTest {
    @Test
    fun formatAndParseRoundTripPreservesQuotesAndBackslashes() {
        val original: List<String> = listOf("小三月", "三月\"七\"", "path\\bot")
        val json: String = formatStringListJson(original)

        assertEquals(original, parseStringArrayJson(json))
        assertEquals("[]", formatStringListJson(emptyList()))
        assertEquals(emptyList<String>(), parseStringArrayJson("[]"))
    }

    @Test
    fun parseRejectsBlankNonArrayAndNonStringEntries() {
        assertNull(parseStringArrayJson(""))
        assertNull(parseStringArrayJson("   "))
        assertNull(parseStringArrayJson("{"))
        assertNull(parseStringArrayJson("""{"alias": ["a"]}"""))
        assertNull(parseStringArrayJson("""["a", 123]"""))
        assertNull(parseStringArrayJson("""["a", true]"""))
    }

    @Test
    fun distinctDescriptionDropsIdenticalTitleAndBlanks() {
        val path = FieldPath(listOf("bot", "alias_names"))
        assertNull(distinctDescription(FormField(path = path, label = "别名", control = FormControl.Tags, description = "别名")))
        assertNull(distinctDescription(FormField(path = path, label = "别名", control = FormControl.Tags, description = "   ")))
        assertEquals(
            "别人可能用来称呼的名字",
            distinctDescription(FormField(path = path, label = "别名", control = FormControl.Tags, description = " 别人可能用来称呼的名字 ")),
        )
    }

    @Test
    fun twoColumnRowsChunkAndIndexedRemovalKeepsRemainingOrder() {
        val items: List<String> = listOf("小三月", "阿七", "赵相机", "粉霞", "三月七")
        val rows: List<List<IndexedValue<String>>> = chunkSummaryGridRows(items = items.withIndex().toList(), columns = 2)

        assertEquals(3, rows.size)
        assertEquals(listOf("小三月", "阿七"), rows[0].map { entry -> entry.value })
        assertEquals(listOf("赵相机", "粉霞"), rows[1].map { entry -> entry.value })
        assertEquals(listOf("三月七"), rows[2].map { entry -> entry.value })

        val removedIndex: Int = rows[1][0].index
        val updated: List<String> = items.filterIndexed { index, _ -> index != removedIndex }
        assertEquals(listOf("小三月", "阿七", "粉霞", "三月七"), updated)
    }
}
