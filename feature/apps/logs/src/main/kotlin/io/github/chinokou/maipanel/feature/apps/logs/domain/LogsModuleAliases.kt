package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.feature.apps.logs.data.StoredLogEntry

/**
 * 兜底的模块颜色与加粗预设（取自后端 `logger_color_and_mapping.py`）。
 */
internal data class ModuleStyleSpec(
    val hexColor: String,
    val bold: Boolean = false,
)

/**
 * 后端模块中文别名的兜底映射（与前端 `/logs` 及后端 `MODULE_ALIASES` 一致）。
 *
 * 当服务端返回的 `moduleDisplayName` 缺失、为空或与原始标识相同时，按此处映射与前缀规则补全可读名称。
 */
internal object LogsModuleAliases {
    private val aliases: Map<String, String> =
        mapOf(
            "sender" to "消息发送",
            "send_api" to "消息发送API",
            "replyer" to "言语",
            "llm_api" to "生成API",
            "image" to "图片",
            "expression_vector_index" to "表达向量索引",
            "image_cache_cleanup" to "图片缓存清理",
            "emoji" to "表情包",
            "emoji_cache_cleanup" to "表情包缓存清理",
            "chat" to "所见",
            "maisaka_turn_scheduler" to "读空气",
            "chat_image" to "识图",
            "action_manager" to "动作",
            "memory_activator" to "记忆",
            "tool_use" to "工具",
            "async_task_manager" to "异步任务管理",
            "chat_utils" to "聊天工具",
            "local_storage" to "本地存储",
            "expressor" to "表达方式",
            "expression_utils" to "表达方式",
            "database_model" to "数据库",
            "tool_executor" to "工具",
            "plugin_manager" to "插件",
            "llm_models" to "模型",
            "person_info" to "人物",
            "model_utils" to "模型工具",
            "chat_stream" to "聊天流",
            "planner" to "规划器",
            "config" to "配置",
            "chat_manager" to "聊天管理器",
            "A_Memorix.EmbeddingAPIAdapter" to "记忆嵌入",
            "A_Memorix.GraphStore" to "记忆图",
            "main" to "主程序",
            "plugin_runtime.integration" to "IPC插件系统",
            "plugin_runtime.host.supervisor" to "插件监督器",
            "plugin_runtime.host.runner_manager" to "插件监督器",
            "plugin_runtime.host.rpc_server" to "插件RPC服务",
            "plugin_runtime.host.component_registry" to "插件组件注册",
            "plugin_runtime.host.capability_service" to "插件能力服务",
            "plugin_runtime.host.event_dispatcher" to "插件事件分发",
            "plugin_runtime.host.hook_dispatcher" to "插件Hook分发",
            "plugin_runtime.host.message_gateway" to "插件消息网关",
            "plugin_runtime.host.message_utils" to "插件消息工具",
            "plugin_runtime.host.workflow_executor" to "插件工作流",
            "plugin_runtime.group.core" to "核心插件",
            "plugin_runtime.group.extension" to "扩展插件",
            "plugin_runtime.runner.main" to "插件运行器",
            "plugin_runtime.runner.rpc_client" to "插件RPC客户端",
            "plugin_runtime.runner.manifest_validator" to "插件清单校验",
            "plugin_runtime.runner.plugin_loader" to "插件加载器",
            "plugin.maibot-team.napcat-adapter" to "NapCat内置适配器",
            "webui" to "WebUI",
            "webui.app" to "WebUI应用",
            "webui.api" to "WebUI接口",
            "webui.unified_ws" to "WebUI统一连接",
            "webui.auth" to "WebUI鉴权",
            "webui.rate_limiter" to "WebUI限流",
            "webui.logs_ws" to "WebUI日志WS",
            "webui.ws_auth" to "WebUI鉴权WS",
            "webui.chat" to "WebUI聊天",
            "webui.emoji" to "WebUI表情",
            "webui.expression" to "WebUI表达",
            "webui.jargon" to "WebUI黑话",
            "webui.person" to "WebUI人物",
            "webui.statistics" to "WebUI统计",
            "webui.plugin_routes" to "WebUI插件",
            "webui.plugin_progress" to "WebUI插件进度",
            "webui.git_mirror" to "WebUI镜像",
            "webui.anti_crawler" to "WebUI反爬",
            "webui_server" to "WebUI服务",
            "http_server" to "HTTP服务",
            "webui_system" to "WebUI系统",
            "maisaka_runtime" to "MaiSaka",
            "maisaka_monitor_event_store" to "麦麦监控事件",
            "watchfiles.main" to "文件变更监控",
            "<runner>" to "插件运行器",
            "ConfigBase" to "配置基础",
            "Prompt" to "提示词管理",
            "ReplyerManager" to "回复管理",
            "base_message_component_model" to "消息组件模型",
            "bot_account_service" to "机器人账号服务",
            "config_utils" to "配置工具",
            "core.tooling" to "核心工具系统",
            "database" to "数据库",
            "database_migration" to "数据库迁移",
            "database_service" to "数据库服务",
            "embedding_service" to "嵌入服务",
            "event_bus" to "事件总线",
            "file_utils" to "文件工具",
            "file_watcher" to "配置文件监控",
            "global_announcement_manager" to "全局公告管理",
            "image_path_maintenance_service" to "图片路径维护",
            "image_utils" to "图片工具",
            "llm_adapter_base" to "模型适配器",
            "llm_cache_stats" to "模型缓存统计",
            "llm_request_snapshot" to "模型请求快照",
            "llm_service" to "模型服务",
            "logger" to "日志系统",
            "maibot_statistic" to "麦麦统计",
            "maim_message" to "MaiM消息",
            "maim_message_api_server" to "MaiM消息接口",
            "message_server" to "消息服务",
            "message_utils" to "消息工具",
            "memory_flow_service" to "记忆流服务",
            "memory_service" to "记忆服务",
            "model_client_registry" to "模型客户端注册",
            "person_utils" to "人物工具",
            "send_service" to "消息发送服务",
            "service_task_resolver" to "服务任务解析",
            "services.html_render_service" to "HTML渲染服务",
            "statistics_aggregation_service" to "统计聚合服务",
            "statistics_service" to "统计服务",
            "tool_record_cleanup_service" to "工具记录清理",
            "typo_gen" to "错别字生成",
            "update_notice" to "更新通知",
            "voice_utils" to "语音工具",
            "chat_message" to "聊天消息",
            "emoji_maisaka_tool" to "表情包工具",
            "heartflow" to "心流管理",
            "image_receive_compressor" to "接收图片压缩",
            "jargon" to "黑话学习",
            "jargon_data_model" to "黑话数据模型",
            "jargon_learner" to "黑话学习器",
            "maisaka_builtin_query_memory" to "记忆查询工具",
            "maisaka_builtin_send_emoji" to "表情发送工具",
            "maisaka_builtin_view_forward_message" to "转发消息查看工具",
            "maisaka_chat_history_visual_refresher" to "聊天历史画面刷新",
            "maisaka_chat_loop" to "麦麦聊天循环",
            "maisaka_cli_sender" to "麦麦命令行发送",
            "maisaka_heuristic_memory" to "启发式记忆",
            "maisaka_idle_backoff" to "空闲退避",
            "maisaka_jargon_context" to "黑话上下文",
            "maisaka_context_compaction" to "上下文压缩",
            "maisaka_monitor" to "麦麦监控",
            "maisaka_monitor_message_payload" to "监控消息载荷",
            "maisaka_person_profile_injector" to "人物画像注入",
            "maisaka_reasoning_engine" to "麦麦推理引擎",
            "maisaka_tool_post_execution" to "工具执行后处理",
            "maisaka_visual_mode" to "麦麦视觉模式",
            "mcp_host_llm_bridge" to "MCP模型桥接",
            "mcp_service" to "MCP服务",
            "platform_io.adapter_policy" to "平台适配策略",
            "platform_io.manager" to "平台接入管理",
            "plugin_llm_client" to "插件模型客户端",
            "plugin_runtime.component_query" to "插件组件查询",
            "plugin_runtime.dependency_pipeline" to "插件依赖处理",
            "plugin_runtime.host.api_registry" to "插件接口注册",
            "plugin_runtime.host.circuit_breaker" to "插件熔断器",
            "plugin_update_compatibility" to "插件兼容性检查",
            "maibot_sdk.compat.import_hook" to "插件SDK兼容导入",
            "maisaka_expression_selector" to "表达方式选择",
            "plugin.example" to "示例插件",
            "plugin.github.sengokucola.statistics-chart-plugin" to "统计图表插件",
            "plugin.local.replyer-regex-guard" to "回复正则保护插件",
            "plugin.maibot-team.mai-statstic-plugin" to "Mai统计插件",
            "plugin.maibot-team.maibot-helper" to "麦麦助手插件",
            "plugin.maibot-team.snowluma-adapter" to "SnowLuma适配器",
            "plugin.self_identity_plugin" to "自我认知插件",
            "plugin.sengokucola.deepseek-thinking-marker" to "DeepSeek思考标记插件",
            "_maibot_plugin_maibot_team_mai_statstic_plugin.client_statistics_service" to "Mai统计客户端服务",
            "_maibot_plugin_maibot_team_mai_statstic_plugin.plugin_store_service" to "Mai统计存储服务",
            "remote" to "远程服务",
            "webui.ai_search" to "WebUI智能搜索",
            "webui.websocket" to "WebUI连接管理",
            "webui_data_transfer" to "WebUI数据迁移",
            "a_memorix.host_service" to "A-Memorix宿主服务",
            "A_Memorix.AggregateQueryService" to "记忆聚合查询",
            "A_Memorix.AutoImport" to "记忆自动导入",
            "A_Memorix.DualPathRetriever" to "记忆双路检索",
            "A_Memorix.DynamicThresholdFilter" to "记忆动态阈值",
            "A_Memorix.EmbeddingManager" to "记忆嵌入管理",
            "A_Memorix.EpisodeRetrievalService" to "情节记忆检索",
            "A_Memorix.EpisodeSegmentationService" to "情节记忆分段",
            "A_Memorix.EpisodeService" to "情节记忆服务",
            "A_Memorix.FormatMigration" to "记忆格式迁移",
            "A_Memorix.GraphRelationRecall" to "记忆关系召回",
            "A_Memorix.LPMMConverter" to "LPMM记忆转换",
            "A_Memorix.LPMMImport" to "LPMM记忆导入",
            "A_Memorix.LifecycleOrchestrator" to "记忆生命周期编排",
            "A_Memorix.MaiBotMigration" to "麦麦记忆迁移",
            "A_Memorix.Matcher" to "记忆匹配",
            "A_Memorix.MemoryMonitor" to "记忆监控",
            "A_Memorix.MetadataFTS" to "记忆元数据检索",
            "A_Memorix.MetadataSchema" to "记忆元数据结构",
            "A_Memorix.MetadataStore" to "记忆元数据存储",
            "A_Memorix.ModelRouting" to "记忆模型路由",
            "A_Memorix.PersonProfileService" to "人物画像服务",
            "A_Memorix.PersonalizedPageRank" to "个性化记忆排序",
            "A_Memorix.Quantization" to "记忆向量量化",
            "A_Memorix.RelationWriteService" to "记忆关系写入",
            "A_Memorix.RetrievalTuningManager" to "记忆检索调优",
            "A_Memorix.RuntimeSelfCheck" to "记忆运行自检",
            "A_Memorix.SDKMemoryKernel" to "记忆内核",
            "A_Memorix.SearchExecutionService" to "记忆搜索执行",
            "A_Memorix.SearchHitProcessingService" to "记忆命中处理",
            "A_Memorix.SearchRuntimeInitializer" to "记忆检索初始化",
            "A_Memorix.SparseBM25" to "记忆稀疏检索",
            "A_Memorix.SummaryImporter" to "记忆摘要导入",
            "A_Memorix.VectorStore" to "记忆向量存储",
            "A_Memorix.WebImportManager" to "网页记忆导入",
        )

    private val colors: Map<String, ModuleStyleSpec> =
        mapOf(
            "sender" to ModuleStyleSpec("#005f87"),
            "send_api" to ModuleStyleSpec("#005f87"),
            "replyer" to ModuleStyleSpec("#ff8700"),
            "llm_api" to ModuleStyleSpec("#ff8700"),
            "chat" to ModuleStyleSpec("#5fff00"),
            "image" to ModuleStyleSpec("#5f87d7"),
            "image_cache_cleanup" to ModuleStyleSpec("#5f87d7"),
            "emoji" to ModuleStyleSpec("#ffaf00"),
            "update_notice" to ModuleStyleSpec("#daaf10"),
            "emoji_cache_cleanup" to ModuleStyleSpec("#ffaf00"),
            "main" to ModuleStyleSpec("#ffffff", bold = true),
            "config" to ModuleStyleSpec("#a2ff00"),
            "common" to ModuleStyleSpec("#ff00ff"),
            "tools" to ModuleStyleSpec("#00ffff"),
            "person_info" to ModuleStyleSpec("#008000"),
            "manager" to ModuleStyleSpec("#800080"),
            "llm_models" to ModuleStyleSpec("#008080"),
            "remote" to ModuleStyleSpec("#6c6c6c"),
            "planner" to ModuleStyleSpec("#008080"),
            "maisaka_reasoning_engine" to ModuleStyleSpec("#0fd5d5"),
            "maisaka_chat_loop" to ModuleStyleSpec("#1bb2ed"),
            "maisaka_turn_scheduler" to ModuleStyleSpec("#ff8700"),
            "maisaka_runtime" to ModuleStyleSpec("#e5810f"),
            "chat_message" to ModuleStyleSpec("#00d7ff"),
            "chat_stream" to ModuleStyleSpec("#00ffff"),
            "message_storage" to ModuleStyleSpec("#0087ff"),
            "expressor" to ModuleStyleSpec("#d75f00"),
            "expression_utils" to ModuleStyleSpec("#d75f00"),
            "jargon" to ModuleStyleSpec("#ffd700"),
            "plugins" to ModuleStyleSpec("#800000"),
            "plugin_api" to ModuleStyleSpec("#808000"),
            "plugin_manager" to ModuleStyleSpec("#ff8700"),
            "base_plugin" to ModuleStyleSpec("#ff5f00"),
            "base_command" to ModuleStyleSpec("#ff8700"),
            "component_registry" to ModuleStyleSpec("#ffaf00"),
            "plugin_runtime.integration" to ModuleStyleSpec("#d75f00"),
            "plugin_runtime.host.supervisor" to ModuleStyleSpec("#ff5f00"),
            "plugin_runtime.host.runner_manager" to ModuleStyleSpec("#ff5f00"),
            "plugin_runtime.host.rpc_server" to ModuleStyleSpec("#ff8700"),
            "plugin_runtime.host.component_registry" to ModuleStyleSpec("#ffaf00"),
            "plugin_runtime.host.capability_service" to ModuleStyleSpec("#ffd700"),
            "plugin_runtime.host.event_dispatcher" to ModuleStyleSpec("#87d700"),
            "plugin_runtime.host.hook_dispatcher" to ModuleStyleSpec("#5fd7af"),
            "plugin_runtime.host.message_gateway" to ModuleStyleSpec("#5fd7d7"),
            "plugin_runtime.host.message_utils" to ModuleStyleSpec("#5faf87"),
            "plugin_runtime.group.core" to ModuleStyleSpec("#ff8700"),
            "plugin_runtime.group.extension" to ModuleStyleSpec("#d787ff"),
            "plugin_runtime.runner.main" to ModuleStyleSpec("#d787ff"),
            "plugin_runtime.runner.rpc_client" to ModuleStyleSpec("#8787ff"),
            "plugin_runtime.runner.manifest_validator" to ModuleStyleSpec("#5fafff"),
            "plugin_runtime.runner.plugin_loader" to ModuleStyleSpec("#00afaf"),
            "plugin.maibot-team.napcat-adapter" to ModuleStyleSpec("#00af87"),
            "webui" to ModuleStyleSpec("#5f87ff"),
            "webui.app" to ModuleStyleSpec("#5f87d7"),
            "webui.api" to ModuleStyleSpec("#5fafff"),
            "webui.auth" to ModuleStyleSpec("#87afff"),
            "webui.rate_limiter" to ModuleStyleSpec("#5fd7ff"),
            "webui.logs_ws" to ModuleStyleSpec("#00afff"),
            "webui.ws_auth" to ModuleStyleSpec("#00d7ff"),
            "webui.chat" to ModuleStyleSpec("#5fffaf"),
            "webui.emoji" to ModuleStyleSpec("#ffd75f"),
            "webui.expression" to ModuleStyleSpec("#d7af5f"),
            "webui.jargon" to ModuleStyleSpec("#d7d75f"),
            "webui.person" to ModuleStyleSpec("#87d787"),
            "webui.statistics" to ModuleStyleSpec("#af87ff"),
            "webui.plugin_routes" to ModuleStyleSpec("#ffaf00"),
            "webui.plugin_progress" to ModuleStyleSpec("#ff8700"),
            "webui.git_mirror" to ModuleStyleSpec("#878787"),
            "webui.anti_crawler" to ModuleStyleSpec("#ff5f5f"),
            "webui_server" to ModuleStyleSpec("#5f87ff"),
            "http_server" to ModuleStyleSpec("#5f87ff"),
            "webui_system" to ModuleStyleSpec("#87afff"),
            "stream_api" to ModuleStyleSpec("#ffd700"),
            "config_api" to ModuleStyleSpec("#ffff00"),
            "action_apis" to ModuleStyleSpec("#87ff00"),
            "independent_apis" to ModuleStyleSpec("#5fff00"),
            "database_api" to ModuleStyleSpec("#00ff00"),
            "utils_api" to ModuleStyleSpec("#00ffff"),
            "message_api" to ModuleStyleSpec("#008080"),
            "async_task_manager" to ModuleStyleSpec("#af00ff"),
            "mood" to ModuleStyleSpec("#af5fff"),
            "local_storage" to ModuleStyleSpec("#af87ff"),
            "willing" to ModuleStyleSpec("#afafff"),
            "tool_use" to ModuleStyleSpec("#d78700"),
            "tool_executor" to ModuleStyleSpec("#d78700"),
            "base_tool" to ModuleStyleSpec("#d7af00"),
            "prompt_build" to ModuleStyleSpec("#8787ff"),
            "chat_utils" to ModuleStyleSpec("#87afff"),
            "maibot_statistic" to ModuleStyleSpec("#af00ff"),
            "core_actions" to ModuleStyleSpec("#87d7ff"),
            "database_model" to ModuleStyleSpec("#875f00"),
            "maim_message" to ModuleStyleSpec("#af87d7"),
            "logger" to ModuleStyleSpec("#808080"),
            "confirm" to ModuleStyleSpec("#ffff00", bold = true),
            "model_utils" to ModuleStyleSpec("#d700d7"),
        )

    private val timePartRegex: Regex = Regex("""(\d{2}:\d{2}:\d{2})""")
    private const val WATCHFILES_SUBSTRING: String = "site-packages.watchfiles"
    private const val PLUGIN_RUNNER_PREFIX: String = "_maibot_plugin_"
    private const val EXPORT_LEVEL_PAD_WIDTH: Int = 8

    /**
     * 解析模块可读名称：服务端已给出有效别名时优先采用，否则查找本地映射表与前缀规则。
     */
    fun resolveDisplayName(
        module: String,
        backendDisplayName: String?,
    ): String {
        val trimmedModule: String = module.trim()
        val trimmedBackend: String? = backendDisplayName?.trim()
        if (!trimmedBackend.isNullOrEmpty() && trimmedBackend != trimmedModule) {
            return trimmedBackend
        }
        aliases[trimmedModule]?.let { alias -> return alias }
        if (WATCHFILES_SUBSTRING in trimmedModule) {
            return "文件变更监控"
        }
        if (trimmedModule.startsWith(PLUGIN_RUNNER_PREFIX)) {
            return "插件运行器"
        }
        return trimmedBackend?.takeIf { text -> text.isNotEmpty() } ?: trimmedModule.ifEmpty { module }
    }

    /** 解析模块标签前景色；未传时从兜底配色表中按模块原始标识查找。 */
    fun resolveColorHex(
        module: String,
        backendColorHex: String?,
    ): String? {
        val trimmed: String? = backendColorHex?.trim()?.takeIf { text -> text.isNotEmpty() }
        if (trimmed != null) {
            return trimmed
        }
        return colors[module.trim()]?.hexColor
    }

    /** 解析模块标签是否加粗；未传时使用预设规则。 */
    fun resolveBold(
        module: String,
        backendBold: Boolean?,
    ): Boolean = backendBold ?: colors[module.trim()]?.bold ?: false

    /** 提取紧凑 `HH:mm:ss` 时间文字，便于手机列表单行展示。 */
    fun extractTimeOnly(timestamp: String): String = timePartRegex.find(timestamp)?.groupValues?.get(1) ?: timestamp.trim()

    /** 将日志集合格式化为与前端导出一致的纯文本内容。 */
    fun formatExportText(entries: List<StoredLogEntry>): String = entries.joinToString(separator = "\n", transform = ::formatExportLine)

    fun formatExportLine(entry: StoredLogEntry): String {
        val level =
            entry.level
                .trim()
                .uppercase()
                .padEnd(EXPORT_LEVEL_PAD_WIDTH)
        return "${entry.timestamp} [$level] [${entry.module}] ${entry.message}"
    }

    /** 格式化单条日志用于详情复制。 */
    fun formatSingleEntryForCopy(
        entry: StoredLogEntry,
        displayName: String,
    ): String {
        val rawModule: String = entry.module.trim()
        val moduleSection: String =
            if (displayName.isBlank() || displayName == rawModule) {
                rawModule
            } else {
                "$displayName ($rawModule)"
            }
        return "${entry.timestamp} [${entry.level.trim().uppercase()}] [$moduleSection] ${entry.message}"
    }
}
