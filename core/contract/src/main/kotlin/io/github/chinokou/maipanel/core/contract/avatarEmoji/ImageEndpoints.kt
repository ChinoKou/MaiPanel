package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.ImageEndpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 头像与表情域返回图片字节的端点（docs/ARCHITECTURE.md §6.6 第 5 条）。
 *
 * 这里只声明方法与路径模板，以及服务端按文件后缀推断不出内容类型时使用的提示值；查询参数由
 * feature 按各端点的 KDoc 生成 `core:ui` 的 `MediaSource.SessionPath`，实际装载器由
 * `app/platform/image` 提供。三条端点都存在非 200 的正常分支：头像的 304 与 204、缩略图的 202，
 * 装载器按声明的状态语义处理，不把它们当作请求失败。
 */
public object ImageEndpoints {
    /**
     * 读取一个头像（`GET /api/webui/avatar`）。
     *
     * 查询参数：`platform` 必填；`user_id` 与 `group_id` 恰好提供一个；`account_id`、`scope` 与
     * `force_refresh` 可选。`platform` 为 `internal` 或 `webui` 时只读本地缓存，不外取。
     * 200 返回图片字节；304 表示 `If-None-Match` 命中 ETag；204 表示目标没有头像，响应头
     * `X-Avatar-Status` 给出 `missing` 或 `unsupported`，界面显示默认头像。
     */
    public object Avatar : ImageEndpoint {
        /** 端点方法，与 `Endpoints.kt` 相同。 */
        override val method: EndpointMethod = EndpointMethod.GET

        /** 端点索引中的路径模板。 */
        override val pathTemplate: String = "/api/webui/avatar"

        /** 服务端推断不出内容类型时使用 `image/jpeg`。 */
        override val contentType: String = "image/jpeg"

        /** 按端点契约构造头像查询参数；缺少 `platform` 或同时缺少 `group_id`/`user_id` 时返回 null。 */
        public fun queryParameters(
            platform: String,
            userId: String? = null,
            groupId: String? = null,
            version: Long = 0L,
        ): List<Pair<String, String>>? {
            if (platform.isBlank()) return null
            val query: MutableList<Pair<String, String>> = mutableListOf("platform" to platform)
            if (!groupId.isNullOrBlank()) {
                query += "group_id" to groupId
            } else if (!userId.isNullOrBlank()) {
                query += "user_id" to userId
            } else {
                return null
            }
            if (version > 0L) {
                query += "v" to version.toString()
            }
            return query
        }
    }

    /**
     * 读取表情包缩略图或原图（`GET /api/webui/emoji/{emoji_id}/thumbnail`）。
     *
     * 路径参数：`emoji_id`。查询参数：`original` 为 true 时返回原文件，此时不读写缩略图缓存、
     * 也不会返回 202；`token` 是明文访问令牌，供不带 Cookie 的原生图片加载器使用，其余端点不接受
     * 这个通道。200 返回缩略图（`image/webp`）或原文件；202 表示缩略图正在生成，响应头带
     * `Retry-After: 1`，按约 1 秒后重试。原文件按后缀映射媒体类型，未知后缀为
     * `application/octet-stream`。
     */
    public object EmojiThumbnail : ImageEndpoint {
        /** 端点方法，与 `Endpoints.kt` 相同。 */
        override val method: EndpointMethod = EndpointMethod.GET

        /** 端点索引中的路径模板。 */
        override val pathTemplate: String = "/api/webui/emoji/{emoji_id}/thumbnail"

        /** 默认请求返回缩略图，内容类型是 `image/webp`。 */
        override val contentType: String = "image/webp"

        /** 用实际 `emojiId` 填充表情包缩略图路径。 */
        public fun resolvePath(emojiId: Long): String = pathTemplate.replace("{emoji_id}", emojiId.toString())

        /** 构造缩略图或原图查询参数。 */
        public fun queryParameters(original: Boolean = false): List<Pair<String, String>> =
            if (original) listOf("original" to "true") else emptyList()
    }

    /**
     * 读取一条本地用户表情的文件（`GET /api/webui/user-emojis/{emoji_id}/content`）。
     *
     * 路径参数：`emoji_id`；查询参数：`user_id` 必填，缺失时服务端以 422 结束。文件按不可变标识
     * 存放，响应带 `Cache-Control: private, max-age=31536000, immutable`，可按一年缓存。
     */
    public object UserEmojiContent : ImageEndpoint {
        /** 端点方法，与 `Endpoints.kt` 相同。 */
        override val method: EndpointMethod = EndpointMethod.GET

        /** 端点索引中的路径模板。 */
        override val pathTemplate: String = "/api/webui/user-emojis/{emoji_id}/content"

        /** 服务端推断不出内容类型时使用 `image/png`。 */
        override val contentType: String = "image/png"

        /** 用实际 `emojiId` 填充用户表情内容路径。 */
        public fun resolvePath(emojiId: String): String = pathTemplate.replace("{emoji_id}", emojiId)

        /** 构造用户表情内容查询参数。 */
        public fun queryParameters(userId: String): List<Pair<String, String>> = listOf("user_id" to userId)
    }
}
