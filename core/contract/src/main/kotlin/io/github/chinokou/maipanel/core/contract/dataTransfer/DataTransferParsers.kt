package io.github.chinokou.maipanel.core.contract.dataTransfer

/*
 * 数据迁移域的解析规则（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `data-transfer.md` 第 0 节）。
 *
 * 枚举：DTO 保留服务端原文，解析函数把已知取值归一为枚举，未知取值归为 Unknown 且不抛出异常。
 * 未知阶段不折叠成失败，[DataTransferJobStatus.isTerminal] 对未知取值返回 false，轮询继续。
 * 进度与字节数只保留服务端给出的字段，不自行换算。
 */

/** 任务的种类（`kind`）。 */
public enum class DataTransferJobKind {
    /** 把实例数据打包成 zip 导出。 */
    Export,

    /** 上传 zip 覆盖导回实例。 */
    Import,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [DataTransferJobKind]：忽略 ASCII 大小写，其余（含 null）为 [DataTransferJobKind.Unknown]。 */
public fun parseDataTransferJobKind(value: String?): DataTransferJobKind =
    when (value?.lowercase()) {
        "export" -> DataTransferJobKind.Export
        "import" -> DataTransferJobKind.Import
        else -> DataTransferJobKind.Unknown
    }

/** [DataTransferJobDto] 的种类。 */
public fun DataTransferJobDto.jobKind(): DataTransferJobKind = parseDataTransferJobKind(kind)

/** 任务状态（`status`），按 `pending → running → completed | failed | cancelled` 迁移。 */
public enum class DataTransferJobStatus {
    /** 已创建，等待后台线程开始。 */
    Pending,

    /** 后台线程正在执行；进度封顶 99。 */
    Running,

    /** 完成；导出任务可以下载，进度为 100。 */
    Completed,

    /** 失败，失败阶段与原因在 `message` 与 `error` 里，进度保留失败时刻的值。 */
    Failed,

    /** 已取消，进度为 0；后台线程可能仍在收尾。 */
    Cancelled,

    /** 服务端取值缺失或无法识别；不按失败处理。 */
    Unknown,
}

/** 把服务端取值归一为 [DataTransferJobStatus]：忽略 ASCII 大小写，其余（含 null）为 [DataTransferJobStatus.Unknown]。 */
public fun parseDataTransferJobStatus(value: String?): DataTransferJobStatus =
    when (value?.lowercase()) {
        "pending" -> DataTransferJobStatus.Pending
        "running" -> DataTransferJobStatus.Running
        "completed" -> DataTransferJobStatus.Completed
        "failed" -> DataTransferJobStatus.Failed
        "cancelled" -> DataTransferJobStatus.Cancelled
        else -> DataTransferJobStatus.Unknown
    }

/** [DataTransferJobDto] 的状态。 */
public fun DataTransferJobDto.jobStatus(): DataTransferJobStatus = parseDataTransferJobStatus(status)

/** 是否为终态；`pending`、`running` 与未知取值都返回 false，轮询继续。 */
public fun DataTransferJobStatus.isTerminal(): Boolean =
    this == DataTransferJobStatus.Completed ||
        this == DataTransferJobStatus.Failed ||
        this == DataTransferJobStatus.Cancelled

/** [DataTransferJobDto] 是否到达终态。 */
public fun DataTransferJobDto.isTerminal(): Boolean = jobStatus().isTerminal()

/** 导出内容的顶层目录（`manifest.included` 元素与 `manifest.parts` 的键）。 */
public enum class DataTransferSection {
    /** 主配置目录，恒导出。 */
    Config,

    /** 数据目录，含数据库文件，恒导出。 */
    Data,

    /** 插件目录，由导出请求的开关决定。 */
    Plugins,

    /** 日志目录，由导出请求的开关决定。 */
    Logs,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [DataTransferSection]：忽略 ASCII 大小写，其余（含 null）为 [DataTransferSection.Unknown]。 */
public fun parseDataTransferSection(value: String?): DataTransferSection =
    when (value?.lowercase()) {
        "config" -> DataTransferSection.Config
        "data" -> DataTransferSection.Data
        "plugins" -> DataTransferSection.Plugins
        "logs" -> DataTransferSection.Logs
        else -> DataTransferSection.Unknown
    }

/** [DataTransferManifestDto] 本次包含的顶层目录，未知目录归为 [DataTransferSection.Unknown]。 */
public fun DataTransferManifestDto.includedSections(): List<DataTransferSection> = included.map(::parseDataTransferSection)
