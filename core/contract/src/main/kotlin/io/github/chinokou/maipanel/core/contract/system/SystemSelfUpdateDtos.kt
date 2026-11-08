package io.github.chinokou.maipanel.core.contract.system

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

/**
 * 自更新状态（契约快照 `system.md` 的 SelfUpdateStatusResponse）。
 *
 * `status`、`check` 与检查流的终态行共用这一结构。本次进程还没联网检查过时 [checkedAt] 为 null，
 * `latest_*`、[behind]、[commits] 与 [sourceId] 保持缺省值；[lastResult] 是外部启动器最近一次真实
 * 执行的结果，更新重启后靠它判断成败。
 */
@Serializable
public data class SelfUpdateStatusDto(
    @SerialName("supported") public val supported: Boolean = false,
    @SerialName("deployment_type") public val deploymentType: String = "git",
    @SerialName("repository_url") public val repositoryUrl: String = "",
    @SerialName("current_version") public val currentVersion: String = "",
    @SerialName("current_commit") public val currentCommit: String? = null,
    @SerialName("branch") public val branch: String? = null,
    @SerialName("checked_at") public val checkedAtSeconds: Double? = null,
    @SerialName("latest_version") public val latestVersion: String? = null,
    @SerialName("latest_commit") public val latestCommit: String? = null,
    @SerialName("behind") public val behind: Int = 0,
    @SerialName("ahead") public val ahead: Int = 0,
    @SerialName("update_available") public val updateAvailable: Boolean = false,
    @SerialName("can_apply") public val canApply: Boolean = false,
    @SerialName("blockers") public val blockers: List<String> = emptyList(),
    @SerialName("dirty_files") public val dirtyFiles: List<String> = emptyList(),
    @SerialName("dependencies_changed") public val dependenciesChanged: Boolean = false,
    @SerialName("dependency_tool") public val dependencyTool: String? = null,
    @SerialName("commits") public val commits: List<SelfUpdateCommitDto> = emptyList(),
    @SerialName("source_id") public val sourceId: String? = null,
    @SerialName("source_name") public val sourceName: String? = null,
    @SerialName("last_result") public val lastResult: SelfUpdateRunResultDto? = null,
)

/** 一个待更新提交（契约快照的 commits 元素，最多 30 条，新到旧）。 */
@Serializable
public data class SelfUpdateCommitDto(
    @SerialName("short_id") public val shortId: String = "",
    @SerialName("summary") public val summary: String = "",
    @SerialName("committed_at") public val committedAt: String = "",
)

/**
 * 外部启动器最近一次真实执行的结果（契约快照的 last_result）。
 *
 * [stage] 是结束阶段，取 `request`、`precheck`、`verify`、`merge`、`dependencies` 或 `done`；
 * [finishedAtSeconds] 为 0 表示尚未结束。
 */
@Serializable
public data class SelfUpdateRunResultDto(
    @SerialName("success") public val success: Boolean = false,
    @SerialName("started_at") public val startedAtSeconds: Double = 0.0,
    @SerialName("finished_at") public val finishedAtSeconds: Double = 0.0,
    @SerialName("branch") public val branch: String = "",
    @SerialName("from_commit") public val fromCommit: String = "",
    @SerialName("to_commit") public val toCommit: String = "",
    @SerialName("from_version") public val fromVersion: String = "",
    @SerialName("to_version") public val toVersion: String = "",
    @SerialName("stage") public val stage: String = "",
    @SerialName("error_code") public val errorCode: String = "",
    @SerialName("error") public val error: String = "",
    @SerialName("rolled_back") public val rolledBack: Boolean = false,
    @SerialName("rollback_error") public val rollbackError: String = "",
    @SerialName("dependencies_synced") public val dependenciesSynced: Boolean = false,
    @SerialName("source_name") public val sourceName: String = "",
)

/**
 * 联网检查更新的请求体（`POST /api/webui/system/self-update/check` 与检查流）。
 *
 * [sourceId] 取 `github`、`cnb`、`custom`（源码部署）或 `pypi`、`tuna`、`aliyun`（包安装部署）；
 * [customPrefix] 只在 [sourceId] 为 `custom` 时使用，是不超过 2048 字符的 HTTPS 镜像前缀；
 * [force] 为 false 时复用服务端的 60 分钟检查缓存。
 */
@Serializable
public data class SelfUpdateCheckRequestDto(
    @SerialName("source_id") public val sourceId: String,
    @SerialName("custom_prefix") public val customPrefix: String = "",
    @SerialName("force") public val force: Boolean = true,
)

/**
 * 登记更新请求的请求体（`POST /api/webui/system/self-update/apply`）。
 *
 * [expectedCommit] 是防错位护栏：源码部署填 40 位提交 SHA，包安装部署填正式版本号，必须回填用户
 * 确认时看到的目标。
 */
@Serializable
public data class SelfUpdateApplyRequestDto(
    @SerialName("source_id") public val sourceId: String,
    @SerialName("custom_prefix") public val customPrefix: String = "",
    @SerialName("expected_commit") public val expectedCommit: String,
)

/**
 * 自更新检查流的一行（`POST /api/webui/system/self-update/check-stream`，NDJSON）。
 *
 * 行按 `type` 判别：`progress` 是给人看的阶段文案；`heartbeat` 是约 10 秒无事件时的保活行；
 * `result` 与 `error` 是终态，读到后流结束。HTTP 恒 200，业务失败也在流内表达。
 */
@OptIn(ExperimentalSerializationApi::class) // JsonClassDiscriminator 仍是实验 API，这里只用于声明 NDJSON 的判别字段。
@Serializable
@JsonClassDiscriminator("type")
public sealed interface SelfUpdateStreamEventDto {
    /** 检查阶段文案，语义不做解析。 */
    @Serializable
    @SerialName("progress")
    public data class Progress(
        @SerialName("message") public val message: String = "",
    ) : SelfUpdateStreamEventDto

    /** 保活行，不代表业务进度。 */
    @Serializable
    @SerialName("heartbeat")
    public data object Heartbeat : SelfUpdateStreamEventDto

    /** 终态：完整的检查状态。 */
    @Serializable
    @SerialName("result")
    public data class Completed(
        @SerialName("status") public val status: SelfUpdateStatusDto,
    ) : SelfUpdateStreamEventDto

    /** 终态：业务失败。 */
    @Serializable
    @SerialName("error")
    public data class Failed(
        @SerialName("message") public val message: String = "",
    ) : SelfUpdateStreamEventDto
}
