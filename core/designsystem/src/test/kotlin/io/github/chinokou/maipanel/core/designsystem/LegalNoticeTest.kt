package io.github.chinokou.maipanel.core.designsystem

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.legal.LegalCategory
import io.github.chinokou.maipanel.core.designsystem.legal.LegalNotice
import io.github.chinokou.maipanel.core.designsystem.legal.MaiLegalNotices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.charset.StandardCharsets

/** 字体与图标的许可数据（docs/ARCHITECTURE.md §11.5）。 */
@RunWith(AndroidJUnit4::class)
class LegalNoticeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun noticesCoverFontsAndIconsWithoutVersions() {
        assertEquals(3, MaiLegalNotices.size)
        assertEquals(
            setOf(LegalCategory.Font, LegalCategory.IconSet),
            MaiLegalNotices.map { notice -> notice.category }.toSet(),
        )
        val fontNames: List<String> =
            MaiLegalNotices.filter { notice -> notice.category == LegalCategory.Font }.map { notice -> notice.name }
        assertEquals(listOf("Departure Mono", "JetBrains Mono"), fontNames)
        val iconNotice: LegalNotice = MaiLegalNotices.first { notice -> notice.category == LegalCategory.IconSet }
        assertEquals("Lucide", iconNotice.name)
        assertEquals("ISC License", iconNotice.licenseName)
        MaiLegalNotices.forEach { notice ->
            assertTrue("${notice.name} 的授权名称不能为空", notice.licenseName.isNotBlank())
            assertTrue("${notice.name} 的项目地址不能为空", notice.projectUrl.startsWith("https://"))
            assertFalse("${notice.name} 的名称不写版本号", notice.name.any { character -> character.isDigit() })
        }
    }

    @Test
    fun assetPathsDoNotCarryTheAssetsPrefix() {
        MaiLegalNotices.forEach { notice ->
            assertFalse(
                "${notice.name} 的路径不能带 assets/ 前缀：${notice.textAsset}",
                notice.textAsset.startsWith("assets/"),
            )
            assertTrue("${notice.name} 的路径在 licenses/ 下", notice.textAsset.startsWith("licenses/"))
        }
    }

    @Test
    fun licenseTextsExistAndAreReadable() {
        MaiLegalNotices.forEach { notice ->
            val text: String =
                context.assets.open(notice.textAsset).use { stream ->
                    stream.readBytes().toString(StandardCharsets.UTF_8)
                }
            assertTrue("${notice.name} 的授权文本为空", text.isNotBlank())
            assertTrue(
                "${notice.name} 的授权文本没有提到授权名称：${notice.licenseName}",
                text.contains(notice.licenseName, ignoreCase = true) ||
                    text.contains("SIL OPEN FONT LICENSE", ignoreCase = true) ||
                    text.contains("ISC", ignoreCase = true),
            )
        }
    }
}
