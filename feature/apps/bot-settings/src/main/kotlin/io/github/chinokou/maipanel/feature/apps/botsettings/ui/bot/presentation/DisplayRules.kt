package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.form.model.FieldPath

/**
 * 一个页签的展示规则表（docs/ARCHITECTURE.md §11.8）。
 *
 * 全部与前端显示行为相关的特例只在这里声明；页面树生成器按本表产出页面、标题、顺序与字段归属。
 * 规则直接引用 schema 的分区名与字段路径，生成器负责校验存在性，规则失效由测试暴露。
 * 每个页签各持一份规则，隐藏字段只影响所属页签。
 */
internal data class DisplayRules(
    /** 不显示也不参与提交的字段路径；字段值仍留在表单里，不修改就不会写入。 */
    val hiddenFields: Set<FieldPath> = emptySet(),
    /** 不进入导航的分区名。 */
    val hiddenSections: Set<String> = emptySet(),
    /** 覆盖分区、根页面与分支节点标题，键是分区名。 */
    val sectionLabelOverrides: Map<String, String> = emptyMap(),
    /** 覆盖二级页标题，键是“分区.嵌套字段”路径。 */
    val subpageLabelOverrides: Map<String, String> = emptyMap(),
    /** 覆盖页面顺序，键是分区名；未覆盖的按 schema 的 `uiOrder`。 */
    val orderOverrides: Map<String, Int> = emptyMap(),
)

/** 把点分路径转成字段路径。 */
internal fun fieldPath(path: String): FieldPath = FieldPath(path.split('.'))
