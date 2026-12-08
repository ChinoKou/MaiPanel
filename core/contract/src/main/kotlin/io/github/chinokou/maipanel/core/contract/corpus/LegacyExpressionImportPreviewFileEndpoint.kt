package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 上传旧版表达方式数据库并预览导入分组的声明（`POST /api/webui/expression/legacy-import/preview-file`）。
 *
 * 这是语料域唯一的 multipart 端点，执行方是 `core:network` 的 `TransferChannel`
 * （docs/ARCHITECTURE.md §6.6 第 2 条）。请求只有一个二进制字段 `file`，内容是旧版 SQLite 数据库文件；
 * 服务端把文件存到临时目录后解析，响应与 `legacy-import/preview` 同形
 * （[LegacyExpressionImportPreviewResponseDto]），其中 `db_path` 是服务端临时路径，导入时原样回传。
 * 预览成功不删除临时文件，只有后续 `legacy-import/import` 成功才清理。
 */
public object LegacyExpressionImportPreviewFileEndpoint : TransferEndpoint {
    /** 端点方法，与 `Endpoints.kt` 相同。 */
    override val method: EndpointMethod = EndpointMethod.POST

    /** 端点索引中的路径模板。 */
    override val pathTemplate: String = "/api/webui/expression/legacy-import/preview-file"

    /** multipart 上传，文件字段名与快照一致。 */
    override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "file")

    override val responseEnvelope: EnvelopeKind = EnvelopeKind.Success
}
