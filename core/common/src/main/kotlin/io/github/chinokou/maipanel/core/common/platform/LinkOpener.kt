package io.github.chinokou.maipanel.core.common.platform

/** 打开网页链接的结果（docs/ARCHITECTURE.md §11.5）。 */
public enum class LinkResult {
    /** 已交给系统浏览器打开。 */
    Opened,

    /** 链接的 scheme 不受支持。 */
    Unsupported,

    /** 没有可以处理链接的浏览器。 */
    NoBrowser,
}

/**
 * 打开网页链接的能力（docs/ARCHITECTURE.md §11.5）。
 *
 * 接口在这里定义，实现放在 `core:ui`：`androidx.browser` 只由 `core:ui` 声明（R10）。
 * 只处理 `http` 与 `https`，其余链接返回 [LinkResult.Unsupported]。
 */
public fun interface LinkOpener {
    /** 打开 [url] 并返回结果。 */
    public fun open(url: String): LinkResult
}
