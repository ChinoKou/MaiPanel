package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.memory.parseEpochSeconds
import io.github.chinokou.maipanel.core.contract.parseServerLocalDateTime
import java.time.Instant
import java.time.LocalDateTime

/** 自更新的部署形态（契约快照 `system.md` 的 `deployment_type`）。 */
public enum class SelfUpdateDeploymentType(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 源码部署，可以拉取提交并快进。 */
    Git("git"),

    /** 包安装部署，更新走 PyPI 索引。 */
    Package("package"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [SelfUpdateDeploymentType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseSelfUpdateDeploymentType(value: String?): SelfUpdateDeploymentType =
    when (value?.lowercase()) {
        SelfUpdateDeploymentType.Git.wireValue -> SelfUpdateDeploymentType.Git
        SelfUpdateDeploymentType.Package.wireValue -> SelfUpdateDeploymentType.Package
        else -> SelfUpdateDeploymentType.Unknown
    }

/** [SelfUpdateStatusDto] 的部署形态。 */
public fun SelfUpdateStatusDto.deploymentTypeKind(): SelfUpdateDeploymentType = parseSelfUpdateDeploymentType(deploymentType)

/** 自更新的阻断原因码（契约快照 `system.md` 的 blockers）。 */
public enum class SelfUpdateBlocker(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 未找到 Git。 */
    GitMissing("git_missing"),

    /** 当前部署不是 Git 仓库。 */
    NotGitRepo("not_git_repo"),

    /** 当前不在任何分支。 */
    DetachedHead("detached_head"),

    /** 只支持 `main` 与 `dev` 分支自更新。 */
    UnsupportedBranch("unsupported_branch"),

    /** 工作区有未提交改动。 */
    DirtyWorktree("dirty_worktree"),

    /** 本地有远端没有的提交，无法快进。 */
    Diverged("diverged"),

    /** 本次更新含依赖变更，但找不到 uv 或 pip。 */
    NoDependencyTool("no_dependency_tool"),

    /** 本次更新改了 Python 版本要求。 */
    PythonRequirementChanged("python_requirement_changed"),

    /** 包安装部署缺少 uv。 */
    UvMissing("uv_missing"),

    /** 包安装部署不是 uv tool 安装。 */
    NotUvTool("not_uv_tool"),

    /** 包安装部署没有通过外部启动器启动。 */
    PackageRunnerMissing("package_runner_missing"),

    /** 同一环境还有其它实例在运行。 */
    OtherInstancesRunning("other_instances_running"),

    /** 工具环境正在更新。 */
    PackageBusy("package_busy"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [SelfUpdateBlocker]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseSelfUpdateBlocker(value: String?): SelfUpdateBlocker {
    val normalized: String = value?.lowercase().orEmpty()
    return SelfUpdateBlocker.entries.firstOrNull { blocker -> blocker.wireValue == normalized && blocker != SelfUpdateBlocker.Unknown }
        ?: SelfUpdateBlocker.Unknown
}

/** [SelfUpdateStatusDto] 的阻断原因；服务端给出未知原因时保留一项 [SelfUpdateBlocker.Unknown]。 */
public fun SelfUpdateStatusDto.blockerKinds(): List<SelfUpdateBlocker> = blockers.map(::parseSelfUpdateBlocker)

/** 上次成功联网检查的时刻；本进程没有检查过时为 null。 */
public fun SelfUpdateStatusDto.checkedInstant(): Instant? = parseEpochSeconds(checkedAtSeconds)

/** 外部启动器本次执行的开始时刻；0 按缺少时间处理。 */
public fun SelfUpdateRunResultDto.startedInstant(): Instant? = epochSecondOrNull(startedAtSeconds)

/** 外部启动器本次执行的结束时刻；0 表示尚未结束，返回 null。 */
public fun SelfUpdateRunResultDto.finishedInstant(): Instant? = epochSecondOrNull(finishedAtSeconds)

/** 0 表示“未提供或未开始”，其余按 UTC epoch 秒解析。 */
private fun epochSecondOrNull(value: Double): Instant? = value.takeIf { seconds -> seconds > 0.0 }?.let(::parseEpochSeconds)

/** 待更新提交的提交时刻；缺失或无法解析时返回 null，保留服务端本地日期时间。 */
public fun SelfUpdateCommitDto.committedLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(committedAt)
