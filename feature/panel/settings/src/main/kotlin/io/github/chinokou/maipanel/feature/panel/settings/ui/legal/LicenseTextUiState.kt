package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

/** 许可全文页的状态。 */
internal sealed interface LicenseTextUiState {
    /** 正在读取。 */
    data object Loading : LicenseTextUiState

    /** 读取完成。 */
    data class Content(
        val text: String,
    ) : LicenseTextUiState

    /** assets 中没有这份授权文本；属于本机文件缺失，不按网络错误展示（docs/ARCHITECTURE.md §11.6）。 */
    data class Missing(
        val textAsset: String,
    ) : LicenseTextUiState
}
