package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.form.model.FieldPath

/**
 * 页签页面的路径索引（docs/ARCHITECTURE.md §11.8）。
 *
 * 把分区内的修改路径按最长匹配落到 `writeScopes`：`chat.reply_timing.*` 落到回复频率页，
 * `chat.reply_style.*` 落到如何发言页，`chat` 根字段落到聊天设置页。
 */
internal class PathIndex(
    pages: List<DisplayPage>,
) {
    private val scopes: List<ScopeEntry> =
        pages.flatMap { page ->
            page.writeScopes.map { scope -> ScopeEntry(page = page, scope = scope) }
        }

    /** 一个完整字段路径所属的页面标识；路径不属于任何页面时为 null。 */
    fun pageIdOf(path: FieldPath): String? {
        val section: String = path.segments.firstOrNull() ?: return null
        return pageIdOf(section = section, segments = path.segments.drop(1))
    }

    /** 一个分区内路径所属的页面标识；按最长写出范围匹配。 */
    fun pageIdOf(
        section: String,
        segments: List<String>,
    ): String? =
        scopes
            .asSequence()
            .filter { entry -> entry.scope.section == section && entry.scope.covers(segments) }
            .maxByOrNull { entry -> entry.scope.path.size }
            ?.page
            ?.id

    /** 各分区修改路径投影出的脏页面集合。 */
    fun dirtyPageIds(modifiedPathsBySection: Map<String, List<FieldPath>>): Set<String> =
        modifiedPathsBySection.values
            .flatten()
            .mapNotNull { path -> pageIdOf(path) }
            .toSet()

    /** 某个分区里属于 [page] 的修改路径，按表单字段顺序。 */
    fun modifiedPathsOn(
        page: DisplayPage,
        paths: List<FieldPath>,
    ): List<FieldPath> = paths.filter { path -> pageIdOf(path) == page.id }

    private data class ScopeEntry(
        val page: DisplayPage,
        val scope: WriteScope,
    )
}
