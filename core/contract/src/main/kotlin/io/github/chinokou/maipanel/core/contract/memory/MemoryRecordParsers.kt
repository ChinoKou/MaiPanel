package io.github.chinokou.maipanel.core.contract.memory

import java.time.DateTimeException
import java.time.Instant

/*
 * 记忆域第一组的解析规则（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `memory.md` 第 0 节）。
 *
 * 时间：快照第 0 节规定本族时间字段一律是 UTC epoch 秒（浮点），没有 ISO 文本，也没有本地时间与
 * 带时区文本的区分。这里统一归一为 Instant；空值、NaN、无穷与越界值返回 null。
 * 枚举：DTO 保留服务端原文，解析函数把已知取值归一为枚举，未知取值归为 Unknown 且不抛出异常。
 * 分页：本族没有游标与 offset，只有 limit（服务端对越界返回 422），默认值与上限按端点列在 [MemoryRecordPages]。
 */

/** 把 UTC epoch 秒归一为 Instant；null、非有限值与越界值返回 null，不抛出异常。 */
public fun parseEpochSeconds(value: Double?): Instant? {
    if (value == null || !value.isFinite()) {
        return null
    }
    return try {
        val wholeSeconds: Long = value.toLong()
        val nanos: Long = ((value - wholeSeconds.toDouble()) * NANOS_PER_SECOND).toLong()
        Instant.ofEpochSecond(wholeSeconds, nanos)
    } catch (_: DateTimeException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
}

/** 把 Instant 写成请求体需要的 UTC epoch 秒。 */
public fun Instant.toEpochSecondsValue(): Double = epochSecond.toDouble() + nano.toDouble() / NANOS_PER_SECOND

private const val NANOS_PER_SECOND: Double = 1_000_000_000.0

/** [FactClaimDto] 的生效起点。 */
public fun FactClaimDto.validFromInstant(): Instant? = parseEpochSeconds(validFrom)

/** [FactClaimDto] 的生效终点。 */
public fun FactClaimDto.validToInstant(): Instant? = parseEpochSeconds(validTo)

/** [FactClaimDto] 的首次观测时刻。 */
public fun FactClaimDto.firstObservedInstant(): Instant? = parseEpochSeconds(firstObservedAt)

/** [FactClaimDto] 的最近确认时刻。 */
public fun FactClaimDto.lastConfirmedInstant(): Instant? = parseEpochSeconds(lastConfirmedAt)

/** [FactClaimDto] 的创建时刻。 */
public fun FactClaimDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [FactClaimDto] 的更新时刻。 */
public fun FactClaimDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryRecordDto] 的创建时刻。 */
public fun MemoryRecordDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** [MemoryRecordDto] 的更新时刻；实体记录恒为空。 */
public fun MemoryRecordDto.updatedInstant(): Instant? = parseEpochSeconds(updatedAt)

/** [MemoryTimelineEventDto] 的发生时刻。 */
public fun MemoryTimelineEventDto.occurredInstant(): Instant? = parseEpochSeconds(occurredAt)

/** [MemorySourceItemDto] 的最近段落创建时刻。 */
public fun MemorySourceItemDto.lastUpdatedInstant(): Instant? = parseEpochSeconds(lastUpdated)

/** 事实账本的归属对象类型。 */
public enum class FactScopeType(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 人物归属。 */
    Person("person"),

    /** 聊天流归属。 */
    Chat("chat"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [FactScopeType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFactScopeType(value: String?): FactScopeType =
    when (value?.lowercase()) {
        FactScopeType.Person.wireValue -> FactScopeType.Person
        FactScopeType.Chat.wireValue -> FactScopeType.Chat
        else -> FactScopeType.Unknown
    }

/** [FactClaimDto] 的归属对象类型。 */
public fun FactClaimDto.scopeKind(): FactScopeType = parseFactScopeType(scopeType)

/** 事实 claim 的极性。 */
public enum class FactPolarity(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 正向事实。 */
    Positive("positive"),

    /** 否定事实。 */
    Negative("negative"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [FactPolarity]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFactPolarity(value: String?): FactPolarity =
    when (value?.lowercase()) {
        FactPolarity.Positive.wireValue -> FactPolarity.Positive
        FactPolarity.Negative.wireValue -> FactPolarity.Negative
        else -> FactPolarity.Unknown
    }

/** [FactClaimDto] 的极性。 */
public fun FactClaimDto.polarityKind(): FactPolarity = parseFactPolarity(polarity)

/** 同一键上允许的事实条数。 */
public enum class FactCardinality(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 单值：新事实替换旧事实。 */
    Single("single"),

    /** 集合：同键可并存多条。 */
    Set("set"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [FactCardinality]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFactCardinality(value: String?): FactCardinality =
    when (value?.lowercase()) {
        FactCardinality.Single.wireValue -> FactCardinality.Single
        FactCardinality.Set.wireValue -> FactCardinality.Set
        else -> FactCardinality.Unknown
    }

/** [FactClaimDto] 的条数口径。 */
public fun FactClaimDto.cardinalityKind(): FactCardinality = parseFactCardinality(cardinality)

/** 事实的稳定度。 */
public enum class FactStability(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 长期稳定。 */
    Stable("stable"),

    /** 带时间范围。 */
    Temporal("temporal"),

    /** 待确认。 */
    Uncertain("uncertain"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [FactStability]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFactStability(value: String?): FactStability =
    when (value?.lowercase()) {
        FactStability.Stable.wireValue -> FactStability.Stable
        FactStability.Temporal.wireValue -> FactStability.Temporal
        FactStability.Uncertain.wireValue -> FactStability.Uncertain
        else -> FactStability.Unknown
    }

/** [FactClaimDto] 的稳定度。 */
public fun FactClaimDto.stabilityKind(): FactStability = parseFactStability(stability)

/** 事实 claim 的状态。 */
public enum class FactStatus {
    /** 有效。 */
    Active,

    /** 与其他事实冲突。 */
    Conflicted,

    /** 被新事实取代。 */
    Superseded,

    /** 已撤回，可用 restore 恢复。 */
    Retracted,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [FactStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFactStatus(value: String?): FactStatus =
    when (value?.lowercase()) {
        "active" -> FactStatus.Active
        "conflicted" -> FactStatus.Conflicted
        "superseded" -> FactStatus.Superseded
        "retracted" -> FactStatus.Retracted
        else -> FactStatus.Unknown
    }

/** [FactClaimDto] 的状态。 */
public fun FactClaimDto.statusKind(): FactStatus = parseFactStatus(status)

/** 事实在人物画像里的分区。 */
public enum class FactProfileSection(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 身份与设置。 */
    IdentitySettings("identity_settings"),

    /** 关系与设置。 */
    RelationshipSettings("relationship_settings"),

    /** 稳定事实。 */
    StableFacts("stable_facts"),

    /** 互动偏好。 */
    InteractionPreferences("interaction_preferences"),

    /** 近期互动。 */
    RecentInteractions("recent_interactions"),

    /** 待确认记录。 */
    UncertainNotes("uncertain_notes"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [FactProfileSection]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFactProfileSection(value: String?): FactProfileSection =
    FactProfileSection.entries.firstOrNull { section -> section.wireValue == value?.lowercase() } ?: FactProfileSection.Unknown

/** [FactClaimDto] 的画像分区。 */
public fun FactClaimDto.profileSectionKind(): FactProfileSection = parseFactProfileSection(profileSection)

/** 事实的写入权威。 */
public enum class FactAuthority(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 人工写入。 */
    Manual("manual"),

    /** 用户直接表述。 */
    DirectUser("direct_user"),

    /** 导入。 */
    Imported("imported"),

    /** 摘要推导。 */
    SummaryDerived("summary_derived"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [FactAuthority]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFactAuthority(value: String?): FactAuthority =
    FactAuthority.entries.firstOrNull { authority -> authority.wireValue == value?.lowercase() } ?: FactAuthority.Unknown

/** [FactClaimDto] 的写入权威。 */
public fun FactClaimDto.authorityKind(): FactAuthority = parseFactAuthority(authority)

/** 记忆记录的五种类型。 */
public enum class MemoryRecordType(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 段落。 */
    Paragraph("paragraph"),

    /** 实体。 */
    Entity("entity"),

    /** 关系。 */
    Relation("relation"),

    /** 事实。 */
    Fact("fact"),

    /** Episode。 */
    Episode("episode"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemoryRecordType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryRecordType(value: String?): MemoryRecordType =
    MemoryRecordType.entries.firstOrNull { type -> type.wireValue == value?.lowercase() } ?: MemoryRecordType.Unknown

/** [MemoryRecordDto] 的记录类型。 */
public fun MemoryRecordDto.recordType(): MemoryRecordType = parseMemoryRecordType(type)

/**
 * [MemoryRecordSearchResponseDto] 实际生效的记录类型。
 *
 * 服务端总会回填 `types`；缺失或全部无法识别时按检索端点默认的五类处理，客户端按 `limit` 截断，没有分页游标。
 */
public fun MemoryRecordSearchResponseDto.recordTypes(): List<MemoryRecordType> {
    val parsed: List<MemoryRecordType> =
        types.map(::parseMemoryRecordType).filter { type -> type != MemoryRecordType.Unknown }
    return parsed.ifEmpty { memoryRecordSearchAllTypes }
}

/** 记录检索不传 `types` 时生效的五类记录。 */
public val memoryRecordSearchAllTypes: List<MemoryRecordType> =
    listOf(
        MemoryRecordType.Paragraph,
        MemoryRecordType.Entity,
        MemoryRecordType.Relation,
        MemoryRecordType.Fact,
        MemoryRecordType.Episode,
    )

/** 记忆来源的类型。 */
public enum class MemorySourceKind(
    /** 响应里的取值。 */
    public val wireValue: String,
) {
    /** 聊天流摘要。 */
    ChatSummary("chat_summary"),

    /** 聊天流。 */
    ChatStream("chat_stream"),

    /** 聊天历史。 */
    ChatHistory("chat_history"),

    /** 人物事实。 */
    PersonFact("person_fact"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [MemorySourceKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemorySourceKind(value: String?): MemorySourceKind =
    MemorySourceKind.entries.firstOrNull { kind -> kind.wireValue == value?.lowercase() } ?: MemorySourceKind.Unknown

/** [MemorySourceItemDto] 的来源类型。 */
public fun MemorySourceItemDto.sourceKind(): MemorySourceKind = parseMemorySourceKind(sourceKind)

/** 时间线事件的分类。 */
public enum class MemoryTimelineCategory {
    /** 段落。 */
    Paragraph,

    /** Episode。 */
    Episode,

    /** 反馈纠错。 */
    Feedback,

    /** 人物画像。 */
    Profile,

    /** 删除与恢复。 */
    Delete,

    /** 关系维护。 */
    Maintenance,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [MemoryTimelineCategory]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTimelineCategory(value: String?): MemoryTimelineCategory =
    when (value?.lowercase()) {
        "paragraph" -> MemoryTimelineCategory.Paragraph
        "episode" -> MemoryTimelineCategory.Episode
        "feedback" -> MemoryTimelineCategory.Feedback
        "profile" -> MemoryTimelineCategory.Profile
        "delete" -> MemoryTimelineCategory.Delete
        "maintenance" -> MemoryTimelineCategory.Maintenance
        else -> MemoryTimelineCategory.Unknown
    }

/** [MemoryTimelineEventDto] 的分类。 */
public fun MemoryTimelineEventDto.categoryKind(): MemoryTimelineCategory = parseMemoryTimelineCategory(category)

/** 时间线事件的具体类型。 */
public enum class MemoryTimelineEventType {
    /** 段落创建。 */
    ParagraphCreated,

    /** 段落更新。 */
    ParagraphUpdated,

    /** 段落删除。 */
    ParagraphDeleted,

    /** Episode 创建。 */
    EpisodeCreated,

    /** Episode 更新。 */
    EpisodeUpdated,

    /** 反馈纠错已应用。 */
    FeedbackCorrectionApplied,

    /** 反馈纠错已回退。 */
    FeedbackCorrectionRollback,

    /** 画像更新。 */
    ProfileUpdated,

    /** 画像覆盖写入。 */
    ProfileOverrideSet,

    /** 删除已执行。 */
    DeleteExecuted,

    /** 删除已恢复。 */
    DeleteRestored,

    /** 关系强化。 */
    RelationReinforced,

    /** 关系冻结。 */
    RelationFrozen,

    /** 关系保护。 */
    RelationProtected,

    /** 关系访问。 */
    RelationAccessed,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [MemoryTimelineEventType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseMemoryTimelineEventType(value: String?): MemoryTimelineEventType =
    when (value?.lowercase()) {
        "paragraph_created" -> MemoryTimelineEventType.ParagraphCreated
        "paragraph_updated" -> MemoryTimelineEventType.ParagraphUpdated
        "paragraph_deleted" -> MemoryTimelineEventType.ParagraphDeleted
        "episode_created" -> MemoryTimelineEventType.EpisodeCreated
        "episode_updated" -> MemoryTimelineEventType.EpisodeUpdated
        "feedback_correction_applied" -> MemoryTimelineEventType.FeedbackCorrectionApplied
        "feedback_correction_rollback" -> MemoryTimelineEventType.FeedbackCorrectionRollback
        "profile_updated" -> MemoryTimelineEventType.ProfileUpdated
        "profile_override_set" -> MemoryTimelineEventType.ProfileOverrideSet
        "delete_executed" -> MemoryTimelineEventType.DeleteExecuted
        "delete_restored" -> MemoryTimelineEventType.DeleteRestored
        "relation_reinforced" -> MemoryTimelineEventType.RelationReinforced
        "relation_frozen" -> MemoryTimelineEventType.RelationFrozen
        "relation_protected" -> MemoryTimelineEventType.RelationProtected
        "relation_accessed" -> MemoryTimelineEventType.RelationAccessed
        else -> MemoryTimelineEventType.Unknown
    }

/** [MemoryTimelineEventDto] 的事件类型。 */
public fun MemoryTimelineEventDto.eventTypeKind(): MemoryTimelineEventType = parseMemoryTimelineEventType(eventType)

/** 人物画像证据的类型。 */
public enum class ProfileEvidenceType(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 关系。 */
    Relation("relation"),

    /** 段落。 */
    Paragraph("paragraph"),

    /** 人物事实。 */
    PersonFact("person_fact"),

    /** 聊天摘要。 */
    ChatSummary("chat_summary"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [ProfileEvidenceType]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseProfileEvidenceType(value: String?): ProfileEvidenceType =
    ProfileEvidenceType.entries.firstOrNull { type -> type.wireValue == value?.lowercase() } ?: ProfileEvidenceType.Unknown

/** [ProfileEvidenceItemDto] 的证据类型。 */
public fun ProfileEvidenceItemDto.evidenceTypeKind(): ProfileEvidenceType = parseProfileEvidenceType(evidenceType)

/** 画像证据的纠错方式。 */
public enum class EvidenceCorrectionMode {
    /** 删除关系。 */
    DeleteRelation,

    /** 删除段落。 */
    DeleteParagraph,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [EvidenceCorrectionMode]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseEvidenceCorrectionMode(value: String?): EvidenceCorrectionMode =
    when (value?.lowercase()) {
        "delete_relation" -> EvidenceCorrectionMode.DeleteRelation
        "delete_paragraph" -> EvidenceCorrectionMode.DeleteParagraph
        else -> EvidenceCorrectionMode.Unknown
    }

/** [ProfileEvidenceItemDto] 的纠错方式。 */
public fun ProfileEvidenceItemDto.correctionModeKind(): EvidenceCorrectionMode = parseEvidenceCorrectionMode(correctionMode)

/** 反馈纠错任务的回退状态；任务状态本身没有穷举，按原文保留。 */
public enum class FeedbackRollbackStatus {
    /** 没有回退。 */
    None,

    /** 回退进行中。 */
    Running,

    /** 已回退。 */
    RolledBack,

    /** 回退失败。 */
    Error,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [FeedbackRollbackStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseFeedbackRollbackStatus(value: String?): FeedbackRollbackStatus =
    when (value?.lowercase()) {
        "none" -> FeedbackRollbackStatus.None
        "running" -> FeedbackRollbackStatus.Running
        "rolled_back" -> FeedbackRollbackStatus.RolledBack
        "error" -> FeedbackRollbackStatus.Error
        else -> FeedbackRollbackStatus.Unknown
    }

/** [FeedbackCorrectionItemDto] 的回退状态。 */
public fun FeedbackCorrectionItemDto.rollbackStatusKind(): FeedbackRollbackStatus = parseFeedbackRollbackStatus(rollbackStatus)

/** [FeedbackCorrectionDetailDto] 的回退状态。 */
public fun FeedbackCorrectionDetailDto.rollbackStatusKind(): FeedbackRollbackStatus = parseFeedbackRollbackStatus(rollbackStatus)

/** 修改计划的状态。 */
public enum class CorrectionPlanStatus {
    /** 等待确认。 */
    AwaitingConfirmation,

    /** 执行中；该状态也视为可恢复的陈旧状态。 */
    Executing,

    /** 已执行。 */
    Executed,

    /** 执行失败。 */
    Failed,

    /** 已回退。 */
    RolledBack,

    /** 回退失败。 */
    RollbackFailed,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [CorrectionPlanStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseCorrectionPlanStatus(value: String?): CorrectionPlanStatus =
    when (value?.lowercase()) {
        "awaiting_confirmation" -> CorrectionPlanStatus.AwaitingConfirmation
        "executing" -> CorrectionPlanStatus.Executing
        "executed" -> CorrectionPlanStatus.Executed
        "failed" -> CorrectionPlanStatus.Failed
        "rolled_back" -> CorrectionPlanStatus.RolledBack
        "rollback_failed" -> CorrectionPlanStatus.RollbackFailed
        else -> CorrectionPlanStatus.Unknown
    }

/** [MemoryCorrectionPlanSummaryDto] 的状态。 */
public fun MemoryCorrectionPlanSummaryDto.statusKind(): CorrectionPlanStatus = parseCorrectionPlanStatus(status)

/** [MemoryCorrectionPlanDto] 的状态。 */
public fun MemoryCorrectionPlanDto.statusKind(): CorrectionPlanStatus = parseCorrectionPlanStatus(status)

/** 修改计划的风险等级。 */
public enum class CorrectionRiskLevel {
    /** 低。 */
    Low,

    /** 中。 */
    Medium,

    /** 高。 */
    High,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [CorrectionRiskLevel]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseCorrectionRiskLevel(value: String?): CorrectionRiskLevel =
    when (value?.lowercase()) {
        "low" -> CorrectionRiskLevel.Low
        "medium" -> CorrectionRiskLevel.Medium
        "high" -> CorrectionRiskLevel.High
        else -> CorrectionRiskLevel.Unknown
    }

/** [MemoryCorrectionPlanBodyDto] 的风险等级。 */
public fun MemoryCorrectionPlanBodyDto.riskLevelKind(): CorrectionRiskLevel = parseCorrectionRiskLevel(riskLevel)

/** 修改计划执行尝试的状态。 */
public enum class CorrectionAttemptStatus {
    /** 执行中。 */
    Executing,

    /** 已结束。 */
    Finished,

    /** 失败。 */
    Failed,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [CorrectionAttemptStatus]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseCorrectionAttemptStatus(value: String?): CorrectionAttemptStatus =
    when (value?.lowercase()) {
        "executing" -> CorrectionAttemptStatus.Executing
        "finished" -> CorrectionAttemptStatus.Finished
        "failed" -> CorrectionAttemptStatus.Failed
        else -> CorrectionAttemptStatus.Unknown
    }

/** [MemoryCorrectionAttemptDto] 的状态。 */
public fun MemoryCorrectionAttemptDto.statusKind(): CorrectionAttemptStatus = parseCorrectionAttemptStatus(status)

/** 记忆列表端点的分页口径：没有游标与 offset，只有 limit，越界由服务端返回 422。 */
public object MemoryRecordPages {
    /** 事实账本列表的默认 `limit`，上限 500。 */
    public const val FACT_LIST_DEFAULT: Int = 200

    /** 事实账本列表允许的最大 `limit`。 */
    public const val FACT_LIST_MAX: Int = 500

    /** 聚合检索的默认 `limit`，上限 200。 */
    public const val AGGREGATE_DEFAULT: Int = 20

    /** 聚合检索允许的最大 `limit`。 */
    public const val AGGREGATE_MAX: Int = 200

    /** 记录检索的默认 `limit`，上限 200，同时作用于每类查询与最终截断。 */
    public const val RECORD_SEARCH_DEFAULT: Int = 50

    /** 记录检索允许的最大 `limit`。 */
    public const val RECORD_SEARCH_MAX: Int = 200

    /** 记录详情的默认 `limit`，上限 200，作用于每个关联列表。 */
    public const val RECORD_DETAIL_DEFAULT: Int = 50

    /** 记录详情允许的最大 `limit`。 */
    public const val RECORD_DETAIL_MAX: Int = 200

    /** 时间线的默认 `limit`，上限 500。 */
    public const val TIMELINE_DEFAULT: Int = 100

    /** 时间线允许的最大 `limit`。 */
    public const val TIMELINE_MAX: Int = 500

    /** 画像列表的默认 `limit`，上限 200。 */
    public const val PROFILE_LIST_DEFAULT: Int = 50

    /** 画像列表允许的最大 `limit`。 */
    public const val PROFILE_LIST_MAX: Int = 200

    /** 画像查询的默认 `limit`，上限 100，参与画像的证据条数。 */
    public const val PROFILE_QUERY_DEFAULT: Int = 12

    /** 画像查询允许的最大 `limit`。 */
    public const val PROFILE_QUERY_MAX: Int = 100

    /** 画像搜索的默认 `limit`，上限 200。 */
    public const val PROFILE_SEARCH_DEFAULT: Int = 50

    /** 画像搜索允许的最大 `limit`。 */
    public const val PROFILE_SEARCH_MAX: Int = 200

    /** 画像证据的默认 `limit`，上限 100。 */
    public const val PROFILE_EVIDENCE_DEFAULT: Int = 12

    /** 画像证据允许的最大 `limit`。 */
    public const val PROFILE_EVIDENCE_MAX: Int = 100

    /** 反馈纠错列表的默认 `limit`，上限 200。 */
    public const val FEEDBACK_LIST_DEFAULT: Int = 50

    /** 反馈纠错列表允许的最大 `limit`。 */
    public const val FEEDBACK_LIST_MAX: Int = 200

    /** 修改计划列表的默认 `limit`，上限 200。 */
    public const val CORRECTION_PLAN_LIST_DEFAULT: Int = 50

    /** 修改计划列表允许的最大 `limit`。 */
    public const val CORRECTION_PLAN_LIST_MAX: Int = 200
}
