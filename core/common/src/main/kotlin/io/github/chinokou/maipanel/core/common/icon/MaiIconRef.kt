package io.github.chinokou.maipanel.core.common.icon

/**
 * 设计系统图标的稳定标识（docs/ARCHITECTURE.md §11.4）。
 *
 * 标识只描述用哪一个图标，矢量数据由 `core:designsystem` 的图标集按标识给出。标识放在
 * `core:common`，`core:navigation` 的能力区域描述才能在不依赖 `core:designsystem` 的前提下
 * 携带图标。
 *
 * @param id 图标标识，取值来自 `core:designsystem/src/main/icons/` 的源文件名。
 */
@JvmInline
public value class MaiIconRef(
    public val id: String,
) {
    init {
        require(id.isNotBlank()) { "图标标识不能为空" }
    }
}
