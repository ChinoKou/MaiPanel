package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.config.R

/**
 * 四个常用页签的组合页规格（docs/ARCHITECTURE.md §11.8）。
 *
 * 字段路径直接取自 schema；未进入页面的字段在 [ComposedPageSpec.exclusions] 写明原因，
 * 覆盖测试核对「声明 ∪ 排除 ∪ 全局隐藏」等于该页分区经 `formFieldsOf` 得到的全部字段。
 */
internal object ComposedPages {
    /** 身份与人格。 */
    val Identity: ComposedPageSpec =
        ComposedPageSpec(
            pageId = ComposedPageId.Identity,
            tabId = "common.identity",
            sections = listOf("bot", "personality", "chat"),
            blocks =
                listOf(
                    fields(
                        id = "name",
                        titleRes = R.string.config_bot_composed_identity_name_title,
                        subtitleRes = R.string.config_bot_composed_identity_name_subtitle,
                        formGroup("bot", "bot.nickname"),
                        formGroup("bot", "bot.alias_names"),
                    ),
                    fields(
                        id = "persona",
                        titleRes = R.string.config_bot_composed_identity_persona_title,
                        subtitleRes = R.string.config_bot_composed_identity_persona_subtitle,
                        inlineText("personality", "personality.personality", minLines = 5),
                        inlineText("personality", "personality.behavior_style", minLines = 4),
                        inlineText("personality", "personality.reply_style", minLines = 4),
                    ),
                    fields(
                        id = "prompt",
                        titleRes = R.string.config_bot_composed_identity_prompt_title,
                        subtitleRes = R.string.config_bot_composed_identity_prompt_subtitle,
                        inlineText("chat", "chat.reply_style.group_chat_prompt", minLines = 6),
                        inlineText("chat", "chat.reply_style.private_chat_prompts", minLines = 5),
                        formGroup("chat", "chat.reply_style.chat_prompts"),
                    ),
                ),
            exclusions =
                listOf(
                    exclusion("personality.selected_profile", ONLY_ALL_SETTINGS_REASON),
                    exclusion("personality.profiles", ONLY_ALL_SETTINGS_REASON),
                    exclusion("personality.multiple_reply_style", ONLY_ALL_SETTINGS_REASON),
                    exclusion("personality.multiple_probability", ONLY_ALL_SETTINGS_REASON),
                    exclusion("chat.enable_reply_at", IN_CHAT_PAGE_REASON),
                    exclusion("chat.max_context_size", IN_CHAT_PAGE_REASON),
                    exclusion("chat.max_private_context_size", IN_CHAT_PAGE_REASON),
                    exclusion("chat.reply_timing.mentioned_bot_reply", IN_CHAT_PAGE_REASON),
                    exclusion("chat.reply_timing.inevitable_at_reply", IN_CHAT_PAGE_REASON),
                    exclusion("chat.reply_timing.talk_value", IN_CHAT_PAGE_REASON),
                    exclusion("chat.reply_timing.message_debounce_mode", IN_CHAT_PAGE_REASON),
                    exclusion("chat.reply_timing.private_message_debounce_mode", IN_CHAT_PAGE_REASON),
                    exclusion("chat.reply_style.group_quote_frequency", IN_CHAT_PAGE_REASON),
                    exclusion("chat.reply_style.private_quote_frequency", IN_CHAT_PAGE_REASON),
                ) + CHAT_ALL_ONLY_EXCLUSIONS,
        )

    /** 聊天与回复。 */
    val Chat: ComposedPageSpec =
        ComposedPageSpec(
            pageId = ComposedPageId.Chat,
            tabId = "common.chat",
            sections = listOf("chat"),
            blocks =
                listOf(
                    fields(
                        id = "behavior",
                        titleRes = R.string.config_bot_composed_chat_behavior_title,
                        subtitleRes = R.string.config_bot_composed_chat_behavior_subtitle,
                        formGroup("chat", "chat.enable_reply_at"),
                        formGroup(
                            "chat",
                            "chat.reply_timing.mentioned_bot_reply",
                            "chat.reply_timing.inevitable_at_reply",
                        ),
                    ),
                    fields(
                        id = "context",
                        titleRes = R.string.config_bot_composed_chat_context_title,
                        subtitleRes = R.string.config_bot_composed_chat_context_subtitle,
                        formGroup(
                            "chat",
                            "chat.max_context_size",
                            "chat.max_private_context_size",
                        ),
                    ),
                    fields(
                        id = "frequency",
                        titleRes = R.string.config_bot_composed_chat_frequency_title,
                        subtitleRes = R.string.config_bot_composed_chat_frequency_subtitle,
                        formGroup("chat", "chat.reply_timing.talk_value"),
                    ),
                    fields(
                        id = "debounce",
                        titleRes = R.string.config_bot_composed_chat_debounce_title,
                        subtitleRes = R.string.config_bot_composed_chat_debounce_subtitle,
                        formGroup(
                            "chat",
                            "chat.reply_timing.message_debounce_mode",
                            "chat.reply_timing.private_message_debounce_mode",
                        ),
                    ),
                    fields(
                        id = "quote",
                        titleRes = R.string.config_bot_composed_chat_quote_title,
                        subtitleRes = R.string.config_bot_composed_chat_quote_subtitle,
                        formGroup(
                            "chat",
                            "chat.reply_style.group_quote_frequency",
                            "chat.reply_style.private_quote_frequency",
                        ),
                    ),
                ),
            exclusions =
                CHAT_ALL_ONLY_EXCLUSIONS +
                    listOf(
                        exclusion("chat.reply_style.group_chat_prompt", IN_IDENTITY_PAGE_REASON),
                        exclusion("chat.reply_style.private_chat_prompts", IN_IDENTITY_PAGE_REASON),
                        exclusion("chat.reply_style.chat_prompts", IN_IDENTITY_PAGE_REASON),
                    ),
        )

    /** 记忆与学习。 */
    val Memory: ComposedPageSpec =
        ComposedPageSpec(
            pageId = ComposedPageId.Memory,
            tabId = "common.memory",
            sections = listOf("a_memorix", "expression", "jargon", "emoji"),
            blocks =
                listOf(
                    fields(
                        id = "memory-switches",
                        titleRes = R.string.config_bot_composed_memory_switches_title,
                        subtitleRes = R.string.config_bot_composed_memory_switches_subtitle,
                        formGroup("a_memorix", "a_memorix.plugin.enabled"),
                        formGroup("a_memorix", "a_memorix.person_profile.enabled"),
                        formGroup("a_memorix", "a_memorix.integration.heuristic_memory_recall_enabled"),
                        formGroup("a_memorix", "a_memorix.image_memory.enabled"),
                    ),
                    fields(
                        id = "expression-learning",
                        titleRes = R.string.config_bot_composed_memory_expression_title,
                        subtitleRes = null,
                        formGroup("expression", "expression.learning_list"),
                    ),
                    fields(
                        id = "jargon-learning",
                        titleRes = R.string.config_bot_composed_memory_jargon_title,
                        subtitleRes = null,
                        formGroup("jargon", "jargon.learning_list"),
                    ),
                    fields(
                        id = "emoji",
                        titleRes = R.string.config_bot_composed_memory_emoji_title,
                        subtitleRes = R.string.config_bot_composed_memory_emoji_subtitle,
                        formGroup("emoji", "emoji.steal_emoji", "emoji.content_filtration"),
                        formGroup("emoji", "emoji.use_new_send_logic"),
                        formGroup("emoji", "emoji.max_reg_num", "emoji.do_replace"),
                        formGroup("emoji", "emoji.cache_cleanup.enabled"),
                    ),
                ),
            exclusions =
                listOf(
                    exclusion("a_memorix.advanced", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.embedding", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.episode", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.filter", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.memory", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.retrieval", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.shared_memory_groups", "共享组页签是唯一入口"),
                    exclusion("a_memorix.threshold", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.web", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.candidate_limit", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.job_batch_size", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.job_enqueue_batch_size", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.job_lease_seconds", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.job_max_retries", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.job_poll_interval_seconds", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.max_bytes", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.max_pixels", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.min_train_threshold", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.preprocess_version", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.probe_retry_seconds", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.similarity_threshold", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.image_memory.task_name", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.chat_summary_writeback_context_length", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.chat_summary_writeback_enabled", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.chat_summary_writeback_message_threshold", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.enable_memory_query_tool", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.enable_person_profile_injection", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.enable_person_profile_query_tool", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.feedback_correction_episode_rebuild_enabled", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.feedback_correction_max_feedback_messages", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.feedback_correction_profile_refresh_enabled", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.feedback_correction_window_hours", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.fuzzy_modify_candidate_limit", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.fuzzy_modify_enabled", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.heuristic_memory_recall_cache_ttl_seconds", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.heuristic_memory_recall_limit", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.heuristic_memory_recall_max_chars", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.heuristic_memory_recall_min_interval_seconds", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.heuristic_memory_recall_min_new_messages", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.heuristic_memory_recall_window_size", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.memory_query_default_limit", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.person_fact_writeback_enabled", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.integration.person_profile_injection_max_profiles", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.person_profile.active_window_hours", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.person_profile.max_refresh_per_cycle", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.person_profile.refresh_interval_minutes", ONLY_ALL_SETTINGS_REASON),
                    exclusion("a_memorix.person_profile.top_k_evidence", ONLY_ALL_SETTINGS_REASON),
                    exclusion("expression.expression_checked_only", "表达学习的全局策略，属于学习系统的调参项"),
                    exclusion("expression.expression_self_reflect", "表达学习的全局策略，属于学习系统的调参项"),
                    exclusion("expression.use_vector_expression", "表达向量检索开关，只在全部组编辑"),
                    exclusion("expression.expression_vector_index_path", "向量索引文件路径，属于维护项"),
                    exclusion("expression.expression_vector_candidate_pool_size", "向量候选上限，属于调参项"),
                    exclusion("expression.max_expression_learner", "学习并发上限，属于调参项"),
                    exclusion("expression.expression_groups", "共享组页签是唯一入口"),
                    exclusion("expression.learning_blacklist", "按平台与用户 ID 排除学习来源，属于维护项"),
                    exclusion("jargon.jargon_groups", "共享组页签是唯一入口"),
                    exclusion("jargon.learning_blacklist", "按平台与用户 ID 排除学习来源，属于维护项"),
                    exclusion("emoji.emoji_send_num", "单次发送候选数，属于发送调参"),
                    exclusion("emoji.check_interval", "注册检查间隔，属于维护项"),
                    exclusion("emoji.max_emoji_size_mb", "收集表情大小上限，只在全部组编辑"),
                    exclusion("emoji.cache_cleanup.check_interval_hours", ONLY_ALL_SETTINGS_REASON),
                    exclusion("emoji.cache_cleanup.emoji_file_retention_days", ONLY_ALL_SETTINGS_REASON),
                    exclusion("emoji.cache_cleanup.no_file_record_retention_days", ONLY_ALL_SETTINGS_REASON),
                ),
        )

    /** 消息与显示。 */
    val Messages: ComposedPageSpec =
        ComposedPageSpec(
            pageId = ComposedPageId.Messages,
            tabId = "common.messages",
            sections =
                listOf(
                    "voice",
                    "message_receive",
                    "visual",
                    "response_post_process",
                    "response_splitter",
                    "chinese_typo",
                ),
            blocks =
                listOf(
                    fields(
                        id = "message-filter",
                        titleRes = R.string.config_bot_composed_messages_filter_title,
                        subtitleRes = R.string.config_bot_composed_messages_filter_subtitle,
                        formGroup("voice", "voice.enable_asr"),
                        formGroup("message_receive", "message_receive.ban_words", "message_receive.ban_msgs_regex"),
                    ),
                    fields(
                        id = "visual",
                        titleRes = R.string.config_bot_composed_messages_visual_title,
                        subtitleRes = R.string.config_bot_composed_messages_visual_subtitle,
                        formGroup(
                            "visual",
                            "visual.image_quality",
                            "visual.handle_oversized_images",
                            "visual.max_image_size_mb",
                            "visual.oversized_image_handle_method",
                        ),
                        formGroup("visual", "visual.image_cache_cleanup.enabled"),
                    ),
                    fields(
                        id = "reply-processing",
                        titleRes = R.string.config_bot_composed_messages_reply_title,
                        subtitleRes = R.string.config_bot_composed_messages_reply_subtitle,
                        formGroup("response_post_process", "response_post_process.enable_response_post_process"),
                        formGroup("response_splitter", "response_splitter.enable"),
                        formGroup(
                            "response_splitter",
                            "response_splitter.mode",
                            "response_splitter.max_length",
                            "response_splitter.max_split_num",
                        ),
                        formGroup(
                            "chinese_typo",
                            "chinese_typo.enable",
                            "chinese_typo.enable_correction_quote",
                        ),
                    ),
                ),
            exclusions =
                listOf(
                    exclusion("visual.max_image_num", ONLY_ALL_SETTINGS_REASON),
                    exclusion("visual.wait_image_recognize_max_time", ONLY_ALL_SETTINGS_REASON),
                    exclusion("visual.image_cache_cleanup.check_interval_hours", ONLY_ALL_SETTINGS_REASON),
                    exclusion("visual.image_cache_cleanup.image_file_retention_days", ONLY_ALL_SETTINGS_REASON),
                    exclusion("visual.image_cache_cleanup.no_file_result_retention_days", ONLY_ALL_SETTINGS_REASON),
                    exclusion("response_post_process.typing_speed", ONLY_ALL_SETTINGS_REASON),
                    exclusion("response_splitter.max_sentence_num", ONLY_ALL_SETTINGS_REASON),
                    exclusion("response_splitter.enable_kaomoji_protection", ONLY_ALL_SETTINGS_REASON),
                    exclusion("response_splitter.enable_overflow_return_all", ONLY_ALL_SETTINGS_REASON),
                    exclusion("chinese_typo.correction_quote_probability", ONLY_ALL_SETTINGS_REASON),
                    exclusion("chinese_typo.error_rate", ONLY_ALL_SETTINGS_REASON),
                    exclusion("chinese_typo.min_freq", ONLY_ALL_SETTINGS_REASON),
                    exclusion("chinese_typo.tone_error_rate", ONLY_ALL_SETTINGS_REASON),
                    exclusion("chinese_typo.word_replace_rate", ONLY_ALL_SETTINGS_REASON),
                ),
        )

    /** 全部组合页，顺序与常用组页签一致。 */
    val all: List<ComposedPageSpec> = listOf(Identity, Chat, Memory, Messages)

    /** 按页面标识取规格；标识不存在时抛出。 */
    fun of(pageId: ComposedPageId): ComposedPageSpec =
        all.firstOrNull { spec -> spec.pageId == pageId }
            ?: throw IllegalArgumentException("没有这个组合页：$pageId")

    /** 按页签标识取规格；页签不是组合页时抛出。 */
    fun ofTab(tabId: String): ComposedPageSpec =
        all.firstOrNull { spec -> spec.tabId == tabId }
            ?: throw IllegalArgumentException("页签不是组合页：$tabId")
}

/** 组合页排除表里「只在全部组编辑」的通用原因。 */
private const val ONLY_ALL_SETTINGS_REASON: String = "只在全部组编辑"
private const val IN_CHAT_PAGE_REASON: String = "在聊天与回复页编辑"
private const val IN_IDENTITY_PAGE_REASON: String = "在身份与人格页编辑"

private val CHAT_ALL_ONLY_EXCLUSIONS: List<ComposedExclusion> =
    listOf(
        exclusion("chat.reply_timing.private_reply_paused", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.private_reply_pause_rules", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.enable_talk_value_rules", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.talk_value_rules", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.planner_message_steering", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.context_compaction_summary_max_chars", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.no_action_backoff_base_seconds", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.no_action_backoff_cap_seconds", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.no_action_backoff_start_count", ONLY_ALL_SETTINGS_REASON),
        exclusion("chat.reply_timing.no_action_backoff_bypass_pending_count", ONLY_ALL_SETTINGS_REASON),
    )

private fun formGroup(
    section: String,
    vararg paths: String,
): ComposedFieldGroup =
    ComposedFieldGroup(
        section = section,
        paths = paths.map { path -> FieldPath.parse(path) },
        surface = ComposedFieldSurface.Form,
    )

private fun inlineText(
    section: String,
    path: String,
    minLines: Int,
): ComposedFieldGroup =
    ComposedFieldGroup(
        section = section,
        paths = listOf(FieldPath.parse(path)),
        surface = ComposedFieldSurface.InlineText(minLines = minLines),
    )

private fun fields(
    id: String,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int?,
    vararg groups: ComposedFieldGroup,
): ComposedBlockSpec =
    ComposedBlockSpec(
        id = id,
        titleRes = titleRes,
        subtitleRes = subtitleRes,
        kind = ComposedBlockKind.Fields,
        groups = groups.toList(),
    )

private fun fold(
    id: String,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int?,
    vararg groups: ComposedFieldGroup,
): ComposedBlockSpec =
    ComposedBlockSpec(
        id = id,
        titleRes = titleRes,
        subtitleRes = subtitleRes,
        kind = ComposedBlockKind.Fold,
        groups = groups.toList(),
    )

private fun exclusion(
    prefix: String,
    reason: String,
): ComposedExclusion =
    ComposedExclusion(
        prefix = prefix.split('.'),
        reason = reason,
    )
