package io.github.chinokou.maipanel.core.contract.update

import io.github.chinokou.maipanel.core.contract.ContractPrettyJson
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibilityRule
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.stream.Collectors
import kotlin.io.path.extension
import kotlin.io.path.fileSize
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

/** 生成发布清单与校验和文件的输入参数。 */
public data class ReleaseManifestGenerationInput(
    public val channel: String,
    public val versionName: String,
    public val baseVersionCode: Long,
    public val tagName: String,
    public val commitSha: String,
    public val publishedAt: String,
    public val releaseUrl: String,
    public val releaseNotes: String = "",
    public val distDir: Path,
    public val compatibilityRule: CoreCompatibilityRule = CoreCompatibility.RULE,
)

/** 生成的发布清单 JSON 与 `SHA256SUMS.txt` 文本。 */
public data class GeneratedReleaseArtifacts(
    public val manifestJson: String,
    public val sha256SumsText: String,
)

/**
 * 基于 [CoreCompatibility.RULE] 与收集完毕的 APK 目录生成结构化 `release-manifest.json`
 * 以及对应的 `SHA256SUMS.txt`。
 */
public object ReleaseManifestGenerator {
    private val ABI_ORDER: List<String> = listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64", "universal")
    private val ABI_CODE_OFFSETS: Map<String, Long> =
        mapOf(
            "universal" to 0L,
            "armeabi-v7a" to 1L,
            "arm64-v8a" to 2L,
            "x86" to 3L,
            "x86_64" to 4L,
        )

    /** 扫描目录内 APK、计算校验值并构造清单与校验和，同时立即执行自检解析。 */
    public fun generate(input: ReleaseManifestGenerationInput): GeneratedReleaseArtifacts {
        val apkFiles: List<Path> =
            Files.list(input.distDir).use { stream ->
                stream
                    .filter { path -> path.isRegularFile() && path.extension == "apk" }
                    .sorted()
                    .collect(Collectors.toList())
            }
        val assets: List<ReleaseAssetManifestDto> =
            apkFiles
                .map { apkPath ->
                    val abi: String = detectAbi(apkPath.name)
                    val offset: Long = ABI_CODE_OFFSETS[abi] ?: 0L
                    ReleaseAssetManifestDto(
                        abi = abi,
                        fileName = apkPath.name,
                        sha256 = sha256Hex(apkPath),
                        sizeBytes = apkPath.fileSize(),
                        versionCode = input.baseVersionCode + offset,
                    )
                }.sortedBy { asset -> ABI_ORDER.indexOf(asset.abi).takeIf { it >= 0 } ?: Int.MAX_VALUE }
        require(assets.isNotEmpty()) { "目录 ${input.distDir} 中未找到任何 APK 文件" }

        val rule: CoreCompatibilityRule = input.compatibilityRule
        val dto =
            ReleaseManifestDto(
                schemaVersion = 1,
                channel = input.channel.trim().lowercase(),
                versionName = input.versionName.trim(),
                versionCode = input.baseVersionCode,
                tagName = input.tagName.trim(),
                commitSha = input.commitSha.trim(),
                publishedAt = input.publishedAt.trim(),
                releaseUrl = input.releaseUrl.trim(),
                releaseNotes = input.releaseNotes.trim(),
                coreCompatibility =
                    CoreCompatibilityManifestDto(
                        min = rule.minSupported.toString(),
                        max = rule.maxSupported.toString(),
                        excluded = rule.sortedExcludedTexts(),
                    ),
                assets = assets,
            )
        val manifestJson: String = ContractPrettyJson.encodeToString(ReleaseManifestDto.serializer(), dto) + "\n"
        checkNotNull(ReleaseManifestParser.parse(manifestJson)) {
            "生成的 release-manifest.json 未通过客户端解析自检"
        }

        val sha256Sums: String =
            assets
                .sortedBy(ReleaseAssetManifestDto::fileName)
                .joinToString(separator = "\n", postfix = "\n") { asset ->
                    "${asset.sha256}  ${asset.fileName}"
                }
        return GeneratedReleaseArtifacts(
            manifestJson = manifestJson,
            sha256SumsText = sha256Sums,
        )
    }

    private fun detectAbi(fileName: String): String {
        for (abi in ABI_ORDER) {
            if (fileName.contains("-$abi.") || fileName.contains("-$abi-")) {
                return abi
            }
        }
        error("无法从 APK 文件名识别目标 ABI：$fileName")
    }

    private fun sha256Hex(file: Path): String {
        val digest: MessageDigest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(file).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read: Int = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xFF) }
    }
}

/** 供 `:app:assembleReleaseDist` 调用的命令行入口。 */
public object ReleaseManifestGeneratorMain {
    @JvmStatic
    public fun main(args: Array<String>) {
        val parsed: Map<String, String> = parseArgs(args)
        val distDir: Path = Path.of(requireArg(parsed, "dist-dir"))
        val outputManifest: Path = Path.of(requireArg(parsed, "output-manifest"))
        val outputSha256Sums: Path? = parsed["output-sha256sums"]?.takeIf(String::isNotBlank)?.let(Path::of)

        val tagName: String = requireArg(parsed, "tag-name")
        val releaseUrl: String =
            parsed["release-url"]?.takeIf(String::isNotBlank)
                ?: parsed["repository"]?.takeIf(String::isNotBlank)?.let { repo ->
                    "https://github.com/$repo/releases/tag/$tagName"
                }
                ?: error("缺少必填参数 --release-url 或 --repository")
        val publishedAt: String =
            parsed["published-at"]?.takeIf(String::isNotBlank)
                ?: Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()

        val artifacts: GeneratedReleaseArtifacts =
            ReleaseManifestGenerator.generate(
                ReleaseManifestGenerationInput(
                    channel = requireArg(parsed, "channel"),
                    versionName = requireArg(parsed, "version-name"),
                    baseVersionCode = requireArg(parsed, "version-code").toLong(),
                    tagName = tagName,
                    commitSha = parsed["commit-sha"].orEmpty(),
                    publishedAt = publishedAt,
                    releaseUrl = releaseUrl,
                    releaseNotes = parsed["release-notes"].orEmpty(),
                    distDir = distDir,
                ),
            )
        outputManifest.parent?.let(Files::createDirectories)
        Files.writeString(outputManifest, artifacts.manifestJson)
        if (outputSha256Sums != null) {
            outputSha256Sums.parent?.let(Files::createDirectories)
            Files.writeString(outputSha256Sums, artifacts.sha256SumsText)
        }
    }

    private fun parseArgs(args: Array<String>): Map<String, String> {
        val result: MutableMap<String, String> = linkedMapOf()
        var index = 0
        while (index < args.size) {
            val token: String = args[index]
            require(token.startsWith("--")) { "非法参数：$token" }
            val key: String = token.removePrefix("--")
            val value: String = args.getOrNull(index + 1) ?: error("参数 --$key 缺少取值")
            result[key] = value
            index += 2
        }
        return result
    }

    private fun requireArg(
        map: Map<String, String>,
        key: String,
    ): String = map[key]?.takeIf(String::isNotBlank) ?: error("缺少必填参数 --$key")
}
