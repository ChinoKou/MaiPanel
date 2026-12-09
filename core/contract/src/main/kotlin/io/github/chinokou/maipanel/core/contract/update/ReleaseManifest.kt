package io.github.chinokou.maipanel.core.contract.update

import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.CoreCompatibilitySummary
import io.github.chinokou.maipanel.core.common.update.UpdateApkAsset
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibilityRule
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

/**
 * GitHub Release 资产中随包发布的 `release-manifest.json` 传输模型。
 */
@Serializable
public data class ReleaseManifestDto(
    @SerialName("schemaVersion")
    public val schemaVersion: Int = 1,
    @SerialName("channel")
    public val channel: String = "",
    @SerialName("versionName")
    public val versionName: String = "",
    @SerialName("versionCode")
    public val versionCode: Long = 0L,
    @SerialName("tagName")
    public val tagName: String = "",
    @SerialName("commitSha")
    public val commitSha: String = "",
    @SerialName("publishedAt")
    public val publishedAt: String = "",
    @SerialName("releaseUrl")
    public val releaseUrl: String = "",
    @SerialName("releaseNotes")
    public val releaseNotes: String = "",
    @SerialName("coreCompatibility")
    public val coreCompatibility: CoreCompatibilityManifestDto = CoreCompatibilityManifestDto(),
    @SerialName("assets")
    public val assets: List<ReleaseAssetManifestDto> = emptyList(),
)

/** 发布清单中的 Core 兼容规则结构（范围 + 显式排除列表）。 */
@Serializable
public data class CoreCompatibilityManifestDto(
    @SerialName("min")
    public val min: String = "",
    @SerialName("max")
    public val max: String = "",
    @SerialName("excluded")
    public val excluded: List<String> = emptyList(),
)

/** 发布清单中的单个 APK 产物记录。 */
@Serializable
public data class ReleaseAssetManifestDto(
    @SerialName("abi")
    public val abi: String = "",
    @SerialName("fileName")
    public val fileName: String = "",
    @SerialName("sha256")
    public val sha256: String = "",
    @SerialName("sizeBytes")
    public val sizeBytes: Long = 0L,
    @SerialName("versionCode")
    public val versionCode: Long = 0L,
)

/** 经过结构、路径与校验值验证后的发布清单领域模型。 */
public data class ParsedReleaseManifest(
    public val channel: AppUpdateChannel,
    public val versionName: String,
    public val versionCode: Long,
    public val tagName: String,
    public val commitSha: String,
    public val publishedAt: String,
    public val releaseUrl: String,
    public val releaseNotes: String,
    public val coreCompatibility: CoreCompatibilityRule,
    public val assets: List<UpdateApkAsset>,
) {
    /** 转为供界面层使用的兼容规则摘要。 */
    public fun coreCompatibilitySummary(): CoreCompatibilitySummary =
        CoreCompatibilitySummary(
            minSupported = coreCompatibility.minSupported.toString(),
            maxSupported = coreCompatibility.maxSupported.toString(),
            excludedVersions = coreCompatibility.sortedExcludedTexts(),
        )

    /** 按设备支持 ABI 优先级挑选最佳 APK；若均未命中则回退 universal。 */
    public fun selectAssetForAbis(supportedAbis: List<String>): UpdateApkAsset? {
        val byAbi: Map<String, UpdateApkAsset> = assets.associateBy { asset -> asset.abi }
        for (abi in supportedAbis) {
            byAbi[abi]?.let { matched -> return matched }
        }
        return byAbi[UNIVERSAL_ABI]
    }

    public companion object {
        public const val UNIVERSAL_ABI: String = "universal"
    }
}

/**
 * `release-manifest.json` 严格解析与安全校验器。
 *
 * 第三方镜像源可能返回错误页面、过期缓存或被截断的内容；任何格式、SHA-256、
 * 文件名安全模式或版本规则不合法的响应均返回 null，由网络层自动切换至下一个源。
 */
public object ReleaseManifestParser {
    private val SHA256_HEX_REGEX: Regex = Regex("^[0-9a-f]{64}$")
    private val SAFE_APK_FILE_NAME_REGEX: Regex = Regex("^MaiPanel-[A-Za-z0-9._-]+\\.apk$")
    private val ALLOWED_ABIS: Set<String> = setOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64", "universal")

    /** 解析并验证清单 JSON；非法内容返回 null。 */
    public fun parse(rawJson: String): ParsedReleaseManifest? {
        val trimmed: String = rawJson.trim()
        if (!trimmed.startsWith("{")) {
            return null
        }
        val dto: ReleaseManifestDto =
            try {
                ContractJson.decodeFromString(ReleaseManifestDto.serializer(), trimmed)
            } catch (_: SerializationException) {
                return null
            } catch (_: IllegalArgumentException) {
                return null
            }
        if (dto.schemaVersion != 1) {
            return null
        }
        val channel: AppUpdateChannel =
            when (dto.channel.trim().lowercase()) {
                "stable" -> AppUpdateChannel.Stable
                "nightly" -> AppUpdateChannel.Nightly
                else -> return null
            }
        val versionName: String = dto.versionName.trim()
        if (AppReleaseVersion.parse(versionName) == null || dto.versionCode <= 0L) {
            return null
        }
        val tagName: String = dto.tagName.trim()
        if (tagName.isEmpty() || tagName.any { ch -> ch.isWhitespace() || ch == '/' || ch == '\\' }) {
            return null
        }
        val releaseUrl: String = dto.releaseUrl.trim()
        if (!releaseUrl.startsWith("https://github.com/")) {
            return null
        }
        val minCore: CoreVersion = CoreVersion.parse(dto.coreCompatibility.min) ?: return null
        val maxCore: CoreVersion = CoreVersion.parse(dto.coreCompatibility.max) ?: return null
        if (minCore > maxCore) {
            return null
        }
        val excludedCore: MutableSet<CoreVersion> = linkedSetOf()
        for (rawExcluded in dto.coreCompatibility.excluded) {
            val parsed: CoreVersion = CoreVersion.parse(rawExcluded) ?: return null
            excludedCore += parsed
        }
        val validAssets: List<UpdateApkAsset> =
            dto.assets.mapNotNull { asset ->
                val abi: String = asset.abi.trim()
                val fileName: String = asset.fileName.trim()
                val sha256: String = asset.sha256.trim().lowercase()
                if (abi !in ALLOWED_ABIS) return@mapNotNull null
                if (!SAFE_APK_FILE_NAME_REGEX.matches(fileName) || fileName.contains("..")) return@mapNotNull null
                if (!SHA256_HEX_REGEX.matches(sha256)) return@mapNotNull null
                if (asset.sizeBytes < 0L) return@mapNotNull null
                UpdateApkAsset(
                    abi = abi,
                    fileName = fileName,
                    sha256 = sha256,
                    sizeBytes = asset.sizeBytes,
                    versionCode = asset.versionCode.takeIf { it > 0L } ?: dto.versionCode,
                )
            }
        if (validAssets.isEmpty() || validAssets.size != dto.assets.size) {
            return null
        }
        return ParsedReleaseManifest(
            channel = channel,
            versionName = versionName,
            versionCode = dto.versionCode,
            tagName = tagName,
            commitSha = dto.commitSha.trim(),
            publishedAt = dto.publishedAt.trim(),
            releaseUrl = releaseUrl,
            releaseNotes = dto.releaseNotes.trim(),
            coreCompatibility =
                CoreCompatibilityRule(
                    minSupported = minCore,
                    maxSupported = maxCore,
                    excludedVersions = excludedCore,
                ),
            assets = validAssets,
        )
    }
}

/**
 * MaiPanel 应用版本号解析与比较器。
 *
 * 支持：
 * - 正式版：`MAJOR.MINOR.PATCH`
 * - 夜间构建版：`MAJOR.MINOR.PATCH-nightly.YYYYMMDD.<shortSha>`
 *
 * 同基线排序规则：`release < nightly`。
 */
public data class AppReleaseVersion(
    public val major: Int,
    public val minor: Int,
    public val patch: Int,
    public val stage: Stage,
    public val nightlyDate: Int = 0,
    public val nightlyCommit: String = "",
) : Comparable<AppReleaseVersion> {
    public enum class Stage(
        public val rank: Int,
    ) {
        Release(0),
        Nightly(1),
    }

    public val isNightly: Boolean
        get() = stage == Stage.Nightly

    override fun compareTo(other: AppReleaseVersion): Int {
        compareValuesBy(
            this,
            other,
            AppReleaseVersion::major,
            AppReleaseVersion::minor,
            AppReleaseVersion::patch,
            { version -> version.stage.rank },
            AppReleaseVersion::nightlyDate,
        ).let { result ->
            if (result != 0) return result
        }
        return nightlyCommit.compareTo(other.nightlyCommit)
    }

    public companion object {
        private val SEMVER_REGEX: Regex =
            Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$")
        private val NIGHTLY_REGEX: Regex =
            Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)-nightly\\.(\\d{8})\\.([0-9a-fA-F]{4,40})$")

        public fun parse(raw: String): AppReleaseVersion? {
            val trimmed: String = raw.trim()
            NIGHTLY_REGEX.matchEntire(trimmed)?.let { match ->
                val major: Int = match.groupValues[1].toIntOrNull() ?: return null
                val minor: Int = match.groupValues[2].toIntOrNull() ?: return null
                val patch: Int = match.groupValues[3].toIntOrNull() ?: return null
                val date: Int = match.groupValues[4].toIntOrNull() ?: return null
                val commit: String = match.groupValues[5].lowercase()
                return AppReleaseVersion(
                    major = major,
                    minor = minor,
                    patch = patch,
                    stage = Stage.Nightly,
                    nightlyDate = date,
                    nightlyCommit = commit,
                )
            }
            SEMVER_REGEX.matchEntire(trimmed)?.let { match ->
                val major: Int = match.groupValues[1].toIntOrNull() ?: return null
                val minor: Int = match.groupValues[2].toIntOrNull() ?: return null
                val patch: Int = match.groupValues[3].toIntOrNull() ?: return null
                return AppReleaseVersion(
                    major = major,
                    minor = minor,
                    patch = patch,
                    stage = Stage.Release,
                )
            }
            return null
        }

        /**
         * 判定远端版本是否比当前安装版本更新。
         *
         * 优先依据解析后的版本号顺序，同版本或同天 Nightly 进一步以 `versionCode` 比较，
         * 确保与 Android 系统安装器的版本升级规则保持一致。
         */
        public fun isRemoteNewer(
            currentVersionName: String,
            currentVersionCode: Long,
            remoteVersionName: String,
            remoteVersionCode: Long,
        ): Boolean {
            // 同一构建号或更旧构建号在 Android 上无法覆盖安装。
            if (remoteVersionCode <= currentVersionCode) {
                return false
            }
            val current: AppReleaseVersion? = parse(currentVersionName)
            val remote: AppReleaseVersion? = parse(remoteVersionName)
            if (current == null || remote == null) {
                return remoteVersionCode > currentVersionCode
            }
            val versionCmp: Int = remote.compareTo(current)
            return when {
                versionCmp > 0 -> true

                versionCmp == 0 -> remoteVersionCode > currentVersionCode

                // 同天不同 commit 的 Nightly 可能 commit 哈希字典序较小，但 versionCode 单调递增。
                current.isNightly &&
                    remote.isNightly &&
                    current.major == remote.major &&
                    current.minor == remote.minor &&
                    current.patch == remote.patch &&
                    current.nightlyDate == remote.nightlyDate -> true

                else -> false
            }
        }
    }
}
