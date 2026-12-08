package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.contract.memory.parseEpochSeconds
import io.github.chinokou.maipanel.core.contract.parseServerLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.time.Instant
import java.time.LocalDateTime

/*
 * 语料域的形态归一（docs/ARCHITECTURE.md §2 第 6 条）。
 *
 * 时间：人物、表达方式与审核日志是 epoch 秒（浮点），归一为 Instant；epoch 秒的换算复用记忆域已公开的
 * parseEpochSeconds，避免同一套换算写出第二份实现。黑话的两个时间字段是数据库文本直出，带空格分隔符，
 * 单独归一为 LocalDateTime。导入导出与向量索引是 ISO-8601 文本，交给公共的 parseServerLocalDateTime。
 * 枚举：DTO 保留服务端原文，解析函数忽略 ASCII 大小写，未知取值归为 Unknown 且不抛异常。
 * 批量与导入结果：整体结果取响应信封的 success，逐项结果取计数或 results 列表，两者分开读取。
 */

// ---------------------------------------------------------------- 时间

/** 人物的首次认识时刻（epoch 秒）；没有记录时为 null。 */
public fun PersonInfoDto.knowSinceInstant(): Instant? = parseEpochSeconds(knowSince)

/** 人物的最近接触时刻（epoch 秒）；没有记录时为 null。 */
public fun PersonInfoDto.lastKnowInstant(): Instant? = parseEpochSeconds(lastKnow)

/** 表达方式的最近活跃时刻；服务端用 0 表示无记录，这里同样返回 null。 */
public fun ExpressionDto.lastActiveInstant(): Instant? =
    if (lastActiveTime <= 0.0) {
        null
    } else {
        parseEpochSeconds(lastActiveTime)
    }

/** 表达方式的创建时刻（epoch 秒）；没有记录时为 null。 */
public fun ExpressionDto.createInstant(): Instant? = parseEpochSeconds(createDate)

/** 审核日志的创建时刻（epoch 秒）；服务端解析失败时写 0，这里返回 null。 */
public fun ExpressionReviewLogDto.createdInstant(): Instant? =
    if (createdAt <= 0.0) {
        null
    } else {
        parseEpochSeconds(createdAt)
    }

/** 审核日志被人工救回的时刻（epoch 秒）；没有救回记录时为 null。 */
public fun ExpressionReviewLogDto.rescuedInstant(): Instant? = parseEpochSeconds(rescuedAt)

/** 切片的写作时间（ISO-8601 文本）；`last_active_time` 为空或无法解析时返回 null。 */
public fun ExpressionExportItemDto.lastActiveLocalDateTime(): LocalDateTime? = lastActiveTime?.let(::parseServerLocalDateTime)

/** 切片的创建时间（ISO-8601 文本）；`create_time` 为空或无法解析时返回 null。 */
public fun ExpressionExportItemDto.createLocalDateTime(): LocalDateTime? = createTime?.let(::parseServerLocalDateTime)

/** 表达方式导出时间（ISO-8601 文本）。 */
public fun ExpressionExportResponseDto.exportedLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(exportedAt)

/** 黑话导出时间（ISO-8601 文本）。 */
public fun JargonExportResponseDto.exportedLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(exportedAt)

/** 向量分组的最近使用时刻（epoch 秒）；文本或空值时返回 null。 */
public fun ExpressionVectorSpaceDto.lastUsedInstant(): Instant? {
    val raw = lastUsedAt ?: return null
    val epochSeconds: Double? = raw.doubleOrNull ?: raw.contentOrNull?.toDoubleOrNull()
    return if (epochSeconds != null && epochSeconds > 0.0) {
        parseEpochSeconds(epochSeconds)
    } else {
        null
    }
}

/** 向量分组的最近使用时间（ISO-8601 文本）；数字时间戳或从未使用过时为 null。 */
public fun ExpressionVectorSpaceDto.lastUsedLocalDateTime(): LocalDateTime? {
    val raw = lastUsedAt ?: return null
    if (!raw.isString) return null
    return raw.contentOrNull?.let(::parseServerLocalDateTime)
}

/** 表达聚类索引的生成时间（ISO-8601 文本）；索引不存在时为 null。 */
public fun ExpressionClusterListResponseDto.generatedLocalDateTime(): LocalDateTime? = generatedAt?.let(::parseServerLocalDateTime)

/** 表达聚类索引的更新时间（ISO-8601 文本）；索引不存在时为 null。 */
public fun ExpressionClusterListResponseDto.updatedLocalDateTime(): LocalDateTime? = updatedAt?.let(::parseServerLocalDateTime)

/**
 * 解析黑话的数据库时间文本（`YYYY-MM-DD HH:MM:SS.ffffff`）。
 *
 * 服务端原样输出 SQLite 的 DateTime 文本，分隔符是空格；空串、缺失与无法解析的文本返回 null。
 */
public fun parseJargonDatabaseTimestamp(text: String?): LocalDateTime? {
    if (text.isNullOrBlank()) {
        return null
    }
    return parseServerLocalDateTime(text.replaceFirst(' ', 'T'))
}

/** 黑话的创建时间；空值为空串。 */
public fun JargonDto.createdLocalDateTime(): LocalDateTime? = parseJargonDatabaseTimestamp(createdTimestamp)

/** 黑话的更新时间；空值为空串。 */
public fun JargonDto.updatedLocalDateTime(): LocalDateTime? = parseJargonDatabaseTimestamp(updatedTimestamp)

// ---------------------------------------------------------------- 枚举

/** 表达方式的最后修改来源（`modified_by`）。 */
public enum class ExpressionModifier {
    /** AI 审核产生的修改。 */
    Ai,

    /** 人工审核产生的修改。 */
    User,

    /** 服务端取值无法识别。 */
    Unknown,
}

private const val MODIFIER_AI: String = "ai"
private const val MODIFIER_USER: String = "user"

/**
 * 把服务端取值归一为 [ExpressionModifier]；null 表示没有修改来源，返回 null。
 *
 * 响应里是小写，导出条目里是大写，这里忽略 ASCII 大小写统一识别；其余非空取值为 [ExpressionModifier.Unknown]。
 */
public fun parseExpressionModifier(value: String?): ExpressionModifier? =
    when (value?.lowercase()) {
        null -> null
        MODIFIER_AI -> ExpressionModifier.Ai
        MODIFIER_USER -> ExpressionModifier.User
        else -> ExpressionModifier.Unknown
    }

/** [ExpressionDto] 的最后修改来源。 */
public fun ExpressionDto.modifierKind(): ExpressionModifier? = parseExpressionModifier(modifiedBy)

/** [ExpressionClusterMemberDto] 的最后修改来源。 */
public fun ExpressionClusterMemberDto.modifierKind(): ExpressionModifier? = parseExpressionModifier(modifiedBy)

/** [ExpressionExportItemDto] 的最后修改来源。 */
public fun ExpressionExportItemDto.modifierKind(): ExpressionModifier? = parseExpressionModifier(modifiedBy)

/**
 * 导入表达方式时按服务端口径取修改来源：非法值按 null（导入被忽略大小写，非法来源不阻断条目）。
 */
public fun ExpressionExportItemDto.importModifier(): ExpressionModifier? =
    when (val modifier: ExpressionModifier? = modifierKind()) {
        null, ExpressionModifier.Unknown -> null
        else -> modifier
    }

/** 黑话的创建来源（`created_by`）。 */
@Serializable
public enum class JargonCreator(
    /** 服务端取值。 */
    public val wireValue: String,
) {
    /** AI 创建。 */
    @SerialName("AI")
    Ai("AI"),

    /** 人工创建。 */
    @SerialName("MANUAL")
    Manual("MANUAL"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [JargonCreator]：忽略 ASCII 大小写，其余（含 null）为 [JargonCreator.Unknown]。 */
public fun parseJargonCreator(value: String?): JargonCreator =
    when (value?.uppercase()) {
        JargonCreator.Ai.wireValue -> JargonCreator.Ai
        JargonCreator.Manual.wireValue -> JargonCreator.Manual
        else -> JargonCreator.Unknown
    }

/** [JargonDto] 的创建来源。 */
public fun JargonDto.creatorKind(): JargonCreator = parseJargonCreator(createdBy)

/** [JargonExportItemDto] 的创建来源。 */
public fun JargonExportItemDto.creatorKind(): JargonCreator = parseJargonCreator(createdBy)

/** 语料归属聊天流的类型；旧库迁移与黑话导出目标共用这两个取值。 */
public enum class CorpusChatType {
    /** 群聊。 */
    Group,

    /** 私聊。 */
    Private,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val CHAT_TYPE_GROUP: String = "group"
private const val CHAT_TYPE_PRIVATE: String = "private"

/** 把服务端取值归一为 [CorpusChatType]：忽略 ASCII 大小写，其余（含 null）为 [CorpusChatType.Unknown]。 */
public fun parseCorpusChatType(value: String?): CorpusChatType =
    when (value?.lowercase()) {
        CHAT_TYPE_GROUP -> CorpusChatType.Group
        CHAT_TYPE_PRIVATE -> CorpusChatType.Private
        else -> CorpusChatType.Unknown
    }

/** 旧库分组的聊天类型（`chat_type`）。 */
public fun LegacyExpressionImportGroupDto.chatTypeKind(): CorpusChatType = parseCorpusChatType(chatType)

/** 黑话导出目标的聊天类型（`targets[].type`）。 */
public fun JargonExportTargetDto.targetTypeKind(): CorpusChatType = parseCorpusChatType(type)

/** 表达向量分组的状态（`items[].state`）。 */
public enum class ExpressionVectorSpaceState {
    /** 当前生效的分组。 */
    Active,

    /** 正在同步的分组。 */
    Syncing,

    /** 已归档、可删除的分组。 */
    Saved,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val VECTOR_SPACE_ACTIVE: String = "active"
private const val VECTOR_SPACE_SYNCING: String = "syncing"
private const val VECTOR_SPACE_SAVED: String = "saved"

/** 把服务端取值归一为 [ExpressionVectorSpaceState]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseExpressionVectorSpaceState(value: String?): ExpressionVectorSpaceState =
    when (value?.lowercase()) {
        VECTOR_SPACE_ACTIVE -> ExpressionVectorSpaceState.Active
        VECTOR_SPACE_SYNCING -> ExpressionVectorSpaceState.Syncing
        VECTOR_SPACE_SAVED -> ExpressionVectorSpaceState.Saved
        else -> ExpressionVectorSpaceState.Unknown
    }

/** [ExpressionVectorSpaceDto] 的状态；能否删除仍以服务端返回的 `can_delete` 为准，不按状态推断。 */
public fun ExpressionVectorSpaceDto.stateKind(): ExpressionVectorSpaceState = parseExpressionVectorSpaceState(state)

/** 表达向量索引的整体补建状态（`GET /api/webui/expression/runtime/vectors/spaces` 的 `state`）。 */
public enum class ExpressionVectorIndexState {
    /** 正在同步。 */
    Syncing,

    /** 补建失败。 */
    Failed,

    /** 就绪。 */
    Ready,

    /** 没有可用的向量分组。 */
    Empty,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val VECTOR_INDEX_SYNCING: String = "syncing"
private const val VECTOR_INDEX_FAILED: String = "failed"
private const val VECTOR_INDEX_READY: String = "ready"
private const val VECTOR_INDEX_EMPTY: String = "empty"

/** 把服务端取值归一为 [ExpressionVectorIndexState]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseExpressionVectorIndexState(value: String?): ExpressionVectorIndexState =
    when (value?.lowercase()) {
        VECTOR_INDEX_SYNCING -> ExpressionVectorIndexState.Syncing
        VECTOR_INDEX_FAILED -> ExpressionVectorIndexState.Failed
        VECTOR_INDEX_READY -> ExpressionVectorIndexState.Ready
        VECTOR_INDEX_EMPTY -> ExpressionVectorIndexState.Empty
        else -> ExpressionVectorIndexState.Unknown
    }

/** 表达向量索引的整体补建状态。 */
public fun ExpressionVectorSpacesResponseDto.indexStateKind(): ExpressionVectorIndexState = parseExpressionVectorIndexState(state)

/** 表达向量历史补建进度（`GET /api/webui/expression/vector-build-progress` 的 `status`）。 */
public enum class ExpressionVectorBuildStatus {
    /** 向量表达关闭。 */
    Disabled,

    /** 未配置 embedding 模型。 */
    Unconfigured,

    /** 索引模型与当前配置不一致，旧向量不计入完成。 */
    WaitingProfile,

    /** 补建完成。 */
    Completed,

    /** 正在补建。 */
    Running,

    /** 等待补建。 */
    Pending,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val BUILD_STATUS_DISABLED: String = "disabled"
private const val BUILD_STATUS_UNCONFIGURED: String = "unconfigured"
private const val BUILD_STATUS_WAITING_PROFILE: String = "waiting_profile"
private const val BUILD_STATUS_COMPLETED: String = "completed"
private const val BUILD_STATUS_RUNNING: String = "running"
private const val BUILD_STATUS_PENDING: String = "pending"

/** 把服务端取值归一为 [ExpressionVectorBuildStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseExpressionVectorBuildStatus(value: String?): ExpressionVectorBuildStatus =
    when (value?.lowercase()) {
        BUILD_STATUS_DISABLED -> ExpressionVectorBuildStatus.Disabled
        BUILD_STATUS_UNCONFIGURED -> ExpressionVectorBuildStatus.Unconfigured
        BUILD_STATUS_WAITING_PROFILE -> ExpressionVectorBuildStatus.WaitingProfile
        BUILD_STATUS_COMPLETED -> ExpressionVectorBuildStatus.Completed
        BUILD_STATUS_RUNNING -> ExpressionVectorBuildStatus.Running
        BUILD_STATUS_PENDING -> ExpressionVectorBuildStatus.Pending
        else -> ExpressionVectorBuildStatus.Unknown
    }

/** [ExpressionVectorBuildProgressDto] 的补建状态。 */
public fun ExpressionVectorBuildProgressDto.statusKind(): ExpressionVectorBuildStatus = parseExpressionVectorBuildStatus(status)

// ---------------------------------------------------------------- 可空字段

/** 人物显示名，按服务端口径依次回退：称呼、平台昵称、平台用户 ID。 */
public fun PersonInfoDto.displayName(): String =
    personName?.takeUnless { it.isBlank() }
        ?: nickname?.takeUnless { it.isBlank() }
        ?: userId

/** 表达方式是否全局记录；服务端用空串 `chat_id` 表示全局。 */
public fun ExpressionDto.isGlobalRecord(): Boolean = chatId.isEmpty()

/** 聊天流条目是否可以作为表达方式筛选目标；`expression_count` 只有 `/expression/chats` 恒有值。 */
public fun ChatInfoDto.hasExpressionCount(): Boolean = expressionCount != null

// ---------------------------------------------------------------- 批量与导入结果

/** 批量导入的逐项结果计数；整体结果看响应信封的 `success`，逐项失败看这里。 */
public data class CorpusImportCounts(
    /** 成功导入的条目数。 */
    public val imported: Int,
    /** 跳过（目标内重复等）的条目数。 */
    public val skipped: Int,
    /** 失败的条目数。 */
    public val failed: Int,
) {
    /** 本次导入涉及的条目总数。 */
    public val total: Int get() = imported + skipped + failed

    /** 是否存在逐项失败；与整体结果分开判断。 */
    public val hasItemFailures: Boolean get() = failed > 0
}

/** 表达方式导入的逐项计数。 */
public fun ExpressionImportResponseDto.importCounts(): CorpusImportCounts =
    CorpusImportCounts(imported = importedCount, skipped = skippedCount, failed = failedCount)

/** 黑话导入的逐项计数。 */
public fun JargonImportResponseDto.importCounts(): CorpusImportCounts =
    CorpusImportCounts(imported = importedCount, skipped = skippedCount, failed = failedCount)

/** 旧版表达方式导入的逐项计数；未提供映射的旧聊天流数另见 `ignored_group_count`。 */
public fun LegacyExpressionImportResponseDto.importCounts(): CorpusImportCounts =
    CorpusImportCounts(imported = importedCount, skipped = skippedCount, failed = failedCount)

/** 人物批量删除是否存在逐项失败；失败 ID 见 `failed_ids`。 */
public fun PersonBatchDeleteResponseDto.hasItemFailures(): Boolean = failedCount > 0

/** 表达方式批量审核是否存在逐项失败。 */
public fun ExpressionReviewBatchResponseDto.hasItemFailures(): Boolean = failed > 0

/** 表达方式批量审核里未成功的条目 ID；逐项失败以 results 为准。 */
public fun ExpressionReviewBatchResponseDto.failedItemIds(): List<Long> =
    results.filterNot { result -> result.success }.map { result -> result.id }
