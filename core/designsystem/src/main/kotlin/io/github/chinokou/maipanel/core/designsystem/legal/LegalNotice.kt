package io.github.chinokou.maipanel.core.designsystem.legal

/**
 * 许可条目的类别（docs/ARCHITECTURE.md §11.5）。
 *
 * 运行时库条目由设置模块在关于页合并，设计系统只提供字体与图标。
 */
public enum class LegalCategory {
    /** 运行时库。 */
    RuntimeLibrary,

    /** 字体。 */
    Font,

    /** 图标集。 */
    IconSet,
}

/**
 * 一条许可信息。
 *
 * @param category 类别。
 * @param name 名称，不写版本号。
 * @param licenseName 授权名称。
 * @param projectUrl 上游项目地址。
 * @param textAsset 授权文本在 assets 中的路径，不含 `assets/` 前缀。
 */
public data class LegalNotice(
    public val category: LegalCategory,
    public val name: String,
    public val licenseName: String,
    public val projectUrl: String,
    public val textAsset: String,
)

/** 设计系统随包分发的字体与图标的许可条目。 */
public val MaiLegalNotices: List<LegalNotice> =
    listOf(
        LegalNotice(
            category = LegalCategory.Font,
            name = "Departure Mono",
            licenseName = "SIL Open Font License 1.1",
            projectUrl = "https://github.com/rektdeckard/departure-mono",
            textAsset = "licenses/departure-mono-OFL.txt",
        ),
        LegalNotice(
            category = LegalCategory.Font,
            name = "JetBrains Mono",
            licenseName = "SIL Open Font License 1.1",
            projectUrl = "https://github.com/JetBrains/JetBrainsMono",
            textAsset = "licenses/jetbrains-mono-OFL.txt",
        ),
        LegalNotice(
            category = LegalCategory.IconSet,
            name = "Lucide",
            licenseName = "ISC License",
            projectUrl = "https://lucide.dev",
            textAsset = "licenses/lucide-ISC.txt",
        ),
    )
