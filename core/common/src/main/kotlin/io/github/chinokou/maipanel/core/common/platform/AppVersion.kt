package io.github.chinokou.maipanel.core.common.platform

/**
 * 应用版本（docs/ARCHITECTURE.md §5.1）。
 *
 * @param name 版本名称，来自 `:app` 的 `BuildConfig.VERSION_NAME`。
 * @param code 构建号，来自 `:app` 的 `BuildConfig.VERSION_CODE`。
 */
public data class AppVersion(
    public val name: String,
    public val code: Long,
)
