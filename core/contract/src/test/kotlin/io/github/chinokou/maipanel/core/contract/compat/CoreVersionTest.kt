package io.github.chinokou.maipanel.core.contract.compat

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [CoreVersion] 的解析、规范化与排序用例（docs/ARCHITECTURE.md §3）。
 *
 * 排序与非法用例取自 pypa/packaging 的 `tests/test_version.py`，该列表按升序排列。
 */
class CoreVersionTest {
    @Test
    fun packagingVersionsAreOrdered() {
        val versions: List<CoreVersion> =
            PACKAGING_VERSIONS.map { text -> requireNotNull(CoreVersion.parse(text)) { "无法解析：$text" } }

        versions.zipWithNext().forEach { (lower, higher) ->
            assertTrue(lower < higher, "排序错误：$lower 不小于 $higher")
        }
    }

    @Test
    fun specExampleIsOrdered() {
        val versions: List<CoreVersion> =
            SPEC_EXAMPLE_VERSIONS.map { text -> requireNotNull(CoreVersion.parse(text)) { "无法解析：$text" } }

        versions.zipWithNext().forEach { (lower, higher) ->
            assertTrue(lower < higher, "排序错误：$lower 不小于 $higher")
        }
    }

    @Test
    fun invalidVersionsAreRejected() {
        INVALID_VERSIONS.forEach { text -> assertNull(CoreVersion.parse(text), "非法版本被接受：$text") }
    }

    @Test
    fun normalization() {
        NORMALIZATION_CASES.forEach { (input, expected) ->
            assertEquals(expected, CoreVersion.parse(input)?.toString(), "规范化结果不符：$input")
        }
    }

    @Test
    fun equalityFollowsOrdering() {
        assertEqualVersions("1.0", "1.0.0")
        assertEqualVersions("1.0", "v1.0")
        assertEqualVersions("1.0c1", "1.0rc1")

        val release: CoreVersion = version("1.0")
        val post: CoreVersion = version("1.0.post0")
        assertTrue(release != post, "1.0 与 1.0.post0 不应相等")
    }

    @Test
    fun implicitPostNeedsHyphen() {
        assertNull(CoreVersion.parse("1.0-"))
        assertNull(CoreVersion.parse("1.0- "))
    }

    @Test
    fun asciiOnly() {
        assertNull(CoreVersion.parse("٠١٢.٣٤٥.٦٧٨٩"))
        assertNull(CoreVersion.parse("1.0+İ"))
    }

    private fun version(text: String): CoreVersion = requireNotNull(CoreVersion.parse(text)) { "无法解析：$text" }

    private fun assertEqualVersions(
        left: String,
        right: String,
    ) {
        val leftVersion: CoreVersion = version(left)
        val rightVersion: CoreVersion = version(right)
        assertEquals(leftVersion, rightVersion, "$left 与 $right 应相等")
        assertEquals(leftVersion.hashCode(), rightVersion.hashCode(), "$left 与 $right 的哈希应相同")
    }
}

/** packaging `VERSIONS` 列表，按升序排列。 */
private val PACKAGING_VERSIONS: List<String> =
    listOf(
        "1.0.dev0",
        "1.0.dev456",
        "1.0.dev456+local",
        "1.0a0",
        "1.0a0.post0.dev0",
        "1.0a0.post0",
        "1.0a1.dev1",
        "1.0a1.dev1+local",
        "1.0a1",
        "1.0a1+local",
        "1.0b0",
        "1.0b1.dev456",
        "1.0b2",
        "1.0b2.post345.dev456",
        "1.0b2.post345",
        "1.0b2-346",
        "1.0rc0",
        "1.0rc1.dev1",
        "1.0c1",
        "1.0rc2",
        "1.0",
        "1.0.post0.dev0",
        "1.0.post0",
        "1.0.post456.dev34",
        "1.0.post456",
        "1.0.post456+local",
        "1.0.1.dev1",
        "1.0.1a1",
        "1.0.1",
        "1.0.1+local",
        "1.0.1.post1",
        "1.1.dev1",
        "1.2+a",
        "1.2+abc",
        "1.2+abcdef",
        "1.2+def",
        "1.2+0",
        "1.2+1",
        "1.2+1.abc",
        "1.2+1.1",
        "1.2+1.1.0",
        "1.2+2",
        "1.2+123",
        "1.2+123456",
        "1.2.r32+123456",
        "1.2.rev33+123456",
        "1!1.0.dev0",
        "1!1.0.dev456",
        "1!1.0.dev456+local",
        "1!1.0a0",
        "1!1.0a0.post0.dev0",
        "1!1.0a0.post0",
        "1!1.0a1.dev1",
        "1!1.0a1.dev1+local",
        "1!1.0a1",
        "1!1.0a1+local",
        "1!1.0b0",
        "1!1.0b1.dev456",
        "1!1.0b2",
        "1!1.0b2.post345.dev456",
        "1!1.0b2.post345",
        "1!1.0b2-346",
        "1!1.0rc0",
        "1!1.0rc1.dev1",
        "1!1.0c1",
        "1!1.0rc2",
        "1!1.0",
        "1!1.0.post0.dev0",
        "1!1.0.post0",
        "1!1.0.post456.dev34",
        "1!1.0.post456",
        "1!1.0.post456+local",
        "1!1.0.1.dev1",
        "1!1.0.1a1",
        "1!1.0.1",
        "1!1.0.1+local",
        "1!1.0.1.post1",
        "1!1.1.dev1",
        "1!1.2+a",
        "1!1.2+abc",
        "1!1.2+abcdef",
        "1!1.2+def",
        "1!1.2+0",
        "1!1.2+1",
        "1!1.2+1.abc",
        "1!1.2+1.1",
        "1!1.2+1.1.0",
        "1!1.2+2",
        "1!1.2+123",
        "1!1.2+123456",
        "1!1.2.r32+123456",
        "1!1.2.rev33+123456",
    )

/** PEP 440 规范给出的组合示例，按升序排列。 */
private val SPEC_EXAMPLE_VERSIONS: List<String> =
    listOf(
        "1.dev0",
        "1.0.dev456",
        "1.0a1",
        "1.0a2.dev456",
        "1.0a12.dev456",
        "1.0a12",
        "1.0b1.dev456",
        "1.0b2",
        "1.0b2.post345.dev456",
        "1.0b2.post345",
        "1.0rc1.dev456",
        "1.0rc1",
        "1.0",
        "1.0+abc.5",
        "1.0+abc.7",
        "1.0+5",
        "1.0.post456.dev34",
        "1.0.post456",
        "1.0.15",
        "1.1.dev1",
    )

/** packaging `test_invalid_versions` 列出的非法串。 */
private val INVALID_VERSIONS: List<String> =
    listOf(
        "french toast",
        "1.0+a+",
        "1.0++",
        "1.0+_foobar",
        "1.0+foo&asd",
        "1.0+1+1",
        "1. 0",
        "1 .0",
        "1. 0a1",
        "1 .0a1",
        "1.0 a1",
        "1.0a 1",
        "٠١٢.٣٤٥.٦٧٨٩",
        ".",
        "..",
        "1..0",
        "1.0.",
        ".1.0",
        "1..2.3",
        "1.0+İ",
    )

/** 规范化输入与输出。 */
private val NORMALIZATION_CASES: List<Pair<String, String>> =
    listOf(
        "1.1RC1" to "1.1rc1",
        "1.0a.1" to "1.0a1",
        "1.1alpha1" to "1.1a1",
        "1.2a" to "1.2a0",
        "1.2.post-2" to "1.2.post2",
        "1.0-r4" to "1.0.post4",
        "1.2.post" to "1.2.post0",
        "1.0-1" to "1.0.post1",
        "1.2-dev2" to "1.2.dev2",
        "1.2.dev" to "1.2.dev0",
        "1.0+ubuntu-1" to "1.0+ubuntu.1",
        "v1.0" to "1.0",
        "1.0.00" to "1.0.0",
        "1.0c1" to "1.0rc1",
        "1.2.rev33" to "1.2.post33",
        "1.0+foo0100" to "1.0+foo0100",
        "1!1.0" to "1!1.0",
        "  1.0  " to "1.0",
    )
