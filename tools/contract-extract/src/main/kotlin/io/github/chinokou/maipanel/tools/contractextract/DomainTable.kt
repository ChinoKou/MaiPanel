package io.github.chinokou.maipanel.tools.contractextract

/**
 * 路由模块到契约快照领域文档的对照表。
 *
 * 领域顺序是快照的呈现顺序，决定 `endpoint-index.md` 的分组顺序；`null` 文档表示该模块的端点
 * 在快照中不记录（`agent` 与 `plugins` 两族按快照头部的说明暂不记录）。
 */
internal object DomainTable {
    val order: List<String> =
        listOf(
            "chat",
            "memory",
            "config",
            "files",
            "auth",
            "avatar-emoji",
            "system",
            "computer",
            "data-transfer",
            "desktop-pet",
            "corpus",
            "models",
            "reasoning",
            "statistics",
            "websocket",
            "assets-statistics-page",
        )

    /** 对照表的查询结果；[doc] 为 null 表示不写入快照。 */
    data class Domain(
        val doc: String?,
        val note: String,
    )

    fun lookup(module: String): Domain? =
        when {
            module == "src.webui.routes" -> Domain("auth", "")
            module == "src.webui.routers.websocket.auth" -> Domain("auth", "")
            module == "src.webui.routers.websocket.unified" -> Domain("websocket", "")
            module == "src.webui.routers.config" -> Domain("config", "")
            module == "src.webui.routers.mcp" -> Domain("config", "")
            module == "src.webui.routers.statistics" -> Domain("statistics", "")
            module in CORPUS_MODULES -> Domain("corpus", "")
            module == "src.webui.routers.bot_accounts" -> Domain("system", "")
            module in SYSTEM_MODULES -> Domain("system", "")
            module == "src.webui.routers.avatar" || module == "src.webui.routers.user_emoji" -> Domain("avatar-emoji", "")
            module.startsWith("src.webui.routers.emoji") -> Domain("avatar-emoji", "")
            module == "src.webui.routers.computer" -> Domain("computer", "")
            module == "src.webui.routers.desktop_pet" -> Domain("desktop-pet", "")
            module == "src.webui.routers.files" -> Domain("files", "")
            module == "src.webui.routers.data_transfer" -> Domain("data-transfer", "")
            module == "src.webui.routers.reasoning_process" -> Domain("reasoning", "")
            module == "src.webui.routers.model" -> Domain("models", "")
            module == "src.webui.routers.memory" -> Domain("memory", "")
            module.startsWith("src.webui.routers.chat") -> Domain("chat", "")
            module == "src.files.http" -> Domain("files", "")
            module == "src.webui.app" -> Domain("assets-statistics-page", "")
            module == "src.webui.routers.agent" -> Domain(null, "快照头部说明 agent 族暂不记录")
            module.startsWith("src.webui.routers.plugin") -> Domain(null, "快照头部说明 plugins 族暂不记录")
            else -> null
        }

    private val CORPUS_MODULES: Set<String> =
        setOf(
            "src.webui.routers.person",
            "src.webui.routers.expression",
            "src.webui.routers.jargon",
            "src.webui.routers.text_learning",
        )

    private val SYSTEM_MODULES: Set<String> =
        setOf(
            "src.webui.routers.system",
            "src.webui.routers.self_update",
            "src.webui.routers.search",
            "src.webui.routers.news",
        )
}
