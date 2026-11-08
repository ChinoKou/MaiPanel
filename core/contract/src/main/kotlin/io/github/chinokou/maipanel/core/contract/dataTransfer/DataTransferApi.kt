package io.github.chinokou.maipanel.core.contract.dataTransfer

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * 数据迁移域的 JSON 端点（docs/ARCHITECTURE.md §7.1 的数据迁移行；契约快照 `data-transfer.md` 第 1 节）。
 *
 * 全部端点需要 Cookie。导出与导入都在服务端后台线程执行，创建接口立刻返回任务快照，完成与否只能
 * 轮询 [job]。导出包下载与导入包上传是传输端点，声明在 `DataTransferTransfers.kt`。
 *
 * 任务状态大部分只存在服务端进程内存：进程重启后导入任务与进行中的导出任务查不到属正常，
 * 只有已完成的导出会从磁盘历史恢复，包被清理的记录仍会返回但 `download_url` 为 null。
 */
public interface DataTransferApi {
    /**
     * 创建导出任务（`POST /api/webui/data-transfer/export`）。
     *
     * `config` 与 `data` 恒导出，`plugins` 与 `logs` 按 [DataTransferExportRequestDto] 的开关追加。
     * 响应是创建瞬间的快照，`status=pending`；创建成功不等于导出成功，继续轮询 [job] 到终态。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/data-transfer/export")
    public suspend fun startExport(
        @Body request: DataTransferExportRequestDto,
    ): ApiResult<DataTransferJobDto>

    /**
     * 取消导出任务（`POST /api/webui/data-transfer/export/{job_id}/cancel`）。
     *
     * 状态立即置为 `cancelled`，后台线程在下一个块或文件边界才真正停止，期间任务仍删不掉。
     * 对已终态任务幂等返回；导入任务不可取消，传入导入任务的 id 返回 404。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/data-transfer/export/{job_id}/cancel")
    public suspend fun cancelExport(
        @Path("job_id") jobId: String,
    ): ApiResult<DataTransferJobDto>

    /**
     * 列出全部已完成导出（`GET /api/webui/data-transfer/exports`）。
     *
     * 按完成时间新到旧排序；包已被清理的过期记录也会返回，特征是 `download_url` 为 null 且
     * `message` 为「导出文件已过期…」。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/data-transfer/exports")
    public suspend fun exports(): ApiResult<List<DataTransferJobDto>>

    /**
     * 查询导入或导出任务的进度（`GET /api/webui/data-transfer/jobs/{job_id}`）。
     *
     * 导入导出共用；本端点本身不做磁盘历史恢复，已完成导出能否查到取决于服务端启动或巡检是否已经
     * 恢复历史。轮询在 [DataTransferJobDto.isTerminal] 为 true 时停止。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/data-transfer/jobs/{job_id}")
    public suspend fun job(
        @Path("job_id") jobId: String,
    ): ApiResult<DataTransferJobDto>

    /**
     * 删除任务记录及其临时文件（`DELETE /api/webui/data-transfer/jobs/{job_id}`）。
     *
     * 导出包与磁盘历史一并删除，不可恢复。后台线程仍在写、状态为 `pending`/`running` 或仍有下载连接时
     * 返回 409；取消后后台线程收尾期间也不能删除。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/data-transfer/jobs/{job_id}")
    public suspend fun deleteJob(
        @Path("job_id") jobId: String,
    ): ApiResult<MessageResponseDto>
}
