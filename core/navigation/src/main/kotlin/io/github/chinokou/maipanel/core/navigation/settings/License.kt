package io.github.chinokou.maipanel.core.navigation.settings

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 开源许可页：按类别分组的条目（docs/ARCHITECTURE.md §10.2、§11.5）。 */
@Serializable
public data object License : Destination

/**
 * 许可全文页。
 *
 * @param textAsset 授权文本在 assets 中的路径，不含 `assets/` 前缀。
 */
@Serializable
public data class LicenseText(
    public val textAsset: String,
) : Destination
