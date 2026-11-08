package io.github.chinokou.maipanel.core.contract.memory

import java.time.Instant
import java.time.format.DateTimeParseException

/*
 * 记忆域第三组的解析规则（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `memory.md` 第 12、13、14、15 节）。
 *
 * 时间：除记忆包清单的 `created_at` 是 ISO-8601 文本外，本族时间字段一律是 UTC epoch 秒（浮点），
 * 统一经同包的 parseEpochSeconds 归一为 Instant；空值、NaN、无穷与越界值返回 null。
 * 枚举：DTO 保留服务端原文，解析函数把已知取值归一为枚举，未知取值归为 Unknown 且不抛出异常；
 * 任务状态与取消来源等字段的原文因此不会丢失。
 * 分页：本族没有游标，列表端点只有 limit 与 offset，默认值与上限按端点列在 [MemoryImportPages]。
 */

/** ISO-8601 文本（记忆包清单的 `created_at`）归一为 Instant；格式不符返回 null。 */
public fun parseIsoInstant(value: String?): Instant? {
    if (value.isNullOrEmpty()) {
        return null
    }
    return try {
        Instant.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }
}

/** 导入目标聊天流的最近活跃时刻。 */
public fun MemoryImportChatTargetDto.lastActiveInstant(): Instant? = parseEpochSeconds(lastActiveAt)

/** [MemoryImportTaskDto] 的创建时刻。 */
public fun MemoryImportTaskDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryImportTaskDto] 的开始时刻。 */
public fun MemoryImportTaskDto.startedInstant(): Instant? = parseEpochSeconds(startedAt)

/** [MemoryImportTaskDto] 的结束时刻。 */
public fun MemoryImportTaskDto.finishedInstant(): Instant? = parseEpochSeconds(finishedAt)

/** [MemoryImportTaskDto] 的更新时刻。 */
public fun MemoryImportTaskDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryImportTaskDto] 的取消请求时刻。 */
public fun MemoryImportTaskDto.cancelRequestedInstant(): Instant? = parseEpochSeconds(cancelRequestedAt)

/** [MemoryImportTaskDetailDto] 的创建时刻。 */
public fun MemoryImportTaskDetailDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryImportTaskDetailDto] 的开始时刻。 */
public fun MemoryImportTaskDetailDto.startedInstant(): Instant? = parseEpochSeconds(startedAt)

/** [MemoryImportTaskDetailDto] 的结束时刻。 */
public fun MemoryImportTaskDetailDto.finishedInstant(): Instant? = parseEpochSeconds(finishedAt)

/** [MemoryImportTaskDetailDto] 的更新时刻。 */
public fun MemoryImportTaskDetailDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryImportTaskDetailDto] 的取消请求时刻。 */
public fun MemoryImportTaskDetailDto.cancelRequestedInstant(): Instant? = parseEpochSeconds(cancelRequestedAt)

/** [MemoryImportTaskFileDto] 的创建时刻。 */
public fun MemoryImportTaskFileDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryImportTaskFileDto] 的更新时刻。 */
public fun MemoryImportTaskFileDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryImportChunkDto] 的更新时刻。 */
public fun MemoryImportChunkDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** 导入任务的来源通道。 */
public enum class MemoryImportTaskSource(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 上传文件导入。 */
    Upload("upload"),

    /** 粘贴文本导入。 */
    Paste("paste"),

    /** 扫描目录导入。 */
    RawScan("raw_scan"),

    /** LPMM OpenIE 导入。 */
    LpmmOpenie("lpmm_openie"),

    /** LPMM 存储转换。 */
    LpmmConvert("lpmm_convert"),

    /** 时序回填。 */
    TemporalBackfill("temporal_backfill"),

    /** MaiBot 消息库迁移。 */
    MaiBotMigration("maibot_migration"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImportTaskSource]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImportTaskSource(value: String?): MemoryImportTaskSource =
    MemoryImportTaskSource.entries.firstOrNull { source -> source.wireValue == value?.lowercase() }
        ?: MemoryImportTaskSource.Unknown

/** [MemoryImportTaskDto] 的来源通道。 */
public fun MemoryImportTaskDto.sourceKind(): MemoryImportTaskSource = parseMemoryImportTaskSource(source)

/** [MemoryImportTaskDetailDto] 的来源通道。 */
public fun MemoryImportTaskDetailDto.sourceKind(): MemoryImportTaskSource = parseMemoryImportTaskSource(source)

/** 导入任务状态；其余取值（含将来新增）由 [MemoryImportTaskStatus.Unknown] 表示，原文保留在 DTO 里。 */
public enum class MemoryImportTaskStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 排队中。 */
    Queued("queued"),

    /** 准备中。 */
    Preparing("preparing"),

    /** 运行中。 */
    Running("running"),

    /** 已完成。 */
    Completed("completed"),

    /** 已失败。 */
    Failed("failed"),

    /** 已请求取消，等待执行停下。 */
    CancelRequested("cancel_requested"),

    /** 已取消。 */
    Cancelled("cancelled"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImportTaskStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImportTaskStatus(value: String?): MemoryImportTaskStatus =
    MemoryImportTaskStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryImportTaskStatus.Unknown

/** [MemoryImportTaskDto] 的状态。 */
public fun MemoryImportTaskDto.statusKind(): MemoryImportTaskStatus = parseMemoryImportTaskStatus(status)

/** [MemoryImportTaskDetailDto] 的状态。 */
public fun MemoryImportTaskDetailDto.statusKind(): MemoryImportTaskStatus = parseMemoryImportTaskStatus(status)

/** 导入任务的取消来源；空串表示没有取消来源。 */
public enum class MemoryImportCancelOrigin(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 用户请求。 */
    UserRequest("user_request"),

    /** 运行时关闭。 */
    RuntimeShutdown("runtime_shutdown"),

    /** 父任务取消。 */
    ParentCancel("parent_cancel"),

    /** 没有取消来源（空串）。 */
    Empty(""),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImportCancelOrigin]：空串为 Empty，其余未知取值（含 null）为 Unknown。 */
public fun parseMemoryImportCancelOrigin(value: String?): MemoryImportCancelOrigin {
    if (value == null) {
        return MemoryImportCancelOrigin.Unknown
    }
    if (value.isEmpty()) {
        return MemoryImportCancelOrigin.Empty
    }
    return MemoryImportCancelOrigin.entries.firstOrNull { origin ->
        origin.wireValue == value.lowercase()
    } ?: MemoryImportCancelOrigin.Unknown
}

/** [MemoryImportTaskDto] 的取消来源。 */
public fun MemoryImportTaskDto.cancelOriginKind(): MemoryImportCancelOrigin = parseMemoryImportCancelOrigin(cancelOrigin)

/** [MemoryImportTaskDetailDto] 的取消来源。 */
public fun MemoryImportTaskDetailDto.cancelOriginKind(): MemoryImportCancelOrigin = parseMemoryImportCancelOrigin(cancelOrigin)

/** 导入文件的内容解析方式。 */
public enum class MemoryImportInputMode(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 纯文本。 */
    Text("text"),

    /** OpenIE JSON。 */
    Json("json"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImportInputMode]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImportInputMode(value: String?): MemoryImportInputMode =
    MemoryImportInputMode.entries.firstOrNull { mode -> mode.wireValue == value?.lowercase() }
        ?: MemoryImportInputMode.Unknown

/** [MemoryImportTaskFileDto] 的内容解析方式。 */
public fun MemoryImportTaskFileDto.inputModeKind(): MemoryImportInputMode = parseMemoryImportInputMode(inputMode)

/** 导入的去重策略。 */
public enum class MemoryImportDedupePolicy(
    /** 请求里的取值。 */
    public val wireValue: String,
) {
    /** 按内容哈希去重。 */
    ContentHash("content_hash"),

    /** 按导入清单去重。 */
    Manifest("manifest"),

    /** 不去重。 */
    None("none"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImportDedupePolicy]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImportDedupePolicy(value: String?): MemoryImportDedupePolicy =
    MemoryImportDedupePolicy.entries.firstOrNull { policy -> policy.wireValue == value?.lowercase() }
        ?: MemoryImportDedupePolicy.Unknown

/** 记忆归属范围：全局或某个聊天流。导入与记忆包共用这组取值。 */
public enum class MemoryScopeType(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 全局记忆。 */
    Global("global"),

    /** 聊天流范围。 */
    Chat("chat"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryScopeType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryScopeType(value: String?): MemoryScopeType =
    MemoryScopeType.entries.firstOrNull { scope -> scope.wireValue == value?.lowercase() } ?: MemoryScopeType.Unknown

/** [MemoryBundleListItemDto] 的归属范围。 */
public fun MemoryBundleListItemDto.scopeKind(): MemoryScopeType = parseMemoryScopeType(scopeType)

/** [MemoryBundleImportPayloadDto] 的安装范围。 */
public fun MemoryBundleImportPayloadDto.scopeKind(): MemoryScopeType = parseMemoryScopeType(scopeType)

/** [MemoryBundleImportResponseDto] 的安装范围；同版本已安装的短响应里缺省。 */
public fun MemoryBundleImportResponseDto.scopeKind(): MemoryScopeType = parseMemoryScopeType(scopeType)

/** 记忆包的内容级别。 */
public enum class MemoryBundleContentLevel(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 只导语义知识。 */
    Knowledge("knowledge"),

    /** 语义知识与完整状态表。 */
    Full("full"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryBundleContentLevel]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryBundleContentLevel(value: String?): MemoryBundleContentLevel =
    MemoryBundleContentLevel.entries.firstOrNull { level -> level.wireValue == value?.lowercase() }
        ?: MemoryBundleContentLevel.Unknown

/** [MemoryBundleListItemDto] 的内容级别。 */
public fun MemoryBundleListItemDto.contentLevelKind(): MemoryBundleContentLevel = parseMemoryBundleContentLevel(contentLevel)

/** [MemoryBundleManifestDto] 的内容级别。 */
public fun MemoryBundleManifestDto.contentLevelKind(): MemoryBundleContentLevel = parseMemoryBundleContentLevel(contentLevel)

/** [MemoryBundleImportResponseDto] 的内容级别。 */
public fun MemoryBundleImportResponseDto.contentLevelKind(): MemoryBundleContentLevel = parseMemoryBundleContentLevel(contentLevel)

/** 记忆包的清单格式版本；含图片的包为 v2。 */
public enum class MemoryBundleFormatVersion {
    /** 第一版格式。 */
    V1,

    /** 第二版格式，带图片记忆。 */
    V2,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端整数归一为 [MemoryBundleFormatVersion]；其余（含 null）为 Unknown。 */
public fun parseMemoryBundleFormatVersion(value: Int?): MemoryBundleFormatVersion =
    when (value) {
        1 -> MemoryBundleFormatVersion.V1
        2 -> MemoryBundleFormatVersion.V2
        else -> MemoryBundleFormatVersion.Unknown
    }

/** [MemoryBundleManifestDto] 的格式版本。 */
public fun MemoryBundleManifestDto.formatVersionKind(): MemoryBundleFormatVersion = parseMemoryBundleFormatVersion(formatVersion)

/** 记忆包清单的创建时刻（ISO-8601 文本）。 */
public fun MemoryBundleManifestDto.createdInstant(): Instant? = parseIsoInstant(createdAt)

/** 记忆包的安装记录状态。 */
public enum class MemoryBundleStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 已安装。 */
    Installed("installed"),

    /** 安装中。 */
    Installing("installing"),

    /** 安装失败。 */
    Failed("failed"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryBundleStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryBundleStatus(value: String?): MemoryBundleStatus =
    MemoryBundleStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryBundleStatus.Unknown

/** [MemoryBundleListItemDto] 的安装状态。 */
public fun MemoryBundleListItemDto.statusKind(): MemoryBundleStatus = parseMemoryBundleStatus(status)

/** 记忆包图片的检索可用状态。 */
public enum class MemoryBundleRetrievalStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 已关闭。 */
    Disabled("disabled"),

    /** 可用。 */
    Ready("ready"),

    /** 等待构建。 */
    Pending("pending"),

    /** 不可用。 */
    Unavailable("unavailable"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryBundleRetrievalStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryBundleRetrievalStatus(value: String?): MemoryBundleRetrievalStatus =
    MemoryBundleRetrievalStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryBundleRetrievalStatus.Unknown

/** [MemoryBundleImageStatsDto] 的检索状态。 */
public fun MemoryBundleImageStatsDto.retrievalStatusKind(): MemoryBundleRetrievalStatus = parseMemoryBundleRetrievalStatus(retrievalStatus)

/** 记忆包的安装模式；`restore` 要求完整内容级别与空目标库。 */
public enum class MemoryBundleInstallMode(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 合并安装。 */
    Merge("merge"),

    /** 还原安装。 */
    Restore("restore"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryBundleInstallMode]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryBundleInstallMode(value: String?): MemoryBundleInstallMode =
    MemoryBundleInstallMode.entries.firstOrNull { mode -> mode.wireValue == value?.lowercase() }
        ?: MemoryBundleInstallMode.Unknown

/** [MemoryBundleImportPayloadDto] 的安装模式。 */
public fun MemoryBundleImportPayloadDto.modeKind(): MemoryBundleInstallMode = parseMemoryBundleInstallMode(mode)

/** [MemoryBundleImportResponseDto] 实际使用的安装模式；短响应里缺省。 */
public fun MemoryBundleImportResponseDto.modeKind(): MemoryBundleInstallMode = parseMemoryBundleInstallMode(mode)

/** 记忆包导出选择器的范围类型。 */
public enum class MemoryBundleSelectorType(
    /** 请求里的取值。 */
    public val wireValue: String,
) {
    /** 全部。 */
    All("all"),

    /** 按来源。 */
    Source("source"),

    /** 按聊天流。 */
    Chat("chat"),

    /** 按已安装包。 */
    Package("package"),

    /** 按导入任务。 */
    ImportTask("import_task"),

    /** 按图片。 */
    Image("image"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryBundleSelectorType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryBundleSelectorType(value: String?): MemoryBundleSelectorType =
    MemoryBundleSelectorType.entries.firstOrNull { type -> type.wireValue == value?.lowercase() }
        ?: MemoryBundleSelectorType.Unknown

/** [MemoryBundleSelectorDto] 的范围类型。 */
public fun MemoryBundleSelectorDto.typeKind(): MemoryBundleSelectorType = parseMemoryBundleSelectorType(type)

/** [MemoryBundleListItemDto] 的安装时刻。 */
public fun MemoryBundleListItemDto.installedInstant(): Instant? = parseEpochSeconds(installedAt)

/** [MemoryBundleListItemDto] 的更新时刻。 */
public fun MemoryBundleListItemDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** 图片资产状态。 */
public enum class MemoryImageAssetStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 有效。 */
    Active("active"),

    /** 已删除。 */
    Deleted("deleted"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageAssetStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageAssetStatus(value: String?): MemoryImageAssetStatus =
    MemoryImageAssetStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryImageAssetStatus.Unknown

/** [MemoryImageAssetDto] 的状态。 */
public fun MemoryImageAssetDto.statusKind(): MemoryImageAssetStatus = parseMemoryImageAssetStatus(status)

/** [MemoryImageOccurrenceDto] 的状态；与资产共用 active 与 deleted 两个取值。 */
public fun MemoryImageOccurrenceDto.statusKind(): MemoryImageAssetStatus = parseMemoryImageAssetStatus(status)

/** 图片向量空间的状态；其余取值（含将来新增）保留在 DTO 原文里。 */
public enum class MemoryImageSpaceState(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 就绪。 */
    Ready("ready"),

    /** 不可用。 */
    Unavailable("unavailable"),

    /** 失败。 */
    Failed("failed"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageSpaceState]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageSpaceState(value: String?): MemoryImageSpaceState =
    MemoryImageSpaceState.entries.firstOrNull { state -> state.wireValue == value?.lowercase() }
        ?: MemoryImageSpaceState.Unknown

/** [MemoryImageStatusResponseDto] 的图片空间状态。 */
public fun MemoryImageStatusResponseDto.statusKind(): MemoryImageSpaceState = parseMemoryImageSpaceState(status)

/** [MemoryImageListResponseDto] 的图片空间状态。 */
public fun MemoryImageListResponseDto.statusKind(): MemoryImageSpaceState = parseMemoryImageSpaceState(status)

/** [MemoryImageReindexResponseDto] 的图片空间状态。 */
public fun MemoryImageReindexResponseDto.statusKind(): MemoryImageSpaceState = parseMemoryImageSpaceState(status)

/** [MemoryImageSearchResponseDto] 的图片空间状态。 */
public fun MemoryImageSearchResponseDto.statusKind(): MemoryImageSpaceState = parseMemoryImageSpaceState(status)

/** 图片出现记录的来源种类；其余取值（含将来新增）保留在 DTO 原文里。 */
public enum class MemoryImageOccurrenceSource(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 聊天消息。 */
    Chat("chat"),

    /** 记忆包。 */
    Bundle("bundle"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageOccurrenceSource]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageOccurrenceSource(value: String?): MemoryImageOccurrenceSource =
    MemoryImageOccurrenceSource.entries.firstOrNull { source -> source.wireValue == value?.lowercase() }
        ?: MemoryImageOccurrenceSource.Unknown

/** [MemoryImageOccurrenceDto] 的来源种类。 */
public fun MemoryImageOccurrenceDto.sourceKind(): MemoryImageOccurrenceSource = parseMemoryImageOccurrenceSource(sourceKind)

/** 图片认知的来源种类。 */
public enum class MemoryImageObservationSource(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 人工写入。 */
    Manual("manual"),

    /** 用户表述。 */
    UserStatement("user_statement"),

    /** 模型描述。 */
    ModelDescription("model_description"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageObservationSource]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageObservationSource(value: String?): MemoryImageObservationSource =
    MemoryImageObservationSource.entries.firstOrNull { source -> source.wireValue == value?.lowercase() }
        ?: MemoryImageObservationSource.Unknown

/** [MemoryImageObservationDto] 的来源种类。 */
public fun MemoryImageObservationDto.sourceKind(): MemoryImageObservationSource = parseMemoryImageObservationSource(sourceKind)

/** 图片认知的确认状态；其余取值（含将来新增）保留在 DTO 原文里。 */
public enum class MemoryImageObservationConfirmStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 已确认。 */
    Confirmed("confirmed"),

    /** 未确认。 */
    Unconfirmed("unconfirmed"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageObservationConfirmStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageObservationConfirmStatus(value: String?): MemoryImageObservationConfirmStatus =
    MemoryImageObservationConfirmStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryImageObservationConfirmStatus.Unknown

/** [MemoryImageObservationDto] 的确认状态。 */
public fun MemoryImageObservationDto.confirmStatusKind(): MemoryImageObservationConfirmStatus =
    parseMemoryImageObservationConfirmStatus(confirmStatus)

/** 图片关联的记忆类型。 */
public enum class MemoryImageLinkTargetType(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 段落。 */
    Paragraph("paragraph"),

    /** 实体。 */
    Entity("entity"),

    /** 关系。 */
    Relation("relation"),

    /** Episode。 */
    Episode("episode"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageLinkTargetType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageLinkTargetType(value: String?): MemoryImageLinkTargetType =
    MemoryImageLinkTargetType.entries.firstOrNull { type -> type.wireValue == value?.lowercase() }
        ?: MemoryImageLinkTargetType.Unknown

/** [MemoryImageLinkDto] 的目标类型。 */
public fun MemoryImageLinkDto.targetTypeKind(): MemoryImageLinkTargetType = parseMemoryImageLinkTargetType(targetType)

/** [MemoryImageLinkMemoryDto] 的目标类型。 */
public fun MemoryImageLinkMemoryDto.targetTypeKind(): MemoryImageLinkTargetType = parseMemoryImageLinkTargetType(targetType)

/** 图片关联的状态。 */
public enum class MemoryImageLinkStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 有效。 */
    Active("active"),

    /** 已失效。 */
    Invalid("invalid"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageLinkStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageLinkStatus(value: String?): MemoryImageLinkStatus =
    MemoryImageLinkStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryImageLinkStatus.Unknown

/** [MemoryImageLinkDto] 的状态。 */
public fun MemoryImageLinkDto.statusKind(): MemoryImageLinkStatus = parseMemoryImageLinkStatus(status)

/** [MemoryImageAssetDto] 的创建时刻。 */
public fun MemoryImageAssetDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryImageAssetDto] 的更新时刻。 */
public fun MemoryImageAssetDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryImageAssetDto] 的最近出现时刻。 */
public fun MemoryImageAssetDto.latestOccurrenceInstant(): Instant? = parseEpochSeconds(latestOccurrenceAt)

/** [MemoryImageOccurrenceDto] 的发生时刻。 */
public fun MemoryImageOccurrenceDto.occurredInstant(): Instant? = parseEpochSeconds(occurredAt)

/** [MemoryImageOccurrenceDto] 的创建时刻。 */
public fun MemoryImageOccurrenceDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryImageOccurrenceDto] 的更新时刻。 */
public fun MemoryImageOccurrenceDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryImageObservationDto] 的创建时刻。 */
public fun MemoryImageObservationDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryImageLinkDto] 的创建时刻。 */
public fun MemoryImageLinkDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryImageLinkDto] 的更新时刻。 */
public fun MemoryImageLinkDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** 图片后台任务的种类。 */
public enum class MemoryImageJobKind(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 图片嵌入任务。 */
    Embedding("embedding"),

    /** 描述补偿任务。 */
    Description("description"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageJobKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageJobKind(value: String?): MemoryImageJobKind =
    MemoryImageJobKind.entries.firstOrNull { kind -> kind.wireValue == value?.lowercase() } ?: MemoryImageJobKind.Unknown

/** [MemoryImageJobDto] 的种类。 */
public fun MemoryImageJobDto.kind(): MemoryImageJobKind = parseMemoryImageJobKind(kind)

/** 图片后台任务的状态；嵌入侧与描述侧共用这组取值。 */
public enum class MemoryImageJobStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 等待处理。 */
    Pending("pending"),

    /** 处理中。 */
    Running("running"),

    /** 已完成（嵌入侧）。 */
    Ready("ready"),

    /** 失败。 */
    Failed("failed"),

    /** 已完成（描述侧）。 */
    Done("done"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageJobStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageJobStatus(value: String?): MemoryImageJobStatus =
    MemoryImageJobStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryImageJobStatus.Unknown

/** [MemoryImageJobDto] 的状态。 */
public fun MemoryImageJobDto.statusKind(): MemoryImageJobStatus = parseMemoryImageJobStatus(status)

/** 图片写回任务的状态。 */
public enum class MemoryImageWritebackStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 等待处理。 */
    Pending("pending"),

    /** 已完成。 */
    Done("done"),

    /** 失败。 */
    Failed("failed"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageWritebackStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageWritebackStatus(value: String?): MemoryImageWritebackStatus =
    MemoryImageWritebackStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryImageWritebackStatus.Unknown

/** [MemoryImageWritebackJobDto] 的状态。 */
public fun MemoryImageWritebackJobDto.statusKind(): MemoryImageWritebackStatus = parseMemoryImageWritebackStatus(status)

/** [MemoryImageJobDto] 的更新时刻。 */
public fun MemoryImageJobDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryImageJobDto] 的租约到期时刻。 */
public fun MemoryImageJobDto.leaseUntilInstant(): Instant? = parseEpochSeconds(leaseUntil)

/** [MemoryImageWritebackJobDto] 的下次重试时刻。 */
public fun MemoryImageWritebackJobDto.retryInstant(): Instant? = parseEpochSeconds(retryAt)

/** [MemoryImageWritebackJobDto] 的更新时刻。 */
public fun MemoryImageWritebackJobDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** 图片回填一条结果的处理分类。 */
public enum class MemoryImageBackfillCategory(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 可处理。 */
    Ready("ready"),

    /** 已处理。 */
    Processed("processed"),

    /** 来源消息缺失。 */
    MissingSource("missing_source"),

    /** 聊天流缺失。 */
    MissingChat("missing_chat"),

    /** 图片文件缺失。 */
    MissingFile("missing_file"),

    /** 图片无效。 */
    InvalidImage("invalid_image"),

    /** 写入失败。 */
    WriteFailed("write_failed"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageBackfillCategory]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageBackfillCategory(value: String?): MemoryImageBackfillCategory =
    MemoryImageBackfillCategory.entries.firstOrNull { category -> category.wireValue == value?.lowercase() }
        ?: MemoryImageBackfillCategory.Unknown

/** [MemoryImageBackfillItemDto] 的分类。 */
public fun MemoryImageBackfillItemDto.categoryKind(): MemoryImageBackfillCategory = parseMemoryImageBackfillCategory(category)

/** 相似图检索的命中方式。 */
public enum class MemoryImageSearchMatchKind(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 内容哈希相同。 */
    ExactHash("exact_hash"),

    /** 视觉相似。 */
    VisualSimilar("visual_similar"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryImageSearchMatchKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryImageSearchMatchKind(value: String?): MemoryImageSearchMatchKind =
    MemoryImageSearchMatchKind.entries.firstOrNull { kind -> kind.wireValue == value?.lowercase() }
        ?: MemoryImageSearchMatchKind.Unknown

/** [MemoryImageSearchHitDto] 的命中方式。 */
public fun MemoryImageSearchHitDto.matchKind(): MemoryImageSearchMatchKind = parseMemoryImageSearchMatchKind(matchKind)

/** 检索调优任务的状态。 */
public enum class MemoryTuningTaskStatus(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 排队中。 */
    Queued("queued"),

    /** 运行中。 */
    Running("running"),

    /** 已请求取消。 */
    CancelRequested("cancel_requested"),

    /** 已完成。 */
    Completed("completed"),

    /** 已失败。 */
    Failed("failed"),

    /** 已取消。 */
    Cancelled("cancelled"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryTuningTaskStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTuningTaskStatus(value: String?): MemoryTuningTaskStatus =
    MemoryTuningTaskStatus.entries.firstOrNull { status -> status.wireValue == value?.lowercase() }
        ?: MemoryTuningTaskStatus.Unknown

/** [MemoryTuningTaskSummaryDto] 的状态。 */
public fun MemoryTuningTaskSummaryDto.statusKind(): MemoryTuningTaskStatus = parseMemoryTuningTaskStatus(status)

/** [MemoryTuningTaskDetailDto] 的状态。 */
public fun MemoryTuningTaskDetailDto.statusKind(): MemoryTuningTaskStatus = parseMemoryTuningTaskStatus(status)

/** 检索调优的优化目标。 */
public enum class MemoryTuningObjective(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 优先准确率。 */
    PrecisionPriority("precision_priority"),

    /** 平衡。 */
    Balanced("balanced"),

    /** 优先召回。 */
    RecallPriority("recall_priority"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryTuningObjective]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTuningObjective(value: String?): MemoryTuningObjective =
    MemoryTuningObjective.entries.firstOrNull { objective -> objective.wireValue == value?.lowercase() }
        ?: MemoryTuningObjective.Unknown

/** [MemoryTuningTaskSummaryDto] 的优化目标。 */
public fun MemoryTuningTaskSummaryDto.objectiveKind(): MemoryTuningObjective = parseMemoryTuningObjective(objective)

/** [MemoryTuningTaskDetailDto] 的优化目标。 */
public fun MemoryTuningTaskDetailDto.objectiveKind(): MemoryTuningObjective = parseMemoryTuningObjective(objective)

/** [MemoryTuningSettingsDto] 的默认优化目标。 */
public fun MemoryTuningSettingsDto.defaultObjectiveKind(): MemoryTuningObjective = parseMemoryTuningObjective(defaultObjective)

/** 检索调优的档位。 */
public enum class MemoryTuningIntensity(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 快速。 */
    Quick("quick"),

    /** 标准。 */
    Standard("standard"),

    /** 深入。 */
    Deep("deep"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryTuningIntensity]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTuningIntensity(value: String?): MemoryTuningIntensity =
    MemoryTuningIntensity.entries.firstOrNull { intensity -> intensity.wireValue == value?.lowercase() }
        ?: MemoryTuningIntensity.Unknown

/** [MemoryTuningTaskSummaryDto] 的档位。 */
public fun MemoryTuningTaskSummaryDto.intensityKind(): MemoryTuningIntensity = parseMemoryTuningIntensity(intensity)

/** [MemoryTuningTaskDetailDto] 的档位。 */
public fun MemoryTuningTaskDetailDto.intensityKind(): MemoryTuningIntensity = parseMemoryTuningIntensity(intensity)

/** [MemoryTuningSettingsDto] 的默认档位。 */
public fun MemoryTuningSettingsDto.defaultIntensityKind(): MemoryTuningIntensity = parseMemoryTuningIntensity(defaultIntensity)

/** 稀疏检索模式。 */
public enum class MemoryTuningSparseMode(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 自动。 */
    Auto("auto"),

    /** 混合。 */
    Hybrid("hybrid"),

    /** 只用回退。 */
    FallbackOnly("fallback_only"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryTuningSparseMode]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTuningSparseMode(value: String?): MemoryTuningSparseMode =
    MemoryTuningSparseMode.entries.firstOrNull { mode -> mode.wireValue == value?.lowercase() }
        ?: MemoryTuningSparseMode.Unknown

/** [MemoryTuningSparseDto] 的模式。 */
public fun MemoryTuningSparseDto.modeKind(): MemoryTuningSparseMode = parseMemoryTuningSparseMode(mode)

/** 融合方法。 */
public enum class MemoryTuningFusionMethod(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 带权 RRF。 */
    WeightedRrf("weighted_rrf"),

    /** 旧的 alpha 融合。 */
    AlphaLegacy("alpha_legacy"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryTuningFusionMethod]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTuningFusionMethod(value: String?): MemoryTuningFusionMethod =
    MemoryTuningFusionMethod.entries.firstOrNull { method -> method.wireValue == value?.lowercase() }
        ?: MemoryTuningFusionMethod.Unknown

/** [MemoryTuningFusionDto] 的融合方法。 */
public fun MemoryTuningFusionDto.methodKind(): MemoryTuningFusionMethod = parseMemoryTuningFusionMethod(method)

/** 向量池模式。 */
public enum class MemoryTuningVectorPoolMode(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 单一向量池。 */
    Single("single"),

    /** 双向量池。 */
    Dual("dual"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryTuningVectorPoolMode]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTuningVectorPoolMode(value: String?): MemoryTuningVectorPoolMode =
    MemoryTuningVectorPoolMode.entries.firstOrNull { mode -> mode.wireValue == value?.lowercase() }
        ?: MemoryTuningVectorPoolMode.Unknown

/** [MemoryTuningVectorPoolsDto] 的模式。 */
public fun MemoryTuningVectorPoolsDto.modeKind(): MemoryTuningVectorPoolMode = parseMemoryTuningVectorPoolMode(mode)

/** 调优报告格式；服务端识别不了时回退 md。 */
public enum class MemoryTuningReportFormat(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** Markdown。 */
    Markdown("md"),

    /** JSON。 */
    Json("json"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryTuningReportFormat]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTuningReportFormat(value: String?): MemoryTuningReportFormat =
    MemoryTuningReportFormat.entries.firstOrNull { format -> format.wireValue == value?.lowercase() }
        ?: MemoryTuningReportFormat.Unknown

/** [MemoryTuningReportResponseDto] 的格式。 */
public fun MemoryTuningReportResponseDto.formatKind(): MemoryTuningReportFormat = parseMemoryTuningReportFormat(format)

/** [MemoryTuningTaskSummaryDto] 的创建时刻。 */
public fun MemoryTuningTaskSummaryDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryTuningTaskSummaryDto] 的开始时刻。 */
public fun MemoryTuningTaskSummaryDto.startedInstant(): Instant? = parseEpochSeconds(startedAt)

/** [MemoryTuningTaskSummaryDto] 的结束时刻。 */
public fun MemoryTuningTaskSummaryDto.finishedInstant(): Instant? = parseEpochSeconds(finishedAt)

/** [MemoryTuningTaskSummaryDto] 的更新时刻。 */
public fun MemoryTuningTaskSummaryDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryTuningTaskDetailDto] 的创建时刻。 */
public fun MemoryTuningTaskDetailDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryTuningTaskDetailDto] 的开始时刻。 */
public fun MemoryTuningTaskDetailDto.startedInstant(): Instant? = parseEpochSeconds(startedAt)

/** [MemoryTuningTaskDetailDto] 的结束时刻。 */
public fun MemoryTuningTaskDetailDto.finishedInstant(): Instant? = parseEpochSeconds(finishedAt)

/** [MemoryTuningTaskDetailDto] 的更新时刻。 */
public fun MemoryTuningTaskDetailDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryTuningApplyLogDto] 的应用时刻。 */
public fun MemoryTuningApplyLogDto.appliedInstant(): Instant? = parseEpochSeconds(appliedAt)

/** [MemoryTuningRoundDto] 的创建时刻。 */
public fun MemoryTuningRoundDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryTuningApplyResponseDto] 的应用时刻。 */
public fun MemoryTuningApplyResponseDto.appliedInstant(): Instant? = parseEpochSeconds(appliedAt)

/** [MemoryTuningRollbackResponseDto] 的回滚时刻。 */
public fun MemoryTuningRollbackResponseDto.rolledBackInstant(): Instant? = parseEpochSeconds(rolledBackAt)

/** 记忆导入、记忆包、图片记忆与检索调优的分页口径（契约快照 `memory.md` 第 12、13、14、15 节）。 */
public object MemoryImportPages {
    /** 导入任务列表的默认 `limit`，上限 200。 */
    public const val IMPORT_TASK_LIST_DEFAULT: Int = 50

    /** 导入任务列表允许的最大 `limit`。 */
    public const val IMPORT_TASK_LIST_MAX: Int = 200

    /** 导入分块列表的默认 `limit`，上限 200；服务端内部还会再夹到 500。 */
    public const val IMPORT_CHUNKS_DEFAULT: Int = 50

    /** 导入分块列表允许的最大 `limit`。 */
    public const val IMPORT_CHUNKS_MAX: Int = 200

    /** 记忆包列表的默认 `limit`，上限 200。 */
    public const val BUNDLE_LIST_DEFAULT: Int = 50

    /** 记忆包列表允许的最大 `limit`。 */
    public const val BUNDLE_LIST_MAX: Int = 200

    /** 图片资产列表的默认 `limit`，上限 500。 */
    public const val IMAGE_LIST_DEFAULT: Int = 50

    /** 图片资产列表允许的最大 `limit`。 */
    public const val IMAGE_LIST_MAX: Int = 500

    /** 图片后台任务列表的默认 `limit`，上限 200。 */
    public const val IMAGE_JOB_LIST_DEFAULT: Int = 50

    /** 图片后台任务列表允许的最大 `limit`。 */
    public const val IMAGE_JOB_LIST_MAX: Int = 200

    /** 图片写回队列的默认 `limit`，上限 200。 */
    public const val IMAGE_WRITEBACK_LIST_DEFAULT: Int = 25

    /** 图片写回队列允许的最大 `limit`。 */
    public const val IMAGE_WRITEBACK_LIST_MAX: Int = 200

    /** 相似图检索的默认 `limit`，上限 100。 */
    public const val IMAGE_SEARCH_DEFAULT: Int = 8

    /** 相似图检索允许的最大 `limit`。 */
    public const val IMAGE_SEARCH_MAX: Int = 100

    /** 历史消息回填的默认 `limit`（本轮扫描消息数），上限 5000。 */
    public const val IMAGE_BACKFILL_DEFAULT: Int = 500

    /** 历史消息回填允许的最大 `limit`。 */
    public const val IMAGE_BACKFILL_MAX: Int = 5000

    /** 调优任务列表的默认 `limit`，上限 200。 */
    public const val TUNING_TASK_LIST_DEFAULT: Int = 50

    /** 调优任务列表允许的最大 `limit`。 */
    public const val TUNING_TASK_LIST_MAX: Int = 200

    /** 调优轮次分页的默认 `limit`，上限 200。 */
    public const val TUNING_ROUNDS_DEFAULT: Int = 50

    /** 调优轮次分页允许的最大 `limit`。 */
    public const val TUNING_ROUNDS_MAX: Int = 200
}
