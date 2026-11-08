package io.github.chinokou.maipanel.core.contract.files

import io.github.chinokou.maipanel.core.contract.TokenUsage
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/*
 * 文件域的上传、下载与令牌通道声明（docs/ARCHITECTURE.md §2、§6.6 第 2、3、4 条）。
 *
 * 全部实现是 Kotlin `object`，方法与路径模板与 `Endpoints.kt` 逐字相同，由 `core:network` 的
 * `TransferChannel` 执行。上传从 `TransferSource` 读取，下载写入本机目标文件；进度、取消与失败按
 * `TransferEvent` 发布，响应体由调用方提供的解码函数还原为 [FileAssetDto] 等类型。
 *
 * 令牌路径 `/api/files/transfers/{token}` 的 GET、HEAD、PUT 是三个不同端点，分别声明；原始请求
 * 不允许访问这条路径，检查在 `core:network` 的请求管线里执行。
 */

/**
 * 从 WebUI 聊天窗口上传附件（`POST /api/webui/files/chat-uploads`）。
 *
 * 请求体是文件原始字节；表单编码会被原样存成文件内容。查询参数：`session_id`（必填，WebUI 聊天连接 id，
 * 不是 bot 聊天流 id）、`name`（必填，服务端只保留最后一段并去除控制字符）。请求头 `Content-Type`
 * 写入 `mime_type`，缺省 `application/octet-stream`。响应是 `state=ready` 的 [FileAssetDto]；
 * 请求体必须一次传完，超时为服务端的 `transfer_timeout`，上传期间占一个并发传输名额。
 */
public object FilesChatUploadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.POST

    override val pathTemplate: String = "/api/webui/files/chat-uploads"

    override val shape: TransferShape = TransferShape.RawUpload
}

/**
 * 按真实聊天流上传附件（`POST /api/webui/files/uploads`）。
 *
 * 请求体是文件原始字节；表单编码会被原样存成文件内容。查询参数：`session_id`（必填，已存在的 bot 聊天流 id）、
 * `name`（必填，规则同聊天附件上传）。请求头 `Content-Type` 只用来记录 `mime_type`，不参与解析。
 * 响应是 `state=ready` 的 [FileAssetDto]；请求体必须一次传完，上传期间占一个并发传输名额。
 */
public object FilesUploadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.POST

    override val pathTemplate: String = "/api/webui/files/uploads"

    override val shape: TransferShape = TransferShape.RawUpload
}

/**
 * 限时下载令牌通道（`GET /api/files/transfers/{token}`）。
 *
 * 不读 Cookie、不接受 `Authorization`，只校验 URL 里的令牌；令牌由 `FilesApi.prepareDownload`
 * 或插件能力签发，只保存在服务端进程内存，300 秒有效、不续期、进程重启即失效。下载令牌在有效期内
 * 可重复使用，支持单段 `Range`（`bytes=start-end`、`bytes=start-`、`bytes=-suffix`），续传以开始
 * 记录的 ETag（附件内容的 sha256）确认服务端文件未变；服务端从不返回 304，请求不得带 `If-None-Match`。
 * 响应头含 `Accept-Ranges: bytes`、`Content-Disposition` 与 `Cache-Control: no-store`；传输开始后出错
 * 只会中断连接，重新走 `FilesApi.prepareDownload` 换令牌再续传。
 */
public object FilesTransferDownloadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.GET

    override val pathTemplate: String = "/api/files/transfers/{token}"

    override val shape: TransferShape = TransferShape.Token(TokenUsage.Download)
}

/**
 * 限时上传令牌通道（`PUT /api/files/transfers/{token}`）。
 *
 * 令牌只由插件 SDK 的 `files.upload` 能力签发，只认 URL 里的令牌，不读 Cookie。令牌一次性：
 * 服务端在读取请求体前就作废它，断线或重试必须由签发方重新出令牌，否则 403。请求体是文件原始字节，
 * `Content-Type` 不参与判断（`mime_type` 已由签发方写入附件）。响应是 `state=ready` 的
 * [FileAssetDto]；上传失败会把附件标记为 `failed` 并写入原因。
 */
public object FilesTransferUploadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.PUT

    override val pathTemplate: String = "/api/files/transfers/{token}"

    override val shape: TransferShape = TransferShape.Token(TokenUsage.Upload)
}

/**
 * 限时下载令牌的元数据探测（`HEAD /api/files/transfers/{token}`）。
 *
 * 与 [FilesTransferDownloadEndpoint] 共用下载令牌与校验规则，只返回响应头、没有响应体：
 * `Content-Length` 是完整文件大小，`ETag` 与 `Accept-Ranges` 与下载相同。`Range` 头被忽略，
 * 不会返回 206；不计并发读取名额，也不持有读取句柄，拿到头后要尽快发起下载。令牌过期同样返回 403。
 */
public object FilesTransferMetadataEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.HEAD

    override val pathTemplate: String = "/api/files/transfers/{token}"

    override val shape: TransferShape = TransferShape.Token(TokenUsage.Metadata)
}
