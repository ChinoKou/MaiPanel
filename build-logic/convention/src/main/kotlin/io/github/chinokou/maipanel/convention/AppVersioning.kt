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
    Regex("^(\\d+)\\.(\\d+)\\.(\\d+)(?:-(alpha|beta|rc)\\.(\\d+))?$")

private const val MAX_MAJOR: Int = 209
private const val MAX_MINOR: Int = 99
private const val MAX_PATCH: Int = 99
private const val MAX_PRE_RELEASE_NUMBER: Int = 29
private const val MAJOR_MULTIPLIER: Int = 10_000_000
private const val MINOR_MULTIPLIER: Int = 100_000
private const val PATCH_MULTIPLIER: Int = 1_000
private const val STAGE_MULTIPLIER: Int = 10
private const val STAGE_BETA_BASE: Int = 30
private const val STAGE_RC_BASE: Int = 60
private const val STAGE_RELEASE: Int = 99

/**
 * 解析当前构建使用的应用版本名（docs/ARCHITECTURE.md R9）。
 *
 * CI 推送标签发版时可通过 `-Pmaipanel.versionName=...` 覆盖（自动去除可选 `v` 前缀），
 * 未传参时统一读取 `gradle/libs.versions.toml` 中的 `appVersionName`。
 */
public fun Project.resolveAppVersionName(): String {
    val overrideName: String? =
        providers
            .gradleProperty("maipanel.versionName")
            .orNull
            ?.trim()
            ?.removePrefix("v")
            ?.takeIf { value -> value.isNotEmpty() }
    val resolved: String = overrideName ?: catalogVersion("appVersionName").trim()
    // 在配置阶段校验格式与数值边界，避免生成非法 versionCode。
    computeAppVersionCode(versionName = resolved, abi = null)
    return resolved
}

/**
 * 根据语义化版本号与目标 ABI 计算单调递增的 Android `versionCode`。
 *
 * 编码公式：`MAJOR * 10_000_000 + MINOR * 100_000 + PATCH * 1_000 + stageCode * 10 + abiCode`
 * - `stageCode`：`alpha.N` 为 `1..29`，`beta.N` 为 `31..59`，`rc.N` 为 `61..89`，正式版为 `99`；
 * - `abiCode`：`universal`（null）为 `0`，`armeabi-v7a` 为 `1`，`arm64-v8a` 为 `2`，`x86` 为 `3`，`x86_64` 为 `4`。
 */
public fun computeAppVersionCode(
    versionName: String,
    abi: String? = null,
): Int {
    val match: MatchResult =
        SEMVER_PATTERN.matchEntire(versionName.trim())
            ?: error("无效的应用版本号：$versionName，应符合 MAJOR.MINOR.PATCH 或附带 -alpha.N/-beta.N/-rc.N")
    val major: Int = match.groupValues[1].toInt()
    val minor: Int = match.groupValues[2].toInt()
    val patch: Int = match.groupValues[3].toInt()
    val preTag: String = match.groupValues[4]
    val preNumText: String = match.groupValues[5]

    require(major in 0..MAX_MAJOR) { "版本号主版本段超出范围（0..$MAX_MAJOR）：$versionName" }
    require(minor in 0..MAX_MINOR) { "版本号次版本段超出范围（0..$MAX_MINOR）：$versionName" }
    require(patch in 0..MAX_PATCH) { "版本号修订段超出范围（0..$MAX_PATCH）：$versionName" }

    val stageCode: Int =
        if (preTag.isEmpty()) {
            STAGE_RELEASE
        } else {
            val preNum: Int = preNumText.toInt()
            require(preNum in 1..MAX_PRE_RELEASE_NUMBER) {
                "预发布序号超出范围（1..$MAX_PRE_RELEASE_NUMBER）：$versionName"
            }
            when (preTag) {
                "alpha" -> preNum
                "beta" -> STAGE_BETA_BASE + preNum
                "rc" -> STAGE_RC_BASE + preNum
                else -> error("未知预发布标识：$preTag")
            }
        }

    val abiCode: Int =
        if (abi == null) {
            0
        } else {
            ABI_CODE_MAP[abi] ?: error("未知目标 ABI：$abi")
        }

    return major * MAJOR_MULTIPLIER +
        minor * MINOR_MULTIPLIER +
        patch * PATCH_MULTIPLIER +
        stageCode * STAGE_MULTIPLIER +
        abiCode
}
