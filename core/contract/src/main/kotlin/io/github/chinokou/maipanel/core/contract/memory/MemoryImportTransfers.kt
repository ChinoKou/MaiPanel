package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/*
 * 记忆域的上传与下载端点声明（docs/ARCHITECTURE.md §2、§6.6 第 2 条）。
 *
 * 执行方是 `core:network` 的 `TransferChannel`。方法、路径模板与端点索引逐字相同；上传响应是
 * JSON 文本，由调用方用 `decode` 解成 [MemoryImportTaskSummaryResponseDto] 或
 * [MemoryBundleImportResponseDto]。
 */

/**
 * 上传文件创建导入任务的端点（`POST /api/webui/memory/import/upload`）。
 *
 * `files` 是 multipart 文件字段，服务端接受同名多值；`payload_json` 是 JSON 字符串形式的文本字段，
 * 内容由 [MemoryImportUploadPayloadDto] 序列化而来，解析失败会被服务端静默当成空对象。
 */
public object MemoryImportUploadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.POST

    override val pathTemplate: String = "/api/webui/memory/import/upload"

    override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "files")

    override val responseEnvelope: EnvelopeKind = EnvelopeKind.Success
}

/**
 * 上传并安装记忆包的端点（`POST /api/webui/memory/bundles/import`）。
 *
 * `file` 是单个 `.amembundle` 文件字段；`payload_json` 是安装参数文本字段（内容由
 * [MemoryBundleImportPayloadDto] 序列化），`preview` 是表单里的布尔文本字段，为 true 时只检查包。
 * 服务端对该调用给 600 秒超时。
 */
public object MemoryBundleImportEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.POST

    override val pathTemplate: String = "/api/webui/memory/bundles/import"

    override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "file")

    override val responseEnvelope: EnvelopeKind = EnvelopeKind.Success
}

/**
 * 下载记忆包文件的端点（`GET /api/webui/memory/bundles/download/{file_name}`）。
 *
 * 响应是 `.amembundle` 二进制流，带附件名；服务端只取文件名部分，路径部分丢弃。契约快照没有
 * 声明 Range 与 ETag，中断后从头下载。
 */
public object MemoryBundleDownloadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.GET

    override val pathTemplate: String = "/api/webui/memory/bundles/download/{file_name}"

    override val shape: TransferShape = TransferShape.Download(rangeSupported = false, etagSupported = false)
}
