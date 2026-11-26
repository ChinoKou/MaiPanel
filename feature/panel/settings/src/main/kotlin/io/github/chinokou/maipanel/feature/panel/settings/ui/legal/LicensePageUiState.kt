package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

/**
 * 许可页的一条条目。
 *
 * @param name 名称，不写版本号。
 * @param licenseName 授权名称。
 * @param textAsset 授权文本在 assets 中的路径。
 */
internal data class LegalEntryUi(
    val name: String,
    val licenseName: String,
    val textAsset: String,
)

/**
 * 许可页的状态（docs/ARCHITECTURE.md §11.5）。
 *
 * @param runtime 运行时库，按许可分组并给出构件数量。
 * @param fonts 字体。
 * @param icons 图标集。
 * @param loadFailed 运行时清单或授权文本读取失败。
 */
internal data class LicensePageUiState(
    val runtime: List<LegalEntryUi> = emptyList(),
    val fonts: List<LegalEntryUi> = emptyList(),
    val icons: List<LegalEntryUi> = emptyList(),
    val loadFailed: Boolean = false,
)
