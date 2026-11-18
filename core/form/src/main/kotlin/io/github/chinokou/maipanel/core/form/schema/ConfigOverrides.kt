package io.github.chinokou.maipanel.core.form.schema

import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl

/** 元素层路径段：数组元素字段的路径在父路径后追加这一段。 */
public const val ELEMENT_SEGMENT: String = "[]"

/**
 * 客户端覆盖表（docs/ARCHITECTURE.md §11.8）。
 *
 * 后端 schema 缺少标签、分组名或控件提示时，用本表按路径补足：`labels` 与 `sectionLabels`
 * 存放中英双语文本，`controls` 改写控件选择。
 */
public data class SchemaOverrides(
    public val labels: Map<FieldPath, Map<String, String>> = emptyMap(),
    public val correctedLabels: Map<FieldPath, Map<String, String>> = emptyMap(),
    public val sectionLabels: Map<FieldPath, Map<String, String>> = emptyMap(),
    public val controls: Map<FieldPath, FormControl> = emptyMap(),
) {
    /** 覆盖表中该字段当前语言的标签。 */
    public fun label(
        path: FieldPath,
        language: String,
    ): String? = labels[path]?.resolve(language)

    /** 覆盖表中该字段当前语言的纠正标签；用于后端已有标签但文案有误的情况。 */
    public fun correctedLabel(
        path: FieldPath,
        language: String,
    ): String? = correctedLabels[path]?.resolve(language)

    /** 覆盖表中该分组当前语言的标签。 */
    public fun sectionLabel(
        path: FieldPath,
        language: String,
    ): String? = sectionLabels[path]?.resolve(language)

    /** 覆盖表中该字段的控件。 */
    public fun control(path: FieldPath): FormControl? = controls[path]

    private fun Map<String, String>.resolve(language: String): String? =
        this[language]
            ?.ifBlank { null }
            ?: this[ZH_CN]
            ?: this[EN_US]
            ?: this[""]

    private companion object {
        private const val ZH_CN: String = "zh_CN"
        private const val EN_US: String = "en_US"
    }
}

/** 本仓储的覆盖表条目；按缺口类型分组。 */
public val ConfigOverrides: SchemaOverrides =
    SchemaOverrides(
        labels =
            mapOf(
                fieldPath("files.max_file_mib") to bilingual("附件大小上限（MiB）", "Max attachment size (MiB)"),
                fieldPath("files.max_storage_gib") to bilingual("附件存储上限（GiB）", "Max attachment storage (GiB)"),
                fieldPath("files.max_text_mib") to bilingual("文本解析上限（MiB）", "Max text parse size (MiB)"),
                fieldPath("files.cache_days") to bilingual("附件缓存天数", "Attachment cache days"),
                fieldPath("files.max_concurrent_transfers") to bilingual("并发传输上限", "Concurrent transfer limit"),
                fieldPath("files.transfer_timeout") to bilingual("传输超时（秒）", "Transfer timeout (seconds)"),
                fieldPath("files.transfer_base_url") to bilingual("传输地址前缀", "Transfer base URL"),
                fieldPath("files.trusted_download_origins") to bilingual("可信下载来源", "Trusted download origins"),
                fieldPath("personality.profiles") to bilingual("人格档案", "Personality profiles"),
                fieldPath("personality.selected_profile") to bilingual("当前档案", "Selected profile"),
                fieldPath("a_memorix.integration.chat_summary_writeback_message_threshold") to
                    bilingual("聊天摘要回写消息阈值", "Chat summary writeback message threshold"),
                fieldPath("a_memorix.integration.chat_summary_writeback_context_length") to
                    bilingual("聊天摘要回写上下文长度", "Chat summary writeback context length"),
                fieldPath("a_memorix.integration.fuzzy_modify_enabled") to
                    bilingual("启用模糊修改", "Enable fuzzy modification"),
                fieldPath("a_memorix.integration.fuzzy_modify_candidate_limit") to
                    bilingual("模糊修改候选上限", "Fuzzy modification candidate limit"),
                fieldPath("a_memorix.integration.feedback_correction_window_hours") to
                    bilingual("反馈纠正时间窗（小时）", "Feedback correction window (hours)"),
                fieldPath("a_memorix.integration.feedback_correction_max_feedback_messages") to
                    bilingual("反馈纠正消息上限", "Feedback correction message limit"),
                fieldPath("a_memorix.integration.feedback_correction_profile_refresh_enabled") to
                    bilingual("反馈纠正后刷新画像", "Refresh profile after feedback correction"),
                fieldPath("a_memorix.integration.feedback_correction_episode_rebuild_enabled") to
                    bilingual("反馈纠正后重建片段", "Rebuild episodes after feedback correction"),
                fieldPath("message_receive.ban_words") to bilingual("违禁词列表", "Banned words"),
                fieldPath("message_receive.ban_msgs_regex") to bilingual("违禁消息正则", "Banned message regex"),
                fieldPath("voice.enable_asr") to bilingual("启用语音识别", "Enable speech recognition"),
                fieldPath("log.memory_diagnostics_enabled") to bilingual("启用内存诊断", "Enable memory diagnostics"),
                fieldPath("log.memory_diagnostics_deep_enabled") to bilingual("深度内存诊断", "Deep memory diagnostics"),
                fieldPath("log.memory_diagnostics_interval_seconds") to
                    bilingual("内存诊断间隔（秒）", "Memory diagnostics interval (seconds)"),
            ),
        correctedLabels =
            mapOf(
                fieldPath("expression.expression_groups") to bilingual("表达共享组", "Expression sharing groups"),
            ),
        sectionLabels =
            mapOf(
                fieldPath("visual.image_cache_cleanup") to bilingual("图片缓存清理", "Image cache cleanup"),
                fieldPath("emoji.cache_cleanup") to bilingual("表情包缓存清理", "Emoji cache cleanup"),
                fieldPath("telemetry") to bilingual("遥测", "Telemetry"),
                fieldPath("maim_message") to bilingual("maim_message 配置", "maim_message settings"),
                fieldPath("mcp") to bilingual("MCP", "MCP"),
            ),
    )

private fun fieldPath(path: String): FieldPath = FieldPath(path.split('.'))

private fun bilingual(
    zh: String,
    en: String,
): Map<String, String> = mapOf("zh_CN" to zh, "en_US" to en)
