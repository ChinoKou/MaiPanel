package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

/**
 * 单份关联协议文档模型。
 *
 * @param name 协议显示名称。
 * @param spdxId SPDX 标识（可选）。
 * @param url 协议参考链接（可选）。
 * @param content 随包携带的协议全文（可选）。
 */
internal data class LicenseDocumentUi(
    val name: String,
    val spdxId: String?,
    val url: String?,
    val content: String?,
)

/** 许可详情与全文页状态。 */
internal sealed interface LicenseTextUiState {
    /** 正在读取。 */
    data object Loading : LicenseTextUiState

    /** 读取完成。 */
    data class Content(
        val libraryId: String,
        val name: String,
        val version: String?,
        val author: String?,
        val description: String?,
        val website: String?,
        val documents: List<LicenseDocumentUi>,
    ) : LicenseTextUiState

    /** 清单中未找到对应条目。 */
    data class Missing(
        val libraryId: String,
    ) : LicenseTextUiState
}
