package io.github.chinokou.maipanel.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 图标集合的完整性（docs/ARCHITECTURE.md §11.4 第 3 条）。 */
class MaiIconsTest {
    @Test
    fun allIconsResolve() {
        val icons: List<ImageVector> = iconGroups().flatMap { group -> iconsOf(group) }

        assertEquals(26, icons.size)
        icons.forEach { icon ->
            assertTrue("图标 ${icon.name} 没有宽度", icon.defaultWidth.value > 0f)
            assertTrue("图标 ${icon.name} 没有高度", icon.defaultHeight.value > 0f)
        }
    }

    @Test
    fun navigationIconsAreAutoMirrored() {
        val icons: List<ImageVector> = iconsOf(MaiIcons.Navigation)

        assertEquals(5, icons.size)
        icons.forEach { icon ->
            assertTrue("导航图标 ${icon.name} 未声明镜像", icon.autoMirror)
        }
    }

    /** 反射取 [MaiIcons] 的嵌套分组，再取每个分组里的图标属性。 */
    private fun iconGroups(): List<Any> =
        MaiIcons::class.java.declaredClasses
            .mapNotNull { nested ->
                nested.fields.firstOrNull { field -> field.name == "INSTANCE" }?.get(null)
            }.filter { holder -> iconsOf(holder).isNotEmpty() }

    private fun iconsOf(holder: Any): List<ImageVector> =
        holder::class.java.declaredMethods
            .filter { method ->
                method.parameterCount == 0 && ImageVector::class.java.isAssignableFrom(method.returnType)
            }.mapNotNull { method -> method.invoke(holder) as? ImageVector }
}
