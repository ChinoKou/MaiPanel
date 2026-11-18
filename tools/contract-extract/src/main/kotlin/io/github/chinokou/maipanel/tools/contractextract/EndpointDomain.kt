package io.github.chinokou.maipanel.tools.contractextract

internal fun endpointDomain(module: String): String =
    when (module) {
        "src.webui.routes", "src.webui.routers.websocket.auth" -> {
            "auth"
        }

        "src.webui.routers.websocket.unified" -> {
            "websocket"
        }

        "src.webui.routers.config", "src.webui.routers.mcp" -> {
            "config"
        }

        "src.webui.routers.statistics" -> {
            "statistics"
        }

        "src.webui.routers.person", "src.webui.routers.expression", "src.webui.routers.jargon", "src.webui.routers.text_learning" -> {
            "corpus"
        }

        "src.webui.routers.bot_accounts",
        "src.webui.routers.system",
        "src.webui.routers.self_update",
        "src.webui.routers.search",
        "src.webui.routers.news",
        -> {
            "system"
        }

        "src.webui.routers.avatar", "src.webui.routers.user_emoji" -> {
            "avatar-emoji"
        }

        "src.webui.routers.computer" -> {
            "computer"
        }

        "src.webui.routers.desktop_pet" -> {
            "desktop-pet"
        }

        "src.webui.routers.files", "src.files.http" -> {
            "files"
        }

        "src.webui.routers.data_transfer" -> {
            "data-transfer"
        }

        "src.webui.routers.reasoning_process" -> {
            "reasoning"
        }

        "src.webui.routers.model" -> {
            "models"
        }

        "src.webui.routers.memory" -> {
            "memory"
        }

        "src.webui.app" -> {
            "assets-statistics-page"
        }

        else -> {
            when {
                module.startsWith("src.webui.routers.emoji") -> "avatar-emoji"
                module.startsWith("src.webui.routers.chat") -> "chat"
                else -> "unclassified"
            }
        }
    }
