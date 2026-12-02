package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ImageEndpoint
import io.github.chinokou.maipanel.core.contract.StreamEndpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

/**
 * 自更新检查流（`POST /api/webui/system/self-update/check-stream`）的 NDJSON 声明。
 *
 * 执行方是 `core:network` 的 `StreamReader`；请求体与 `POST /api/webui/system/self-update/check`
 * 相同（docs/ARCHITECTURE.md §6.6 第 1 条）。
 */
public object SelfUpdateCheckStreamEndpoint : StreamEndpoint<SelfUpdateCheckRequestDto, SelfUpdateStreamEventDto> {
    public override val method: EndpointMethod = EndpointMethod.POST

    public override val pathTemplate: String = "/api/webui/system/self-update/check-stream"

    public override val requestSerializer: KSerializer<SelfUpdateCheckRequestDto> = SelfUpdateCheckRequestDto.serializer()

    public override val elementSerializer: KSerializer<SelfUpdateStreamEventDto> = serializer()
}

/**
 * AI 文档搜索流（`POST /api/webui/search/ai/stream`）的 NDJSON 声明。
 *
 * 执行方是 `core:network` 的 `StreamReader`；这条流没有心跳行（docs/ARCHITECTURE.md §6.6 第 1 条）。
 */
public object AiSearchStreamEndpoint : StreamEndpoint<AiSearchRequestDto, AiSearchStreamEventDto> {
    public override val method: EndpointMethod = EndpointMethod.POST

    public override val pathTemplate: String = "/api/webui/search/ai/stream"

    public override val requestSerializer: KSerializer<AiSearchRequestDto> = AiSearchRequestDto.serializer()

    public override val elementSerializer: KSerializer<AiSearchStreamEventDto> = serializer()
}

/**
 * 观察面板的消息媒体（`GET /api/webui/system/maisaka-monitor/media/{media_kind}/{media_hash}`）。
 *
 * 返回裸二进制：`media_kind` 取 `image` 或 `emoji`，`media_hash` 来自观察事件，不自行拼路径。
 * 执行方是 `app/platform/image`（docs/ARCHITECTURE.md §2、§6.6 第 5 条）。
 */
public object MaisakaMonitorMediaEndpoint : ImageEndpoint {
    public override val method: EndpointMethod = EndpointMethod.GET

    public override val pathTemplate: String = "/api/webui/system/maisaka-monitor/media/{media_kind}/{media_hash}"

    public override val contentType: String = MEDIA_CONTENT_TYPE

    /** 用 `mediaKind` 与 `mediaHash` 填充观察面板媒体路径。 */
    public fun resolvePath(
        mediaKind: String,
        mediaHash: String,
    ): String =
        pathTemplate
            .replace("{media_kind}", mediaKind.ifBlank { "image" })
            .replace("{media_hash}", mediaHash)
}

/**
 * 缓存图片的预览（`GET /api/webui/system/local-cache/images/preview`）。
 *
 * 查询参数是 `target`（`images` 或 `emoji`）与 `relative_path`；服务端按文件后缀给出内容类型，
 * 推不出时回落到 [contentType]。执行方是 `app/platform/image`（docs/ARCHITECTURE.md §6.6 第 5 条）。
 */
public object CacheImagePreviewEndpoint : ImageEndpoint {
    public override val method: EndpointMethod = EndpointMethod.GET

    public override val pathTemplate: String = "/api/webui/system/local-cache/images/preview"

    public override val contentType: String = MEDIA_CONTENT_TYPE
}

/** 媒体端点推不出内容类型时的回落值。 */
private const val MEDIA_CONTENT_TYPE: String = "application/octet-stream"
