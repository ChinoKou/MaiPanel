package io.github.chinokou.maipanel.tools.genicons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.nameWithoutExtension

/**
 * 图标生成物与源文件的逐字校验（docs/ARCHITECTURE.md R12）。
 *
 * 测试在项目根目录读取 `core/designsystem/src/main/icons` 的源文件，重新生成并和仓库中的生成物
 * 比较；手改生成物或改源文件不同步都会失败。两套变体的线宽与端点按生成文本统计，工具模块因此
 * 不需要依赖 `core:designsystem`。
 */
class IconGenerationTest {
    private val repositoryRoot: Path =
        Paths.get(checkNotNull(System.getProperty("maipanel.rootDir")) { "缺少 maipanel.rootDir" })

    private val sourceDirectory: Path = repositoryRoot.resolve("core/designsystem/src/main/icons")

    private val generatedFile: Path =
        repositoryRoot.resolve(
            "core/designsystem/src/main/kotlin/io/github/chinokou/maipanel/core/designsystem/icon/generated/MaiIconsGenerated.kt",
        )

    private val sources: List<IconSource> by lazy {
        parseIconSources(directory = sourceDirectory, mirroredIds = MIRRORED_ICON_IDS)
    }

    private val generatedText: String by lazy {
        Files.readString(generatedFile, StandardCharsets.UTF_8).replace("\r\n", "\n")
    }

    @Test
    fun generatedFileMatchesSources() {
        val expected: String = generateIconFile(sources)
        val actual: String = generatedText

        assertEquals("生成物与图标源文件不一致，请运行 :tools:gen-icons:generateIcons", expected, actual)
    }

    @Test
    fun checksumMatchesSources() {
        val expected: String = iconChecksum(sources)

        assertTrue("生成物里缺少内容校验值", generatedText.contains("ICON_CONTENT_SHA256: String = \"$expected\""))
        assertTrue("生成物头部缺少内容校验值", generatedText.contains("内容校验值（SHA-256）：$expected"))
    }

    @Test
    fun allIdentifiersAndBothVariantsArePresent() {
        assertEquals(94, sources.size)
        assertEquals("生成物应当包含两套变体的声明", 2, countOccurrences(generatedText, "internal val "))
        assertEquals("每个图标在两套变体里各出现一次", 188, countOccurrences(generatedText, "\n        MaiIconVector("))
        assertEquals("圆头变体的线宽", 94, countOccurrences(generatedText, "strokeLineWidth = 1.8f"))
        assertEquals("方头变体的线宽", 94, countOccurrences(generatedText, "strokeLineWidth = 2.5f"))
        assertEquals("圆头端点", 94, countOccurrences(generatedText, "strokeLineCap = StrokeCap.Round"))
        assertEquals("方头端点", 94, countOccurrences(generatedText, "strokeLineCap = StrokeCap.Square"))
        assertEquals("圆角连接", 94, countOccurrences(generatedText, "strokeLineJoin = StrokeJoin.Round"))
        assertEquals("尖角连接", 94, countOccurrences(generatedText, "strokeLineJoin = StrokeJoin.Miter"))
    }

    @Test
    fun mirroredIdentifiersAreMarkedInBothVariants() {
        val mirroredInSources: Set<String> =
            sources.filter { source -> source.autoMirror }.map { source -> source.id }.toSet()

        assertEquals(MIRRORED_ICON_IDS, mirroredInSources)
        assertEquals(7, MIRRORED_ICON_IDS.size)
        assertEquals("两套变体各标记 7 个镜像图标", 14, countOccurrences(generatedText, "autoMirror = true"))
    }

    @Test
    fun everyVectorHasAtLeastOnePath() {
        sources.forEach { source ->
            assertTrue("图标 ${source.id} 没有路径", source.paths.isNotEmpty())
            source.paths.forEach { path -> assertFalse("图标 ${source.id} 的路径为空", path.pathData.isBlank()) }
        }
        val expectedPaths: Int = sources.sumOf { source -> source.paths.size }
        assertEquals(
            "两套变体各写一遍全部路径",
            expectedPaths * 2,
            countOccurrences(generatedText, "\n                    MaiIconPath("),
        )
    }

    @Test
    fun viewportMismatchIsRejected() {
        val file: Path = Files.createTempFile("icon-viewport", ".svg")
        Files.writeString(file, "<svg viewBox=\"0 0 16 16\"><path d=\"M0 0\"/></svg>")
        val failure: IconSourceException =
            try {
                parseIconSource(file = file, autoMirror = false)
                throw AssertionError("视口不符时应当失败")
            } catch (exception: IconSourceException) {
                exception
            }

        assertTrue(failure.problems.any { problem -> problem.contains("viewBox") })
        Files.deleteIfExists(file)
    }

    @Test
    fun nonPathElementIsRejected() {
        val file: Path = Files.createTempFile("icon-element", ".svg")
        Files.writeString(file, "<svg viewBox=\"0 0 24 24\"><circle cx=\"12\" cy=\"12\" r=\"10\"/></svg>")
        val failure: IconSourceException =
            try {
                parseIconSource(file = file, autoMirror = false)
                throw AssertionError("path 以外的元素应当失败")
            } catch (exception: IconSourceException) {
                exception
            }

        assertTrue(failure.problems.any { problem -> problem.contains("circle") })
        Files.deleteIfExists(file)
    }

    @Test
    fun filledPathIsRecorded() {
        val file: Path = Files.createTempFile("icon-fill", ".svg")
        Files.writeString(
            file,
            "<svg viewBox=\"0 0 24 24\"><path d=\"M2 2h20v20H2z\" data-fill=\"true\"/><path d=\"M4 4\"/></svg>",
        )
        val parsed: IconSource = parseIconSource(file = file, autoMirror = true)

        assertTrue("带 data-fill 的路径应当标记为填充", parsed.paths[0].filled)
        assertFalse("未标注的路径是描边", parsed.paths[1].filled)
        assertTrue("镜像参数应当写入图标", parsed.autoMirror)
        assertEquals(2, parsed.paths.size)
        Files.deleteIfExists(file)
    }

    @Test
    fun checksumIsStableAndSensitiveToData() {
        val first: String = iconChecksum(sources)
        val second: String = iconChecksum(sources.reversed())

        assertEquals("排序不影响校验值", first, second)
        val modified: List<IconSource> =
            sources.map { source ->
                if (source.id == sources.first().id) {
                    source.copy(autoMirror = !source.autoMirror)
                } else {
                    source
                }
            }
        assertFalse("图标数据变化必须改变校验值", first == iconChecksum(modified))
    }

    @Test
    fun everySourceFileIsRead() {
        val expected: Set<String> =
            Files
                .newDirectoryStream(sourceDirectory, "*.svg")
                .use { stream ->
                    stream
                        .toList()
                        .map { path -> path.fileName.nameWithoutExtension }
                        .toSet()
                }

        assertEquals(expected, sources.map { source -> source.id }.toSet())
    }

    private fun countOccurrences(
        text: String,
        needle: String,
    ): Int {
        var count: Int = 0
        var index: Int = text.indexOf(needle)
        while (index >= 0) {
            count++
            index = text.indexOf(needle, index + needle.length)
        }
        return count
    }
}
