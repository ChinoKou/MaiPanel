package io.github.chinokou.maipanel.core.data.draft

import io.github.chinokou.maipanel.core.data.profile.ProfileId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.time.Instant

/**
 * 草稿文件的内容（docs/ARCHITECTURE.md §8）。
 *
 * 文件内容是带版本字段的 kotlinx.serialization JSON；版本与当前版本不一致时按数据损坏处理并重置。
 */
@Serializable
internal data class DraftDocument(
    val version: Int = DRAFT_DOCUMENT_VERSION,
    val drafts: List<DraftRecord> = emptyList(),
)

/** 草稿的持久化形态：只用基本类型与字符串保存时间。 */
@Serializable
internal data class DraftRecord(
    val profileId: String,
    val target: String,
    val baselineFingerprint: String,
    val values: Map<String, JsonElement> = emptyMap(),
    val updatedAtMillis: Long,
)

/**
 * 草稿文件格式的版本。
 *
 * 草稿文件格式只有版本 1，没有旧版本迁移表。读到其他版本一律按数据损坏处理：由损坏处理器重置为空文档
 * 并记日志（docs/ARCHITECTURE.md §8）。
 */
internal const val DRAFT_DOCUMENT_VERSION: Int = 1

/** 把文件内容还原为草稿列表；记录无法还原时按数据损坏处理。 */
internal fun DraftDocument.toDrafts(): List<Draft> =
    drafts.map { record ->
        require(record.target.isNotEmpty()) { "草稿目标不能为空" }
        require(record.baselineFingerprint.isNotEmpty()) { "草稿基线指纹不能为空" }
        Draft(
            profileId = ProfileId(record.profileId),
            target = record.target,
            baselineFingerprint = record.baselineFingerprint,
            values = record.values,
            updatedAt = Instant.ofEpochMilli(record.updatedAtMillis),
        )
    }

/** 把草稿列表写成文件内容；纯函数，不读外部状态。 */
internal fun toDocument(drafts: List<Draft>): DraftDocument =
    DraftDocument(
        version = DRAFT_DOCUMENT_VERSION,
        drafts =
            drafts.map { draft ->
                DraftRecord(
                    profileId = draft.profileId.value,
                    target = draft.target,
                    baselineFingerprint = draft.baselineFingerprint,
                    values = draft.values,
                    updatedAtMillis = draft.updatedAt.toEpochMilli(),
                )
            },
    )
