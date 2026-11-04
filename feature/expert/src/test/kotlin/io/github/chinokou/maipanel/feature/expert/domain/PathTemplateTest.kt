package io.github.chinokou.maipanel.feature.expert.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 路径模板的解析与替换（docs/ARCHITECTURE.md §7.4 第 2 条）。
 *
 * `{name}` 参数按路径段编码，`{name:path}` 保留 `/`；显示形式保留用户输入的原文。
 */
class PathTemplateTest {
    @Test
    fun parametersAreExtractedInOrderAndDeduplicated() {
        val parameters: List<PathParameter> =
            PathTemplate.parameters("/api/webui/{key}/items/{item_id}/{key}")

        assertEquals(
            listOf(PathParameter(name = "key", wildcard = false), PathParameter(name = "item_id", wildcard = false)),
            parameters,
        )
    }

    @Test
    fun pathParameterKeepsSlash() {
        val parameters: List<PathParameter> = PathTemplate.parameters("/api/{full_path:path}")

        assertEquals(listOf(PathParameter(name = "full_path", wildcard = true)), parameters)
    }

    @Test
    fun plainParametersArePercentEncoded() {
        val resolved: ResolvedPath = PathTemplate.resolve("/api/items/{name}", mapOf("name" to "两 个/x"))

        assertEquals("/api/items/两 个/x", resolved.display)
        assertEquals("/api/items/%E4%B8%A4%20%E4%B8%AA%2Fx", resolved.encoded)
    }

    @Test
    fun wildcardParameterKeepsSeparators() {
        val resolved: ResolvedPath = PathTemplate.resolve("/api/{full_path:path}", mapOf("full_path" to "a/b 两"))

        assertEquals("/api/a/b 两", resolved.display)
        assertEquals("/api/a/b%20%E4%B8%A4", resolved.encoded)
    }

    @Test
    fun unreservedCharactersAreNotEncoded() {
        val resolved: ResolvedPath = PathTemplate.resolve("/api/{name}", mapOf("name" to "Az0-._~"))

        assertEquals("/api/Az0-._~", resolved.encoded)
    }

    @Test
    fun missingValueBecomesEmpty() {
        val resolved: ResolvedPath = PathTemplate.resolve("/api/items/{name}", emptyMap())

        assertEquals("/api/items/", resolved.display)
        assertEquals("/api/items/", resolved.encoded)
    }
}
