package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.liveinstance.liveInstanceSourceRoot
import io.github.chinokou.maipanel.core.liveinstance.withLiveInstance
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest

private val pretty = Json { prettyPrint = true }
private const val VERIFICATION_DIR = ".local/core-verification"
private const val BASELINE_CONTRACT = ".local/api-contract/contract.json"
private const val FIXTURES_ROOT = "core/testing/fixtures/src/main/resources"
private const val GENERATED = "core/contract/src/main/kotlin/io/github/chinokou/maipanel/core/contract/generated/Endpoints.kt"

/** 契约验证采集的真实样本规格；与 `core/testing/fixtures/src/main/resources/fixtures/<domain>/<name>.json` 一一对应。 */
internal data class CapturedSampleSpec(
    val domain: String,
    val name: String,
    val capturedBy: String,
) {
    val relativeFixturePath: String
        get() = "fixtures/$domain/$name.json"
}

/** 全部已登记的真实样本清单；`SampleRegistryGuardTest` 保护其与入库 `*-real.json` 双向一致。 */
internal val capturedSamples: List<CapturedSampleSpec> =
    listOf(
        // auth
        CapturedSampleSpec("auth", "health-real", "GET /api/webui/health"),
        CapturedSampleSpec("auth", "version-compatibility-real", "GET /api/webui/version-compatibility"),
        CapturedSampleSpec("auth", "auth-check-real", "GET /api/webui/auth/check"),
        CapturedSampleSpec("auth", "setup-status-real", "GET /api/webui/setup/status"),
        // config
        CapturedSampleSpec("config", "bot-schema-real", "GET /api/webui/config/schema/bot"),
        CapturedSampleSpec("config", "model-schema-real", "GET /api/webui/config/schema/model"),
        CapturedSampleSpec("config", "model-versions-real", "GET /api/webui/config/model/versions"),
        // models
        CapturedSampleSpec("models", "test-model-real", "POST /api/webui/models/test-model"),
        // system
        CapturedSampleSpec("system", "system-status-real", "GET /api/webui/system/status"),
        CapturedSampleSpec("system", "local-cache-real", "GET /api/webui/system/local-cache"),
        CapturedSampleSpec("system", "update-notice-real", "GET /api/webui/system/update-notice?force=true"),
        // statistics
        CapturedSampleSpec("statistics", "dashboard-real", "GET /api/webui/statistics/dashboard?hours=1"),
        // realtime
        CapturedSampleSpec("realtime", "logs-snapshot-real", "WS logs subscribe(replay)"),
        CapturedSampleSpec("realtime", "logs-entry-real", "WS logs event entry"),
        CapturedSampleSpec("realtime", "chat-session-info-real", "WS chat event session_info"),
        CapturedSampleSpec("realtime", "chat-bot-message-real", "WS chat event bot_message"),
        CapturedSampleSpec("realtime", "monitor-sessions-snapshot-real", "WS maisaka_monitor event sessions.snapshot"),
        CapturedSampleSpec("realtime", "monitor-stage-snapshot-real", "WS maisaka_monitor event stage.snapshot"),
        CapturedSampleSpec(
            "realtime",
            "monitor-planner-sequence-real",
            "WS maisaka_monitor planner.progress + planner.delta 真实帧序列",
        ),
        // chat
        CapturedSampleSpec("chat", "info-real", "GET /api/chat/info"),
        CapturedSampleSpec("chat", "platforms-real", "GET /api/chat/platforms"),
        CapturedSampleSpec("chat", "history-real", "GET /api/chat/history"),
        CapturedSampleSpec("chat", "sessions-list-real", "GET /api/chat/sessions"),
        CapturedSampleSpec("chat", "adapter-status-real", "POST /api/chat/sessions/adapter-status"),
        CapturedSampleSpec("chat", "adapter-policy-defaults-real", "GET /api/chat/adapters/policy/defaults"),
        CapturedSampleSpec("chat", "session-detail-real", "GET /api/chat/sessions/{session_id}"),
        CapturedSampleSpec("chat", "session-deleted-real", "DELETE /api/chat/sessions/{session_id}"),
        // avatarEmoji
        CapturedSampleSpec("avatarEmoji", "user-emojis-real", "GET /api/webui/user-emojis"),
        CapturedSampleSpec("avatarEmoji", "emoji-list-real", "GET /api/webui/emoji/list"),
        CapturedSampleSpec("avatarEmoji", "emoji-stats-real", "GET /api/webui/emoji/stats/summary"),
        CapturedSampleSpec("avatarEmoji", "emoji-thumbnail-cache-stats-real", "GET /api/webui/emoji/thumbnail-cache/stats"),
        // corpus
        CapturedSampleSpec("corpus", "expression-list-real", "GET /api/webui/expression/list"),
        CapturedSampleSpec("corpus", "expression-stats-real", "GET /api/webui/expression/stats/summary"),
        CapturedSampleSpec("corpus", "expression-review-stats-real", "GET /api/webui/expression/review/stats"),
        CapturedSampleSpec("corpus", "expression-clusters-real", "GET /api/webui/expression/clusters"),
        CapturedSampleSpec("corpus", "expression-vector-spaces-real", "GET /api/webui/expression/runtime/vectors/spaces"),
        CapturedSampleSpec("corpus", "jargon-list-real", "GET /api/webui/jargon/list"),
        CapturedSampleSpec("corpus", "jargon-stats-real", "GET /api/webui/jargon/stats/summary"),
        CapturedSampleSpec("corpus", "learning-prepare-real", "POST /api/webui/learning/text/prepare"),
        CapturedSampleSpec("corpus", "person-list-real", "GET /api/webui/person/list"),
        // memory
        CapturedSampleSpec("memory", "runtime-config-real", "GET /api/webui/memory/runtime/config"),
        CapturedSampleSpec("memory", "config-schema-real", "GET /api/webui/memory/config/schema"),
        CapturedSampleSpec("memory", "vector-spaces-real", "GET /api/webui/memory/runtime/vectors/spaces"),
        CapturedSampleSpec("memory", "sources-real", "GET /api/webui/memory/sources"),
        CapturedSampleSpec("memory", "graph-real", "GET /api/webui/memory/graph"),
        CapturedSampleSpec("memory", "profiles-list-real", "GET /api/webui/memory/profiles"),
        CapturedSampleSpec("memory", "episodes-status-real", "GET /api/webui/memory/episodes/status"),
        CapturedSampleSpec("memory", "import-settings-real", "GET /api/webui/memory/import/settings"),
        CapturedSampleSpec("memory", "bundles-list-real", "GET /api/webui/memory/bundles"),
        CapturedSampleSpec("memory", "images-status-real", "GET /api/webui/memory/images/status"),
        CapturedSampleSpec("memory", "tuning-profile-real", "GET /api/webui/memory/retrieval_tuning/profile"),
        // files
        CapturedSampleSpec("files", "file-text-real", "GET /api/webui/files/{file_ref}/text"),
        // reasoning
        CapturedSampleSpec("reasoning", "stages-real", "GET /api/webui/reasoning-process/stages"),
        CapturedSampleSpec("reasoning", "files-real", "GET /api/webui/reasoning-process/files?stage=planner"),
        CapturedSampleSpec("reasoning", "file-real", "GET /api/webui/reasoning-process/file"),
        CapturedSampleSpec("reasoning", "tool-call-records-real", "GET /api/webui/reasoning-process/tool-call-records"),
        CapturedSampleSpec("reasoning", "tool-call-source-real", "GET /api/webui/reasoning-process/tool-call-source"),
        CapturedSampleSpec("reasoning", "active-context-real", "GET /api/webui/reasoning-process/active-context"),
        CapturedSampleSpec("reasoning", "replay-real", "POST /api/webui/reasoning-process/replay"),
    )

internal fun findSampleSpec(
    domain: String,
    name: String,
): CapturedSampleSpec =
    capturedSamples.singleOrNull { it.domain == domain && it.name == name }
        ?: error("未在 capturedSamples 中登记样本：$domain/$name")

internal fun interface SampleRecorder {
    fun record(
        domain: String,
        name: String,
        rawPayload: JsonObject,
    ): JsonObject
}

internal fun verificationOutputDir(root: Path): Path = root.resolve(VERIFICATION_DIR)

internal fun baselineContractPath(root: Path): Path = root.resolve(BASELINE_CONTRACT)

internal fun requireBaselineContract(baseline: Path): JsonObject {
    check(Files.isRegularFile(baseline)) { "缺少已接受的契约基线：$baseline，先执行 acceptContract 生成" }
    return readObject(baseline)
}

private fun artifactsDigest(folder: Path): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val orderedPaths =
        listOf("contract.json") +
            capturedSamples
                .map { "samples/${it.relativeFixturePath}" }
                .sorted()
    for (relativePath in orderedPaths) {
        digest.update(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(folder.resolve(relativePath))))
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun readObject(path: Path): JsonObject = Json.parseToJsonElement(Files.readString(path)).jsonObject

private fun write(
    path: Path,
    content: String,
) {
    Files.createDirectories(path.parent)
    val temp = Files.createTempFile(path.parent, "contract-", ".part")
    try {
        Files.writeString(temp, content)
        Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally {
        Files.deleteIfExists(temp)
    }
}

private fun writeObject(
    path: Path,
    value: JsonObject,
) = write(path, pretty.encodeToString(JsonObject.serializer(), value) + "\n")

private class Verification(
    val root: Path,
    val output: Path,
    val baseline: Path,
) {
    fun run(versions: List<CoreVersion>) {
        val results = linkedMapOf<CoreVersion, Verdict>()
        for (version in versions) {
            val folder = Files.createDirectories(output.resolve(version.toString()))
            val notes = mutableListOf<String>()
            val reportFile = folder.resolve("report.json")
            val sources = mutableMapOf<String, JsonElement>()

            fun report(verdict: Verdict) =
                buildJsonObject {
                    put("version", version.toString())
                    put("status", verdict.name)
                    sources.forEach { (key, value) -> put(key, value) }
                    put("checks", JsonArray(notes.map(::JsonPrimitive)))
                }
            writeObject(reportFile, report(Verdict.UNVERIFIED))
            Files.deleteIfExists(folder.resolve("contract.json"))
            Files.deleteIfExists(folder.resolve("changes.txt"))
            for (spec in capturedSamples) {
                Files.deleteIfExists(folder.resolve("samples/${spec.relativeFixturePath}"))
            }
            val verdict =
                try {
                    sources["panelCommit"] = JsonPrimitive(command(root, "git", "rev-parse", "HEAD"))
                    sources["panelModified"] = JsonPrimitive(command(root, "git", "status", "--porcelain").isNotEmpty())
                    val target = checkout(root, liveInstanceSourceRoot(root), version)
                    sources["commit"] = JsonPrimitive(target.commit)
                    sources["tag"] = JsonPrimitive(target.tag)
                    val live = verify(target, version, folder, notes)
                    val missingSamples =
                        capturedSamples.filterNot { Files.isRegularFile(folder.resolve("samples/${it.relativeFixturePath}")) }
                    if (missingSamples.isEmpty()) {
                        val replay = replaySamples(root, folder, notes)
                        sources["artifactDigest"] = JsonPrimitive(artifactsDigest(folder))
                        when {
                            Verdict.INCOMPATIBLE in listOf(live, replay) -> Verdict.INCOMPATIBLE
                            Verdict.UNVERIFIED in listOf(live, replay) -> Verdict.UNVERIFIED
                            else -> Verdict.PASSED
                        }
                    } else {
                        missingSamples.forEach { spec -> notes += "样本缺失 · ${spec.domain}/${spec.name}" }
                        if (live == Verdict.PASSED) Verdict.INCOMPATIBLE else live
                    }
                } catch (error: IOException) {
                    notes += "环境 · ${error.javaClass.simpleName} · ${error.message}"
                    Verdict.UNVERIFIED
                } catch (error: IllegalStateException) {
                    notes += "验证中断 · ${error.message}"
                    Verdict.UNVERIFIED
                } catch (error: SerializationException) {
                    notes += "契约导出 · 响应格式无效"
                    Verdict.UNVERIFIED
                }
            writeObject(reportFile, report(verdict))
            println("Core $version $verdict · $reportFile")
            notes.filterNot { it.startsWith("通过") || it.startsWith("类型化端点缺失") }.forEach(::println)
            results[version] = verdict
        }
        val range = supportedRange(results)
        writeObject(
            output.resolve("matrix.json"),
            buildJsonObject {
                put("versions", JsonObject(results.mapKeys { it.key.toString() }.mapValues { JsonPrimitive(it.value.name) }))
                if (range.isNotEmpty()) {
                    put("minVerified", range.first().toString())
                    put("maxVerified", range.last().toString())
                }
            },
        )
        check(results.values.all { it == Verdict.PASSED }) { "有目标版本未通过，请查看 $output" }
    }

    private fun verify(
        target: CoreCheckout,
        version: CoreVersion,
        folder: Path,
        notes: MutableList<String>,
    ): Verdict =
        MockOpenAiServer.start().use { mockLlm ->
            withLiveInstance(root, target.source, root.resolve("tools/contract-extract/runtime")) { bot, instance ->
                runBlocking {
                    val normalizer = SampleNormalizer()
                    val recorder =
                        SampleRecorder { domain, name, rawPayload ->
                            val spec = findSampleSpec(domain, name)
                            val sanitized = sanitize(rawPayload, listOf(root, instance))
                            val normalized = normalizeCapturedSample(spec, sanitized, normalizer)
                            val wrapped =
                                buildJsonObject {
                                    put(
                                        "fixtureSource",
                                        buildJsonObject {
                                            put("commit", target.commit)
                                            put("version", version.toString())
                                            put("capturedBy", spec.capturedBy)
                                        },
                                    )
                                    normalized.forEach { (key, element) -> put(key, element) }
                                }
                            writeObject(folder.resolve("samples/${spec.relativeFixturePath}"), wrapped)
                            normalized
                        }

                    val scenarios = LiveScenarios(bot = bot, mockLlm = mockLlm, recorder = recorder)
                    val schemas = mutableMapOf<String, JsonElement>()
                    var status = Verdict.PASSED

                    suspend fun test(
                        name: String,
                        action: suspend () -> Unit,
                    ) {
                        try {
                            action()
                            notes += "通过 · $name"
                        } catch (failure: CaseFailure) {
                            notes += "$name · ${failure.message}"
                            if (!failure.unavailable) {
                                status = Verdict.INCOMPATIBLE
                            } else if (status == Verdict.PASSED) {
                                status = Verdict.UNVERIFIED
                            }
                        } catch (error: Exception) {
                            notes += "$name · ${error.javaClass.simpleName} · ${error.message}"
                            status = Verdict.INCOMPATIBLE
                        }
                    }

                    // 1. 会话握手、版本识别与匿名凭证探针
                    test("连接底座 · 会话握手与认证样本") { scenarios.handshakeAndAuthSamples() }
                    test("连接底座 · 目标版本识别") { scenarios.identify(version) }
                    test("连接底座 · 匿名与无效令牌只读探针") { scenarios.anonymousAndInvalidTokenProbes() }

                    // 2. 系统状态、本地存储与更新公告（离线）
                    test("首页底座 · 系统状态、本地存储与更新公告") { scenarios.systemOfflineChecks(version) }

                    // 3. 麦麦设置与模型配置原始样本（必须先于假 OpenAI 配置切换）
                    for (type in listOf("bot", "model")) {
                        test("配置域 · $type schema 样本") {
                            val captured = scenarios.captureGetSample("config", "$type-schema-real", "/api/webui/config/schema/$type")
                            schemas[type] = captured["schema"] as? JsonObject ?: throw CaseFailure("缺少 schema 对象")
                        }
                    }
                    test("麦麦设置 · 读取配置树") { scenarios.botSettings() }
                    test("模型管理 · 读取配置树") { scenarios.models() }
                    test("模型管理 · 创建、改名、读取及删除副本") { scenarios.modelCopies() }

                    // 4. 切换本机假 OpenAI 并验证模型接口
                    test("模型管理 · 接入本机假模型并验证 ModelsApi") { scenarios.configureMockProviderAndVerifyModels() }

                    // 5. 麦麦日志（WS logs 订阅、快照、实时条目与退订）
                    test("麦麦日志 · 实时日志订阅与退订") { scenarios.realtimeLogsFlow() }

                    // 6. 聊天元信息与用户表情循环
                    test("麦麦聊天 · 元信息、平台与用户表情全循环") { scenarios.chatMetaAndUserEmojis() }

                    // 7-8. 开启文件能力、并发 WS chat + maisaka_monitor 活体交互、文件上传读取与会话管理
                    var activeChatSessionId: String? = null
                    test("麦麦聊天 · WS 聊天、实时观察、文件传输与会话设置") {
                        activeChatSessionId = scenarios.realtimeChatObserveFilesAndSettings()
                    }

                    // 9. 推理过程（读取自然落盘记录、双向工具追踪、活跃上下文与重放）
                    test("推理过程 · 阶段列表、v6 日志、工具追踪、活跃上下文与重放") {
                        val sessionId = activeChatSessionId ?: throw CaseFailure("前置聊天交互未产出有效 session_id")
                        scenarios.reasoningBrowseTraceAndReplay(sessionId)
                    }

                    // 10. 有真实流量后的首页仪表盘统计
                    test("首页底座 · 真实流量后统计仪表盘") { scenarios.statisticsAfterTraffic() }

                    // 11. 学习与表情包库活体场景
                    test("学习应用 · 表达方式、黑话、长文学习、表情库与人物档案") {
                        scenarios.learningAndEmojiLifecycle()
                    }

                    // 12. 长期记忆活体场景
                    test("长期记忆 · 运行态、检索、图谱、画像、导入与调优") {
                        scenarios.memoryConsoleLifecycle()
                    }

                    // 13. 删除测试聊天流收尾
                    test("麦麦聊天 · 删除测试会话收尾") {
                        val sessionId = activeChatSessionId ?: throw CaseFailure("缺少待清理的 session_id")
                        scenarios.cleanupChatSession(sessionId)
                    }

                    val contract =
                        contractSnapshot(
                            sanitize(readObject(instance.resolve("registered.json")), listOf(root, instance)),
                            JsonObject(schemas),
                        )
                    val snapshot =
                        JsonObject(
                            contract + (
                                "source" to
                                    buildJsonObject {
                                        put("tag", target.tag)
                                        put("commit", target.commit)
                                    }
                            ),
                        )
                    writeObject(folder.resolve("contract.json"), snapshot)
                    val changes =
                        if (Files.isRegularFile(baseline)) {
                            differences(JsonObject(readObject(baseline) - "source"), contract)
                        } else {
                            listOf("首次采集结构化基线")
                        }
                    write(folder.resolve("changes.txt"), changes.joinToString("\n"))
                    val missing = missingTyped(snapshot)
                    if (missing.isNotEmpty()) {
                        status = Verdict.INCOMPATIBLE
                        missing.forEach { notes += "类型化端点缺失 · $it" }
                    }
                    val protocolIssues = checkProtocolFacts(snapshot)
                    if (protocolIssues.isNotEmpty()) {
                        status = Verdict.INCOMPATIBLE
                        protocolIssues.forEach { notes += "协议自省异常 · $it" }
                    }
                    notes += "契约 · ${snapshot.getValue("endpoints").jsonObject.size} 个端点，${changes.size} 条记录 · changes.txt"
                    status
                }
            }
        }
}

fun main(args: Array<String>) {
    val (command, rootText, selection) = args
    val root = Path.of(rootText).toRealPath()
    val output = Files.createDirectories(verificationOutputDir(root))
    val baseline = baselineContractPath(root)
    val versions =
        if (selection.isBlank()) {
            emptyList()
        } else {
            selection
                .split(',')
                .map {
                    requireNotNull(CoreVersion.parse(it)) { "无效的目标版本 $it" }
                }.distinct()
                .sorted()
        }
    FileChannel.open(output.resolve("verify.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
        checkNotNull(channel.tryLock()) { "另一项契约任务正在执行" }.use {
            when (command) {
                "verifyCore" -> {
                    require(versions.isNotEmpty()) { "请通过 -PcoreVersions 指定发行版本" }
                    Verification(root, output, baseline).run(versions)
                }

                "acceptContract" -> {
                    require(versions.size == 1) { "acceptContract 必须通过 -PcoreVersions 指定单个版本" }
                    val folder = output.resolve(versions.single().toString())
                    val report = readObject(folder.resolve("report.json"))
                    check(report.text("status") == Verdict.PASSED.name) { "仅能接受本次验证通过的样本" }
                    check(report.text("artifactDigest") == artifactsDigest(folder)) { "候选产物与测试报告不一致" }
                    val snapshot = readObject(folder.resolve("contract.json"))
                    val generated = generateEndpoints(endpointRows(snapshot))
                    val samples =
                        capturedSamples.associateWith { spec ->
                            readObject(folder.resolve("samples/${spec.relativeFixturePath}"))
                        }
                    samples.forEach { (spec, sample) ->
                        writeObject(root.resolve("$FIXTURES_ROOT/${spec.relativeFixturePath}"), sample)
                    }
                    write(root.resolve(GENERATED), generated)
                    writeObject(baseline, snapshot)
                }

                "replayCore" -> {
                    require(versions.isNotEmpty()) { "请指定要回放的版本" }
                    for (version in versions) {
                        val folder = output.resolve(version.toString())
                        check(
                            capturedSamples.all { Files.isRegularFile(folder.resolve("samples/${it.relativeFixturePath}")) },
                        ) { "Core $version 缺少本次运行的样本" }
                        val notes = mutableListOf<String>()
                        val verdict = replaySamples(root, folder, notes)
                        notes.forEach(::println)
                        check(verdict == Verdict.PASSED) { "Core $version 样本回放 $verdict" }
                    }
                }

                "generateEndpoints" -> {
                    write(root.resolve(GENERATED), generateEndpoints(endpointRows(requireBaselineContract(baseline))))
                }

                else -> {
                    error("未知命令 $command")
                }
            }
        }
    }
}
