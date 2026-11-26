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
private const val FIXTURES = "core/testing/fixtures/src/main/resources/fixtures/config"
private const val GENERATED = "core/contract/src/main/kotlin/io/github/chinokou/maipanel/core/contract/generated/Endpoints.kt"
private val sampleNames = listOf("bot-schema-real", "model-schema-real", "model-versions-real")

internal fun verificationOutputDir(root: Path): Path = root.resolve(VERIFICATION_DIR)

internal fun baselineContractPath(root: Path): Path = root.resolve(BASELINE_CONTRACT)

internal fun requireBaselineContract(baseline: Path): JsonObject {
    check(Files.isRegularFile(baseline)) { "缺少已接受的契约基线：$baseline，先执行 acceptContract 生成" }
    return readObject(baseline)
}

private fun artifactsDigest(folder: Path): String {
    val digest = MessageDigest.getInstance("SHA-256")
    for (name in listOf("contract.json") + sampleNames.map { "samples/fixtures/config/$it.json" }) {
        digest.update(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(folder.resolve(name))))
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
            for (name in sampleNames) Files.deleteIfExists(folder.resolve("samples/fixtures/config/$name.json"))
            val verdict =
                try {
                    sources["panelCommit"] = JsonPrimitive(command(root, "git", "rev-parse", "HEAD"))
                    sources["panelModified"] = JsonPrimitive(command(root, "git", "status", "--porcelain").isNotEmpty())
                    val target = checkout(root, liveInstanceSourceRoot(root), version)
                    sources["commit"] = JsonPrimitive(target.commit)
                    sources["tag"] = JsonPrimitive(target.tag)
                    val live = verify(target, version, folder, notes)
                    if (sampleNames.all { Files.isRegularFile(folder.resolve("samples/fixtures/config/$it.json")) }) {
                        val replay = replaySamples(root, folder, notes)
                        sources["artifactDigest"] = JsonPrimitive(artifactsDigest(folder))
                        when {
                            Verdict.INCOMPATIBLE in listOf(live, replay) -> Verdict.INCOMPATIBLE
                            Verdict.UNVERIFIED in listOf(live, replay) -> Verdict.UNVERIFIED
                            else -> Verdict.PASSED
                        }
                    } else {
                        live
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
    ): Verdict {
        return withLiveInstance(root, target.source, root.resolve("tools/contract-extract/runtime")) { bot, instance ->
            runBlocking {
                val scenarios = LiveScenarios(bot)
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
                        } else if (status ==
                            Verdict.PASSED
                        ) {
                            status = Verdict.UNVERIFIED
                        }
                    }
                }

                suspend fun sample(
                    name: String,
                    path: String,
                ): JsonObject {
                    val response = scenarios.sample(path)
                    val clean = sanitize(response, listOf(root, instance))
                    val value =
                        buildJsonObject {
                            put(
                                "fixtureSource",
                                buildJsonObject {
                                    put("commit", target.commit)
                                    put("version", version.toString())
                                    put("capturedBy", "GET $path")
                                },
                            )
                            clean.forEach { (key, element) -> put(key, element) }
                        }
                    writeObject(folder.resolve("samples/fixtures/config/$name.json"), value)
                    return clean
                }
                test("会话握手") { scenarios.handshake() }
                test("目标版本") { scenarios.identify(version) }
                for (type in listOf("bot", "model")) {
                    test("$type schema 样本") {
                        val captured = sample("$type-schema-real", "/api/webui/config/schema/$type")
                        schemas[type] = captured["schema"] as? JsonObject ?: throw CaseFailure("缺少 schema 对象")
                    }
                }
                test("麦麦设置 · 读取表单") { scenarios.botSettings() }
                test("模型管理 · 读取配置") { scenarios.models() }
                test("模型管理 · 创建、改名、读取及删除副本") {
                    scenarios.modelCopies { sample("model-versions-real", "/api/webui/config/model/versions") }
                }
                val contract =
                    contractSnapshot(sanitize(readObject(instance.resolve("registered.json")), listOf(root, instance)), JsonObject(schemas))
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
                    if (Files.isRegularFile(
                            baseline,
                        )
                    ) {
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
                    val samples = sampleNames.associateWith { readObject(folder.resolve("samples/fixtures/config/$it.json")) }
                    samples.forEach { (name, sample) -> writeObject(root.resolve("$FIXTURES/$name.json"), sample) }
                    write(root.resolve(GENERATED), generated)
                    writeObject(baseline, snapshot)
                }

                "replayCore" -> {
                    require(versions.isNotEmpty()) { "请指定要回放的版本" }
                    for (version in versions) {
                        val folder = output.resolve(version.toString())
                        check(
                            sampleNames.all { Files.isRegularFile(folder.resolve("samples/fixtures/config/$it.json")) },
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
