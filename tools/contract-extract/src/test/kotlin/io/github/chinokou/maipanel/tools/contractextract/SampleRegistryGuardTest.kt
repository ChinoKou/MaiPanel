package io.github.chinokou.maipanel.tools.contractextract

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 保护 `capturedSamples` 清单与仓内 `*-real.json` 样本双向一致，且规范化幂等、无本机敏感信息残留。 */
class SampleRegistryGuardTest {
    @Test
    fun registryMatchesCheckedInRealFixturesBidirectionally() {
        val root = locateRepoRoot()
        val fixturesDir = root.resolve("core/testing/fixtures/src/main/resources/fixtures")
        assertTrue(Files.isDirectory(fixturesDir), "缺少样本目录：$fixturesDir")

        val expectedPaths =
            capturedSamples.map { spec ->
                "${spec.domain}/${spec.name}.json"
            }
        assertEquals(
            expectedPaths.size,
            expectedPaths.toSet().size,
            "capturedSamples 中存在重复登记的样本",
        )

        val actualRealPaths: List<String> =
            Files.walk(fixturesDir).use { stream ->
                buildList {
                    stream
                        .filter { Files.isRegularFile(it) && it.fileName.toString().endsWith("-real.json") }
                        .forEach { file ->
                            add(fixturesDir.relativize(file).toString().replace('\\', '/'))
                        }
                }.sorted()
            }

        assertEquals(
            expectedPaths.sorted(),
            actualRealPaths,
            "Workflow.capturedSamples 与入库 *-real.json 清单必须双向一致；新增或删除真实样本时请同步更新两处",
        )

        val userHome = System.getProperty("user.home").orEmpty()
        val userName = System.getProperty("user.name").orEmpty()
        capturedSamples.forEach { spec ->
            val file = fixturesDir.resolve("${spec.domain}/${spec.name}.json")
            val raw = Files.readString(file)
            val parsed = Json.parseToJsonElement(raw).jsonObject
            val source = assertNotNull(parsed["fixtureSource"] as? JsonObject, "${spec.relativeFixturePath} 缺少 fixtureSource")
            assertTrue(
                source["commit"]
                    ?.jsonPrimitive
                    ?.content
                    .orEmpty()
                    .isNotBlank(),
                "${spec.relativeFixturePath} 缺少 commit",
            )
            assertTrue(
                source["version"]
                    ?.jsonPrimitive
                    ?.content
                    .orEmpty()
                    .isNotBlank(),
                "${spec.relativeFixturePath} 缺少 version",
            )
            assertEquals(
                spec.capturedBy,
                source["capturedBy"]?.jsonPrimitive?.content,
                "${spec.relativeFixturePath} 的 capturedBy 与 Workflow 注册表不一致",
            )
            if (userHome.length >= 4) {
                assertFalse(raw.contains(userHome, ignoreCase = true), "${spec.relativeFixturePath} 残留本机主目录路径")
                assertFalse(raw.contains(userHome.replace('\\', '/'), ignoreCase = true), "${spec.relativeFixturePath} 残留本机主目录路径")
            }
            if (userName.length >= 4) {
                assertFalse(raw.contains("Users/$userName", ignoreCase = true), "${spec.relativeFixturePath} 残留本机用户名路径")
                assertFalse(raw.contains("Users\\\\$userName", ignoreCase = true), "${spec.relativeFixturePath} 残留本机用户名路径")
            }
            assertFalse(raw.contains("maibot_session=", ignoreCase = true), "${spec.relativeFixturePath} 残留会话 Cookie")
        }
    }

    @Test
    fun normalizeCapturedSampleIsIdempotentAndScrubsLocalArtifacts() {
        val sampleSpec = findSampleSpec("reasoning", "file-real")
        val raw =
            Json
                .parseToJsonElement(
                    """
                    {
                      "path": "planner/internal_private_owner/1796200081234.json",
                      "content": "{\"schema_version\":6,\"metadata\":{\"duration_ms\":123.4},\"generation_attempts\":[{\"attempt_id\":\"550e8400-e29b-41d4-a716-446655440000\",\"endpoint\":\"http://127.0.0.1:54321/v1\",\"started_at\":\"2026-12-02T16:15:10+08:00\"}]}",
                      "size": 2048,
                      "modified_at": 1796200081.5
                    }
                    """.trimIndent(),
                ).jsonObject

        val first = normalizeCapturedSample(sampleSpec, raw, SampleNormalizer())
        val second = normalizeCapturedSample(sampleSpec, first, SampleNormalizer())
        assertEquals(first, second, "normalizeCapturedSample 对已规范化样本重复执行必须幂等")
        assertFalse(first.toString().contains("54321"), "本机随机端口应被规范化")
        assertFalse(first.toString().contains("550e8400-e29b-41d4-a716-446655440000"), "随机 UUID 应被规范化")
        assertEquals(JsonPrimitive(1024L), first["size"])
    }
}

internal fun locateRepoRoot(): Path {
    var cursor: Path? = Path.of("").toAbsolutePath().normalize()
    while (cursor != null) {
        if (Files.isRegularFile(cursor.resolve("settings.gradle.kts")) &&
            Files.isRegularFile(cursor.resolve("tools/contract-extract/build.gradle.kts"))
        ) {
            return cursor
        }
        cursor = cursor.parent
    }
    error("无法从当前目录定位 MaiPanel 仓库根目录：${Path.of("").toAbsolutePath()}")
}
