package io.github.chinokou.maipanel.core.navigation

import kotlinx.serialization.Serializable

/** 测试用的 NavKey 层级：实现 `Destination` 的模块可以是独立编译单元。 */
internal interface TestDestination : Destination

/** 起始顶层。 */
@Serializable
internal data object Home : TestDestination

/** 功能目录顶层。 */
@Serializable
internal data object Catalog : TestDestination

/** 设置顶层。 */
@Serializable
internal data object SettingsTop : TestDestination

/** 普通详情。 */
@Serializable
internal data class Detail(
    val id: String,
) : TestDestination

/** 对话框条目。 */
@Serializable
internal data object OverlayDialog : TestDestination, OverlayDestination

/** 底部面板条目。 */
@Serializable
internal data object OverlaySheet : TestDestination, BottomSheetDestination
