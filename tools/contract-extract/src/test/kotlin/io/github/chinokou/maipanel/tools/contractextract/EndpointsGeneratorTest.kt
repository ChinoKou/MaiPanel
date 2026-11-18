package io.github.chinokou.maipanel.tools.contractextract

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** 生成器的用例：断言生成文本中的声明与取值，不逐字比较整份文本。 */
class EndpointsGeneratorTest {
    private fun row(
        rowNumber: Int,
        method: String,
        path: String,
        documentStem: String,
    ): IndexRow {
        require(rowNumber > 0)
        return IndexRow(method, path, documentStem)
    }

    private fun enumConstants(
        code: String,
        enumName: String,
    ): List<String> {
        val block: String =
            Regex("enum class $enumName \\{([^}]*)\\}").find(code)?.groupValues?.getOrNull(1)
                ?: throw AssertionError("生成文本中没有 $enumName")
        return block.split(',').map { entry -> entry.trim() }.filter { entry -> entry.isNotEmpty() }
    }

    private fun checksum(code: String): String =
        Regex("const val CHECKSUM: String =\\s*\"([0-9a-f]{64})\"").find(code)?.groupValues?.getOrNull(1)
            ?: throw AssertionError("生成文本中没有 CHECKSUM")

    @Test
    fun methodsInFixedOrder() {
        val code =
            generateEndpoints(
                listOf(
                    row(1, "WEBSOCKET", "/api/webui/ws", "chat"),
                    row(2, "GET", "/api/chat/history", "chat"),
                    row(3, "POST", "/api/chat/info", "chat"),
                ),
            )

        assertEquals(listOf("GET", "POST", "WEBSOCKET"), enumConstants(code, "EndpointMethod"))
    }

    @Test
    fun domainsInPascalCase() {
        val code =
            generateEndpoints(
                listOf(
                    row(1, "GET", "/api/webui/system/status", "system"),
                    row(2, "GET", "/api/webui/user-emojis", "avatar-emoji"),
                ),
            )

        assertEquals(listOf("AvatarEmoji", "System"), enumConstants(code, "EndpointDomain"))
    }

    @Test
    fun endpointsKeepIndexOrder() {
        val code =
            generateEndpoints(
                listOf(
                    row(1, "GET", "/api/chat/history", "chat"),
                    row(2, "POST", "/api/chat/info", "chat"),
                    row(3, "DELETE", "/api/webui/system/news", "system"),
                ),
            )

        val endpointCalls: List<String> =
            Regex("Endpoint\\(EndpointMethod\\.(\\w+), \"([^\"]+)\", EndpointDomain\\.(\\w+)\\)")
                .findAll(code)
                .map { match -> "${match.groupValues[1]} ${match.groupValues[2]} ${match.groupValues[3]}" }
                .toList()
        assertEquals(
            listOf(
                "GET /api/chat/history Chat",
                "POST /api/chat/info Chat",
                "DELETE /api/webui/system/news System",
            ),
            endpointCalls,
        )
    }

    @Test
    fun checksumFollowsSpecification() {
        val rows = listOf(row(1, "GET", "/a", "auth"), row(2, "POST", "/a", "auth"))
        val expected: String = "373d96ae5da9917a7e7a75f96e684d8859570dfaaafcedfc476f962dff6df9e3"

        val code = generateEndpoints(rows)
        assertEquals(expected, checksum(code))
        assertNotEquals(expected, checksum(generateEndpoints(listOf(row(1, "PUT", "/a", "auth"), rows[1]))))
        assertNotEquals(expected, checksum(generateEndpoints(listOf(row(1, "GET", "/b", "auth"), rows[1]))))
        assertNotEquals(expected, checksum(generateEndpoints(listOf(row(1, "GET", "/a", "chat"), rows[1]))))
    }
}
