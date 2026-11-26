package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.form.model.FieldPath

/** 四个组合页的稳定标识；同时是导航页面标识（docs/ARCHITECTURE.md §11.8）。 */
internal enum class ComposedPageId(
    val value: String,
) {
    /** 身份与人格。 */
    Identity("identity"),

    /** 聊天与回复。 */
    Chat("chat"),

    /** 记忆与学习。 */
    Memory("memory"),

    /** 消息与显示。 */
    Messages("messages"),
}

/**
 * 一个组合页的静态结构：分区、块、字段组与排除表。
 *
 * 只描述「有哪些块、块里有哪些字段、字段用什么表面」，列宽、颜色与间距由页面 Composable 决定。
 */
internal data class ComposedPageSpec(
    val pageId: ComposedPageId,
    val tabId: String,
    /** 提交单元顺序：每个顶层分区一个单元。 */
    val sections: List<String>,
    val blocks: List<ComposedBlockSpec>,
    val exclusions: List<ComposedExclusion> = emptyList(),
) {
    /** 本页声明的写出范围，与 [sections] 一一对应。 */
    val writeScopes: List<WriteScope> = sections.map { section -> WriteScope(section = section) }

    /** 本页声明的全部字段路径，按块与组的顺序。 */
    val declaredPaths: List<FieldPath> =
        blocks.flatMap { block -> block.groups.flatMap { group -> group.paths } }

    /** 路径归属查询用的集合；构造时生成一次。 */
    val declaredPathSet: Set<FieldPath> = declaredPaths.toSet()

    /** 路径是否属于本页声明的字段集合。 */
    fun owns(path: FieldPath): Boolean = path in declaredPathSet

    /** 路径所在的块；路径不属于本页时为 null。 */
    fun blockOf(path: FieldPath): ComposedBlockSpec? = blocks.firstOrNull { block -> block.groups.any { group -> path in group.paths } }

    /** 分区在页面上的第一个块；分区不在本页时为 null。 */
    fun firstBlockOf(section: String): ComposedBlockSpec? =
        blocks.firstOrNull { block -> block.groups.any { group -> group.section == section } }

    /** 从一组字段里取出被排除前缀命中的那些，供覆盖测试比较。 */
    fun excludedPathsWithin(paths: Set<FieldPath>): Set<FieldPath> =
        paths.filterTo(mutableSetOf()) { path ->
            exclusions.any { exclusion -> path.segments.startsWithSegments(exclusion.prefix) }
        }
}

/** 组合页的块种类。 */
internal enum class ComposedBlockKind {
    /** 常显块。 */
    Fields,

    /** 折叠块，默认收起，块头显示字段数与状态点。 */
    Fold,
}

/** 组合页的一个块：卡片或折叠块。 */
internal data class ComposedBlockSpec(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int? = null,
    val kind: ComposedBlockKind = ComposedBlockKind.Fields,
    val groups: List<ComposedFieldGroup>,
) {
    /** 块内声明的全部字段路径。 */
    val paths: List<FieldPath> = groups.flatMap { group -> group.paths }

    /** 块内涉及的分区，按字段组顺序。 */
    val sections: List<String> = groups.map { group -> group.section }.distinct()
}

/** 块内的一个字段组：同一分区的若干字段，用同一种表面渲染。 */
internal data class ComposedFieldGroup(
    val section: String,
    val paths: List<FieldPath>,
    val surface: ComposedFieldSurface = ComposedFieldSurface.Form,
)

/** 字段在页面上的渲染表面。 */
internal sealed interface ComposedFieldSurface {
    /** 交给 `MaiForm` 的字段过滤器渲染。 */
    data object Form : ComposedFieldSurface

    /** 页内直接编辑的多行文本。 */
    data class InlineText(
        val minLines: Int,
    ) : ComposedFieldSurface
}

/** 不进本页的字段；前缀会展开到本页分区内的全部字段。 */
internal data class ComposedExclusion(
    /** 字段路径的前缀段。 */
    val prefix: List<String>,
    /** 不进入本页的原因。 */
    val reason: String,
)

private fun List<String>.startsWithSegments(prefix: List<String>): Boolean = size >= prefix.size && subList(0, prefix.size) == prefix
