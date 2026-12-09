package io.github.chinokou.maipanel.convention

import org.gradle.api.Project

/** 目标 Android ABI 列表，顺序同时决定多包 `versionCode` 末位编号。 */
public val MAIPANEL_TARGET_ABIS: List<String> =
    listOf(
        "armeabi-v7a",
        "arm64-v8a",
        "x86",
        "x86_64",
    )

private val ABI_CODE_MAP: Map<String, Int> =
    mapOf(
        "armeabi-v7a" to 1,
        "arm64-v8a" to 2,
        "x86" to 3,
        "x86_64" to 4,
    )

private val SEMVER_PATTERN: Regex =
    Regex("^(\\d+)\\.(\\d+)\\.(\\d+)$")

private val NIGHTLY_PATTERN: Regex =
    Regex("^(\\d+)\\.(\\d+)\\.(\\d+)-nightly\\.(\\d{8})\\.([0-9a-fA-F]{4,40})$")

private const val MAX_MAJOR: Int = 20
private const val MAX_MINOR: Int = 99
private const val MAX_PATCH: Int = 99
private const val MAX_NIGHTLY_SEQUENCE: Int = 999
private const val MAJOR_MULTIPLIER: Int = 100_000_000
private const val MINOR_MULTIPLIER: Int = 1_000_000
private const val PATCH_MULTIPLIER: Int = 10_000
private const val STAGE_MULTIPLIER: Int = 10

/** 当前构建已校验的应用版本规格，避免多处重复解析版本名与 Nightly 序号。 */
public data class AppVersionSpec(
    public val versionName: String,
    public val nightlySequence: Int,
    public val baseVersionCode: Int,
) {
    /** 计算指定 ABI（`null` 表示 universal）对应的单调递增 `versionCode`。 */
    public fun versionCodeFor(abi: String?): Int =
        computeAppVersionCode(
            versionName = versionName,
            abi = abi,
            nightlySequence = nightlySequence,
        )
}

/** 一次性解析并校验当前构建的应用版本名、Nightly 序号与基准 `versionCode`。 */
public fun Project.resolveAppVersionSpec(): AppVersionSpec {
    val nightlySequence: Int = resolveNightlySequence()
    val overrideName: String? =
        providers
            .gradleProperty("maipanel.versionName")
            .orNull
            ?.trim()
            ?.removePrefix("v")
            ?.takeIf { value -> value.isNotEmpty() }
    val versionName: String = overrideName ?: catalogVersion("appVersionName").trim()
    val baseVersionCode: Int =
        computeAppVersionCode(
            versionName = versionName,
            abi = null,
            nightlySequence = nightlySequence,
        )
    return AppVersionSpec(
        versionName = versionName,
        nightlySequence = nightlySequence,
        baseVersionCode = baseVersionCode,
    )
}

/**
 * 解析当前构建使用的应用版本名（docs/ARCHITECTURE.md R9）。
 *
 * 发版工作流可通过 `-Pmaipanel.versionName=...` 覆盖（自动去除可选 `v` 前缀），
 * 未传参时统一读取 `gradle/libs.versions.toml` 中的 `appVersionName`。
 */
public fun Project.resolveAppVersionName(): String = resolveAppVersionSpec().versionName

/**
 * 解析 Nightly 构建的递增序号（`-Pmaipanel.nightlySeq=<1..999>`），缺省为 `1`。
 */
public fun Project.resolveNightlySequence(): Int {
    val raw: String =
        providers
            .gradleProperty("maipanel.nightlySeq")
            .orNull
            ?.trim()
            .orEmpty()
    if (raw.isEmpty()) {
        return 1
    }
    val parsed: Int =
        raw.toIntOrNull()
            ?: error("无效的 maipanel.nightlySeq：$raw，应为 1..$MAX_NIGHTLY_SEQUENCE 的整数")
    require(parsed in 1..MAX_NIGHTLY_SEQUENCE) {
        "maipanel.nightlySeq 超出范围（1..$MAX_NIGHTLY_SEQUENCE）：$parsed"
    }
    return parsed
}

/**
 * 根据语义化版本号、Nightly 序号与目标 ABI 计算单调递增的 Android `versionCode`。
 *
 * 编码公式：`MAJOR * 100_000_000 + MINOR * 1_000_000 + PATCH * 10_000 + stageCode * 10 + abiCode`
 * - `stageCode`：正式版为 `0`，发布在正式版之后的 `nightly` 为 `1..999`（`nightlySequence`）；
 * - `abiCode`：`universal`（null）为 `0`，`armeabi-v7a` 为 `1`，`arm64-v8a` 为 `2`，`x86` 为 `3`，`x86_64` 为 `4`。
 */
public fun computeAppVersionCode(
    versionName: String,
    abi: String? = null,
    nightlySequence: Int = 1,
): Int {
    val trimmed: String = versionName.trim()
    val abiCode: Int =
        if (abi == null) {
            0
        } else {
            ABI_CODE_MAP[abi] ?: error("未知目标 ABI：$abi")
        }

    val nightlyMatch: MatchResult? = NIGHTLY_PATTERN.matchEntire(trimmed)
    if (nightlyMatch != null) {
        val major: Int = nightlyMatch.groupValues[1].toInt()
        val minor: Int = nightlyMatch.groupValues[2].toInt()
        val patch: Int = nightlyMatch.groupValues[3].toInt()
        validateBaseSegments(major = major, minor = minor, patch = patch, versionName = trimmed)
        require(nightlySequence in 1..MAX_NIGHTLY_SEQUENCE) {
            "Nightly 序号超出范围（1..$MAX_NIGHTLY_SEQUENCE）：$nightlySequence"
        }
        return major * MAJOR_MULTIPLIER +
            minor * MINOR_MULTIPLIER +
            patch * PATCH_MULTIPLIER +
            nightlySequence * STAGE_MULTIPLIER +
            abiCode
    }

    val match: MatchResult =
        SEMVER_PATTERN.matchEntire(trimmed)
            ?: error(
                "无效的应用版本号：$trimmed，应符合 MAJOR.MINOR.PATCH 或 MAJOR.MINOR.PATCH-nightly.YYYYMMDD.<shortSha>",
            )
    val major: Int = match.groupValues[1].toInt()
    val minor: Int = match.groupValues[2].toInt()
    val patch: Int = match.groupValues[3].toInt()
    validateBaseSegments(major = major, minor = minor, patch = patch, versionName = trimmed)

    return major * MAJOR_MULTIPLIER +
        minor * MINOR_MULTIPLIER +
        patch * PATCH_MULTIPLIER +
        abiCode
}

private fun validateBaseSegments(
    major: Int,
    minor: Int,
    patch: Int,
    versionName: String,
) {
    require(major in 0..MAX_MAJOR) { "版本号主版本段超出范围（0..$MAX_MAJOR）：$versionName" }
    require(minor in 0..MAX_MINOR) { "版本号次版本段超出范围（0..$MAX_MINOR）：$versionName" }
    require(patch in 0..MAX_PATCH) { "版本号修订段超出范围（0..$MAX_PATCH）：$versionName" }
}
