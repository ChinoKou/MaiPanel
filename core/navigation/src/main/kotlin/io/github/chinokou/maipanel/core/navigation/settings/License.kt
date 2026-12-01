package io.github.chinokou.maipanel.core.navigation.settings

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 开源许可页：按类别分组的条目（docs/ARCHITECTURE.md §11.5）。 */
@Serializable
public data object License : Destination

/**
 * 许可详情与全文页。
 *
 * @param libraryId AboutLibraries 清单内的条目唯一标识（`uniqueId`）。
 */
@Serializable
public data class LicenseText(
    public val libraryId: String,
) : Destination
