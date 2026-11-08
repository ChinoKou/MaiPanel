package io.github.chinokou.maipanel.core.contract.dataTransfer

import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/*
 * 数据迁移域的传输端点声明（docs/ARCHITECTURE.md §2、§6.6 第 2、4 条）。
 *
 * 两个实现都是 Kotlin `object`，方法与路径模板与 `Endpoints.kt` 逐字相同，由 `core:network` 的
 * `TransferChannel` 执行。
 */

/**
 * 下载已完成的导出压缩包（`GET /api/webui/data-transfer/export/{job_id}/download`）。
 *
 * 需要 Cookie，响应是裸 zip 字节。不支持 `Range` 与 ETag：中断后只能整包重新下载，没有续传。
 * 下载开始与结束都会把包的过期时间顺延 24 小时；未完成、包已被清理或记录已恢复但文件不在时返回 400。
 */
public object DataTransferExportDownloadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.GET

    override val pathTemplate: String = "/api/webui/data-transfer/export/{job_id}/download"

    override val shape: TransferShape = TransferShape.Download(rangeSupported = false, etagSupported = false)
}

/**
 * 上传数据压缩包并创建导入任务（`POST /api/webui/data-transfer/import`）。
 *
 * multipart 表单：文件字段名是 `file`，文件名必须以 `.zip` 结尾（大小写不敏感）；文本字段
 * `import_config` 与 `import_data` 缺省 true，`import_plugins` 与 `import_logs` 缺省 false，
 * 服务端按字符串 `true`/`false` 读取。上传本体同步完成，大包时这个请求本身耗时会很长；导入执行与
 * zip、manifest 校验都在服务端后台，响应是 [DataTransferImportCreatedDto]，进度经
 * `DataTransferApi.job` 轮询。导入直接覆盖目标目录同名文件且不可取消，完成后需要人工重启主程序。
 */
public object DataTransferImportUploadEndpoint : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.POST

    override val pathTemplate: String = "/api/webui/data-transfer/import"

    override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "file")
}
