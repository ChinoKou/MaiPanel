package io.github.chinokou.maipanel.core.navigation.search

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * 供首页全局搜索消费的可导航条目注册规范（docs/ARCHITECTURE.md §10.1）。
 *
 * 设置模块、系统能力或应用模块可通过 Hilt `@IntoSet` 登记额外快捷入口，使首页搜索聚焦真实功能
 * 页面与实例，彻底移除开发者 HTTP 端点占位。
 */
public data class GlobalSearchSource(
    public val id: String,
    @param:StringRes public val titleRes: Int,
    @param:StringRes public val subtitleRes: Int = 0,
    public val icon: MaiIconRef,
    @param:ArrayRes public val keywordsRes: Int = 0,
    public val destination: Destination,
    public val groupLabelRes: Int = 0,
)
