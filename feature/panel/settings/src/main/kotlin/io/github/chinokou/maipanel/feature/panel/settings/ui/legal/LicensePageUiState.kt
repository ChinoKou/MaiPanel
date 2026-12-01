package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

/**
 * 开源许可页的单条依赖或资源条目。
 *
 * @param libraryId 条目唯一标识（AboutLibraries `uniqueId`）。
 * @param name 展示名称。
 * @param version 版本号，无版本时为空。
 * @param author 作者或维护组织名，缺省时为空。
 * @param licenseName 授权协议名称。
 */
internal data class LegalEntryUi(
    val libraryId: String,
    val name: String,
    val version: String?,
    val author: String?,
    val licenseName: String,
)

/**
 * 开源许可清单页状态（docs/ARCHITECTURE.md §11.5）。
 *
 * @param assets 形象资源（含麦麦形象）、字体与矢量图标集。
 * @param nativeLibs 内嵌原生网络组件（含 EasyTier）。
 * @param runtime 构建期自动采集的运行时开源库。
 * @param loadFailed 清单读取失败标记。
 */
internal data class LicensePageUiState(
    val assets: List<LegalEntryUi> = emptyList(),
    val nativeLibs: List<LegalEntryUi> = emptyList(),
    val runtime: List<LegalEntryUi> = emptyList(),
    val loadFailed: Boolean = false,
)
