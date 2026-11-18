package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.liveinstance.liveInstanceDirectory
import io.github.chinokou.maipanel.core.liveinstance.openLiveMaiBot
import io.github.chinokou.maipanel.core.network.raw.RawRequest
import io.github.chinokou.maipanel.core.network.raw.RawResponse
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.nio.file.Files
import java.nio.file.Path

/**
 * 本机实例比对与配置 schema 捕获：由 `compareContract` 任务调用。
 *
 * 运行时要求 `startLiveInstance` 已启动实例；本工具不管理实例生命周期。产物：
 * `instance-schema.json`、`diff-report.md` 与 `core/testing/fixtures` 下的真实 schema fixture。
 * 产物不写凭证与实例绝对路径，凭证只以占位值出现。
 */
internal object CompareContract {
    private const val SCHEMA_PATH: String = "/api/webui/config/schema/bot"
    private const val OUTPUT_DIRECTORY: String = "docs/dev/contract-extract"
    private const val FIXTURE_PATH: String = "core/testing/fixtures/src/main/resources/fixtures/config/bot-schema-real.json"
    private const val HEALTH_STATUS_OK: Int = 200

    fun run(repositoryRoot: Path) {
        val outputDirectory: Path = repositoryRoot.resolve(OUTPUT_DIRECTORY)
        val factsFile: Path = outputDirectory.resolve("facts.json")
        check(Files.isRegularFile(factsFile)) { "缺少静态导出事实：$factsFile；先执行 extractContract" }
        val facts: JsonObject = Json.parseToJsonElement(Files.readString(factsFile)).jsonObject
        val source: JsonObject = facts["source"]?.jsonObject ?: error("facts.json 缺少 source")
        val sourceCommit: String = source["commit"]?.jsonPrimitive?.content ?: error("facts.json 缺少 source.commit")
        val sourceVersion: String = source["version"]?.jsonPrimitive?.content ?: error("facts.json 缺少 source.version")
        val sourceRepository: String = source["repository"]?.jsonPrimitive?.content ?: ""

        val instanceDirectory: Path = liveInstanceDirectory(repositoryRoot)
        var responseText: String = ""
        var serverVersion: CoreVersion? = null
        openLiveMaiBot(repositoryRoot).use { bot ->
            runBlocking {
                val auth: AuthApi = bot.api(AuthApi::class)
                checkSuccess(auth.health(), "health")
                serverVersion = checkSuccess(auth.versionCompatibility(WEBUI_VERSION_QUERY), "version-compatibility").coreVersion()
                check(serverVersion == CoreCompatibility.LIVE_TEST_TARGET) {
                    "实例版本与 LIVE_TEST_TARGET 不一致：服务端 ${serverVersion ?: "无法解析"}，" +
                        "目标 ${CoreCompatibility.LIVE_TEST_TARGET}"
                }
                val response: RawResponse =
                    when (val result = bot.session().raw.execute(RawRequest("GET", SCHEMA_PATH, emptyList(), emptyList(), null, null))) {
                        is ApiResult.Success -> result.value
                        is ApiResult.Failure -> error("读取配置 schema 失败：${result.error}")
                    }
                check(response.status == HEALTH_STATUS_OK) { "读取配置 schema 返回 ${response.status}：$SCHEMA_PATH" }
                check(!response.truncated) { "配置 schema 响应超过读取上限：$SCHEMA_PATH" }
                responseText = String(response.body, Charsets.UTF_8)
            }
        }
        check(responseText.isNotEmpty()) { "配置 schema 响应为空：$SCHEMA_PATH" }

        val desensitized: String =
            Desensitizer.apply(
                text = responseText,
                forbiddenPaths = listOfNotNull(repositoryRoot, instanceDirectory),
            )
        check(Desensitizer.findSensitiveMarkers(desensitized).isEmpty()) {
            "配置 schema 仍含疑似凭证或本机路径：${Desensitizer.findSensitiveMarkers(desensitized).joinToString(separator = "、")}"
        }
        Files.createDirectories(outputDirectory)
        Files.writeString(outputDirectory.resolve("instance-schema.json"), desensitized + "\n")
        val fixtureFile: Path = repositoryRoot.resolve(FIXTURE_PATH)
        val fixture: JsonObject = buildFixture(desensitized, sourceRepository, sourceCommit, sourceVersion)
        Files.createDirectories(fixtureFile.parent)
        Files.writeString(fixtureFile, PRETTY_JSON.encodeToString(JsonObject.serializer(), fixture) + "\n")

        val instanceSchema: JsonObject = extractSchemaObject(desensitized)
        val staticClasses: Map<String, StaticClass> = parseStaticClasses(facts["configClasses"]?.jsonArray ?: JsonArray(emptyList()))
        val diffs: List<Diff> = SchemaComparator(staticClasses).compare(instanceSchema)
        val report: String =
            buildReport(
                sourceCommit = sourceCommit,
                sourceVersion = sourceVersion,
                serverVersion = serverVersion,
                instanceSchema = instanceSchema,
                schemaBytes = responseText.length,
                diffs = diffs,
            )
        val reportFile: Path = outputDirectory.resolve("diff-report.md")
        Files.writeString(reportFile, report)
        val expected: Int = diffs.count { diff -> diff.category == Category.EXPECTED }
        val defects: Int = diffs.size - expected
        println("实例版本：${serverVersion ?: "无法解析"}，schema 响应 ${responseText.length} 字符")
        println("产物：instance-schema.json、diff-report.md 与 fixture 已写出")
        println("差异：预期更新 $expected 条，缺陷 $defects 条")
        check(desensitized.isNotEmpty()) { "写出的 schema 为空" }
    }

    private fun <T> checkSuccess(
        result: ApiResult<T>,
        label: String,
    ): T =
        when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> error("$label 请求失败：${result.error}")
        }

    private fun buildFixture(
        desensitizedSchema: String,
        repository: String,
        commit: String,
        version: String,
    ): JsonObject {
        val response: JsonObject = Json.parseToJsonElement(desensitizedSchema).jsonObject
        return buildJsonObject {
            putJsonObject("fixtureSource") {
                put("repository", repository)
                put("commit", commit)
                put("version", version)
                put("capturedBy", "tools:contract-extract compareContract")
            }
            put("success", response["success"] ?: JsonPrimitive(true))
            response["message"]?.let { message -> put("message", message) }
            put("schema", response["schema"] ?: JsonNull)
        }
    }

    private fun extractSchemaObject(desensitizedSchema: String): JsonObject {
        val response: JsonObject = Json.parseToJsonElement(desensitizedSchema).jsonObject
        return response["schema"]?.jsonObject ?: error("配置 schema 响应缺少 schema 对象")
    }

    private fun buildReport(
        sourceCommit: String,
        sourceVersion: String,
        serverVersion: CoreVersion?,
        instanceSchema: JsonObject,
        schemaBytes: Int,
        diffs: List<Diff>,
    ): String =
        buildString {
            appendLine("# 契约比对报告")
            appendLine()
            appendLine("> 静态事实：`facts.json`（commit `$sourceCommit`，$sourceVersion）；实例：本机托管实例。")
            appendLine("> 本报告只记录结构、差异项与核对结论，不包含凭证与响应原文。")
            appendLine()
            appendLine("## 1 实例核对")
            appendLine()
            appendLine("| 项 | 结果 |")
            appendLine("|---|---|")
            appendLine("| `GET /api/webui/health` | 200，status=healthy |")
            appendLine("| 实例版本 | ${serverVersion ?: "无法解析"}；与 `LIVE_TEST_TARGET` 一致 |")
            appendLine("| `GET /api/webui/config/schema/bot` | 200，$schemaBytes 字符 |")
            appendLine("| 顶层分区数 | ${instanceSchema["fields"]?.jsonArray?.size ?: 0} |")
            appendLine()
            appendLine("## 2 差异汇总")
            appendLine()
            val expected: Int = diffs.count { diff -> diff.category == Category.EXPECTED }
            val defects: Int = diffs.size - expected
            appendLine("| 分类 | 数量 | 说明 |")
            appendLine("|---|---|---|")
            appendLine("| 预期更新 | $expected | 上游生成策略造成的差异，客户端跟随可见字段即可 |")
            appendLine("| 缺陷 | $defects | 静态事实与实例不一致，需要核查提取规则或上游行为 |")
            appendLine()
            appendLine("## 3 差异明细")
            appendLine()
            appendLine("| # | 分类 | 类型 | 路径 | 说明 |")
            appendLine("|---|---|---|---|---|")
            diffs.forEachIndexed { index, diff ->
                appendLine("| ${index + 1} | ${diff.category.label} | ${diff.kind} | `${diff.path}` | ${diff.detail} |")
            }
            if (diffs.isEmpty()) {
                appendLine()
                appendLine("没有差异：静态声明事实与实例下发的 schema 在分区、字段、标题、控件提示与嵌套关系上一致。")
            }
        }

    /** fixture 的写出格式：便于人工阅读的缩进 JSON。 */
    private val PRETTY_JSON: Json = Json { prettyPrint = true }
}

/** 差异分类：上游生成策略造成的预期差异，或需要核查的缺陷。 */
internal enum class Category(
    val label: String,
) {
    EXPECTED("预期更新"),
    DEFECT("缺陷"),
}

/** 一条差异。 */
internal data class Diff(
    val category: Category,
    val kind: String,
    val path: String,
    val detail: String,
)
