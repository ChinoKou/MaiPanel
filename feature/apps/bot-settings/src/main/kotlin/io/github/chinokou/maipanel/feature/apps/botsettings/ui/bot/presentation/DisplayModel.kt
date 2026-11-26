package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.form.model.FieldPath

/** 展示节点的种类（docs/ARCHITECTURE.md §11.8）。 */
internal enum class DisplayPageKind {
    /** 一个顶层分区的根页面。 */
    SectionPage,

    /** 分区内子对象页面，由 `uiUseSubTabs` 与类型为对象的嵌套条目生成。 */
    NestedSubpage,

    /** 按 `uiParent` 挂在某个顶层分区下的子分区页面。 */
    GroupPage,

    /** 不来自 schema 的固定页面：源文件编辑与共享组。 */
    SpecialPage,

    /** 导航分支节点：只负责展开与收起，不承载字段与写出范围。 */
    Branch,
}

/**
 * 页面写出范围：一个分区内的一段路径。
 *
 * [path] 为空表示覆盖整个分区；非空表示只覆盖该路径下的字段。路径匹配按最长前缀归属页面，
 * 因此根页面注册的“分区根”范围不会吸走子页面范围内的字段。
 */
internal data class WriteScope(
    val section: String,
    val path: List<String> = emptyList(),
) {
    /** 该范围是否覆盖分区内的 [segments] 路径。 */
    fun covers(segments: List<String>): Boolean = segments.size >= path.size && segments.subList(0, path.size) == path
}

/** 本页渲染的一个字段；写入仍指向 [path] 所指的分区与路径。 */
internal data class DisplayField(
    val path: FieldPath,
)

/**
 * 一个展示节点：页面或导航分支。
 *
 * [label] 由 schema 的 `uiRootSubLabel`、`uiSubLabel`、`uiLabel`、`classDoc` 与规则表生成；
 * [id] 在所属页签内唯一，供导航高亮、自动定位与测试使用。固定页面没有 schema 标题，[label] 为空串，
 * 由页签标题承担这一层的文案。分支节点没有写出范围与字段，只负责展开。
 */
internal data class DisplayPage(
    val id: String,
    val kind: DisplayPageKind,
    val label: String = "",
    val writeScopes: List<WriteScope> = emptyList(),
    val fields: List<DisplayField> = emptyList(),
    val children: List<DisplayPage> = emptyList(),
) {
    /** 本页的主分区；分支节点与固定页面没有。 */
    val primarySection: String?
        get() = writeScopes.firstOrNull()?.section

    /** 本页及其全部子页，按深度优先顺序排列。 */
    fun depthFirst(): List<DisplayPage> = listOf(this) + children.flatMap { child -> child.depthFirst() }
}

/** 按标识在页面列表里找从根到目标的路径；找不到时为空。 */
internal fun findPagePath(
    pages: List<DisplayPage>,
    pageId: String,
): List<DisplayPage> = pages.firstNotNullOfOrNull { page -> page.pathTo(pageId) }.orEmpty()

private fun DisplayPage.pathTo(targetId: String): List<DisplayPage>? {
    if (id == targetId) {
        return listOf(this)
    }
    children.forEach { child ->
        child.pathTo(targetId)?.let { path -> return listOf(this) + path }
    }
    return null
}
