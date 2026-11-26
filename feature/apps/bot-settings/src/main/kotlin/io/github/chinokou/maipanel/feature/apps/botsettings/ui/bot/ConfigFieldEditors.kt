package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.form.ui.FormFieldEditor

/**
 * 配置模块注册的专用字段编辑器（docs/ARCHITECTURE.md §11.8 第 2 条）。
 *
 * 未列出的字段走通用控件；对象列表与键值对由 `core:form` 的通用编辑器覆盖。
 */
internal fun configFieldEditors(): Map<String, FormFieldEditor> =
    mapOf(
        "personality.profiles" to PersonalityProfilesEditor,
        "bot.alias_names" to StringListConfigEditor,
        "expression.learning_list" to LearningRulesEditor,
        "jargon.learning_list" to LearningRulesEditor,
        "a_memorix.filter.chats" to StringListConfigEditor,
    )
