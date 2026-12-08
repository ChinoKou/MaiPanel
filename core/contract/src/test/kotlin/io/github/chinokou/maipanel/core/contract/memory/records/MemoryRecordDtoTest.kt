package io.github.chinokou.maipanel.core.contract.memory.records

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import io.github.chinokou.maipanel.core.contract.memory.FactClaimMutationResponseDto
import io.github.chinokou.maipanel.core.contract.memory.FactCreateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.FactDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.FactListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.FactUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.FeedbackCorrectionDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.FeedbackCorrectionListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.FeedbackRollbackResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryAggregateResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionExecuteResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPlanDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPlanListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPlanRollbackResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPreviewResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryProfileListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordDeleteResultDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordSearchResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemorySourceListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTimelineResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileAliasesResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileEvidenceCorrectResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileEvidenceResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileOverrideDeleteResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileOverrideResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileQueryResponseDto
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 记忆域第一组的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryRecordDtoTest {
    @Test
    fun factListDecodesClaims() {
        val list: FactListResponseDto = decode("facts-list")

        assertEquals(true, list.success)
        assertEquals(2, list.count)
        val first = list.items.first()
        assertEquals("claim-sample-0001", first.claimId)
        assertEquals("person", first.scopeType)
        assertEquals("person-sample-1", first.scopeId)
        assertEquals("喜好/称呼", first.factKey)
        assertEquals("示例称呼甲", first.valueText)
        assertEquals("positive", first.polarity)
        assertEquals("set", first.cardinality)
        assertEquals("stable", first.stability)
        assertEquals("stable_facts", first.profileSection)
        assertEquals("manual", first.authority)
        assertEquals("active", first.status)
        assertEquals(0.92, first.confidence)
        assertEquals(1762000000.0, first.validFrom)
        assertNull(first.validTo)
        val second = list.items.last()
        assertEquals("negative", second.polarity)
        assertEquals("retracted", second.status)
        assertEquals(1762090000.0, second.validTo)
    }

    @Test
    fun factListEmptyUsesDefaults() {
        val list: FactListResponseDto = decode("facts-list-empty")

        assertTrue(list.items.isEmpty())
        assertEquals(0, list.count)
        assertNull(list.message)
    }

    @Test
    fun factDetailCarriesBusinessFailure() {
        val detail: FactDetailResponseDto = decode("fact-detail-missing")

        assertEquals(false, detail.success)
        assertNull(detail.claim)
        assertEquals("事实 claim 不存在", detail.message)
        val envelope: SuccessEnvelope = detail
        assertEquals(false, envelope.success)
    }

    @Test
    fun factCreateDecodesClaimAndRefresh() {
        val created: FactClaimMutationResponseDto = decode("fact-create")

        assertEquals(true, created.success)
        assertEquals(true, created.refreshQueued)
        val claim = created.claim
        requireNotNull(claim) { "claim 必须存在" }
        assertEquals("claim-sample-0003", claim.claimId)
        assertEquals("direct_user", claim.authority)
        assertEquals(1.0, claim.confidence)
    }

    @Test
    fun recordSearchDecodesTypesAndCounts() {
        val search: MemoryRecordSearchResponseDto = decode("record-search")

        assertEquals(true, search.success)
        assertEquals("示例", search.query)
        assertEquals(listOf("paragraph", "fact"), search.types)
        assertEquals(false, search.includeInactive)
        assertEquals(50, search.limit)
        assertEquals(2, search.count)
        assertEquals(1, search.counts.paragraph)
        assertEquals(0, search.counts.entity)
        assertEquals(1, search.counts.fact)
        assertEquals(2, search.items.size)
        val paragraph = search.items.first()
        assertEquals("paragraph", paragraph.type)
        assertEquals("sample-hash-0001", paragraph.id)
        assertEquals("示例聊天流", paragraph.sourceLabel)
        assertEquals("chat_summary:sample-session-1", paragraph.source)
        assertEquals(12, paragraph.metadata["word_count"]?.jsonPrimitive?.int)
        val fact = search.items.last()
        assertEquals("fact", fact.type)
        assertEquals("claim-sample-0001", fact.id)
        assertNull(fact.updatedAt)
    }

    @Test
    fun recordSearchEmptyKeepsEmptyLists() {
        val search: MemoryRecordSearchResponseDto = decode("record-search-empty")

        assertTrue(search.types.isEmpty())
        assertTrue(search.items.isEmpty())
        assertEquals(0, search.count)
        assertEquals(0, search.counts.paragraph)
    }

    @Test
    fun recordDetailDecodesRelatedAndActions() {
        val detail: MemoryRecordDetailResponseDto = decode("record-detail")

        assertEquals(true, detail.success)
        val record = detail.record
        requireNotNull(record) { "record 必须存在" }
        assertEquals("fact", record.type)
        assertEquals("retracted", record.status)
        assertEquals(1, detail.related.paragraphs.size)
        assertEquals(1, detail.related.facts.size)
        assertEquals(1, detail.related.episodes.size)
        assertEquals(1, detail.related.profiles.size)
        assertEquals(
            3,
            detail.related.episodes
                .first()
                .paragraphCount,
        )
        assertEquals(
            7,
            detail.related.profiles
                .first()
                .profileVersion,
        )
        assertEquals(1, detail.counts.paragraphs)
        assertEquals(1, detail.counts.profiles)
        assertEquals(1, detail.factEvidence.size)
        assertEquals("support", detail.factEvidence.first().stance)
        assertEquals(1, detail.factTransitions.size)
        assertEquals("created", detail.factTransitions.first().transitionType)
        assertEquals(0, detail.projection.graphPendingCount)
        assertEquals(1, detail.projection.graphJobs.size)
        assertEquals(
            1,
            detail.projection.graphJobs
                .first()
                .desiredActive,
        )
        assertEquals(listOf("restore_fact", "profile"), detail.availableActions)
    }

    @Test
    fun recordDetailDecodesNumericTransitionAndEvidenceIds() {
        val raw =
            """
            {
              "success": true,
              "record": {"type": "fact", "id": "claim-num-1", "title": "示例事实"},
              "fact_evidence": [
                {"evidence_type": "paragraph", "evidence_id": 42, "stance": "support", "weight": 0.9}
              ],
              "fact_transitions": [
                {"transition_id": 1, "old_claim_id": null, "new_claim_id": 1001, "transition_type": "created", "evidence_id": 42}
              ]
            }
            """.trimIndent()

        val detail: MemoryRecordDetailResponseDto = ContractJson.decodeFromString(raw)

        assertEquals("42", detail.factEvidence.single().evidenceId)
        val transition = detail.factTransitions.single()
        assertEquals("1", transition.transitionId)
        assertNull(transition.oldClaimId)
        assertEquals("1001", transition.newClaimId)
        assertEquals("42", transition.evidenceId)
    }

    @Test
    fun aggregateDecodesHits() {
        val aggregate: MemoryAggregateResponseDto = decode("aggregate")

        assertEquals(true, aggregate.success)
        assertEquals("", aggregate.message)
        assertEquals("示例聚合摘要", aggregate.summary)
        assertEquals(2, aggregate.hits.size)
        val first = aggregate.hits.first()
        assertEquals("paragraph", first.type)
        assertEquals(0.87, first.score)
        assertEquals("episode-sample-1", first.episodeId)
        assertEquals("""["chat_summary"]""", first.metadata["source_branches"].toString())
        val second = aggregate.hits.last()
        assertEquals("relation", second.type)
        assertTrue(aggregate.filtered)
    }

    @Test
    fun sourcesDecodeKindsAndMissingTimes() {
        val sources: MemorySourceListResponseDto = decode("sources")

        assertEquals(2, sources.count)
        val chat = sources.items.first()
        assertEquals(12, chat.count)
        assertEquals(12, chat.paragraphCount)
        assertEquals("chat_summary", chat.sourceKind)
        assertEquals("示例聊天流", chat.chatName)
        assertEquals(false, chat.episodeRebuildBlocked)
        val person = sources.items.last()
        assertEquals("person_fact", person.sourceKind)
        assertEquals("示例人物甲", person.personName)
        assertEquals(true, person.episodeRebuildBlocked)
        assertNull(person.lastUpdated)
    }

    @Test
    fun sourceDeleteDecodesResult() {
        val deleted: MemoryRecordDeleteResultDto = decode("source-delete")

        assertEquals(true, deleted.success)
        assertEquals("source", deleted.mode)
        assertEquals("operation-sample-0001", deleted.operationId)
        assertEquals(12, deleted.counts.paragraphs)
        assertEquals(1, deleted.counts.requestedSources)
        assertEquals(12, deleted.deletedParagraphCount)
        assertEquals(3, deleted.deletedRelationCount)
        assertEquals(listOf("chat_summary:sample-session-1"), deleted.sources)
        val manifest = deleted.manifestInvalidation
        requireNotNull(manifest) { "manifest_invalidation 必须存在" }
        assertEquals(true, manifest.success)
        assertEquals("", manifest.error)
    }

    @Test
    fun sourceDeleteCarriesBusinessFailure() {
        val deleted: MemoryRecordDeleteResultDto = decode("source-delete-failed")

        assertEquals(false, deleted.success)
        assertEquals("未命中可删除内容", deleted.message)
        assertNull(deleted.manifestInvalidation)
    }

    @Test
    fun timelineDecodesChatRangeAndEvents() {
        val timeline: MemoryTimelineResponseDto = decode("timeline")

        assertEquals("sample-session-1", timeline.chat.chatId)
        assertEquals("qq", timeline.chat.platform)
        assertEquals(true, timeline.chat.isGroup)
        assertNull(timeline.chat.userId)
        assertNull(timeline.range.timeStart)
        assertEquals(1762000000.0, timeline.range.minTime)
        assertEquals(2, timeline.items.size)
        val profileEvent = timeline.items.first()
        assertEquals("profile_updated", profileEvent.eventType)
        assertEquals("profile", profileEvent.category)
        assertEquals("profiles", profileEvent.jumpTarget.tab)
        assertEquals(
            "person-sample-1",
            profileEvent.jumpTarget.params["person_id"]
                ?.jsonPrimitive
                ?.content,
        )
        val maintenanceEvent = timeline.items.last()
        assertEquals(2, maintenanceEvent.objectCount)
        assertEquals(2, timeline.summary.total)
        assertEquals(1, timeline.summary.byType["profile_updated"])
    }

    @Test
    fun profilesDecodeManualOverride() {
        val profiles: MemoryProfileListResponseDto = decode("profiles")

        assertEquals(2, profiles.count)
        val withOverride = profiles.items.first()
        assertEquals(7, withOverride.profileVersion)
        assertEquals(true, withOverride.hasManualOverride)
        val override = withOverride.manualOverride
        requireNotNull(override) { "manual_override 必须存在" }
        assertEquals("示例手工覆盖文本", override.overrideText)
        assertEquals("sample-user", override.updatedBy)
        assertEquals("示例人物甲", withOverride.personName)
        assertEquals(2, withOverride.groupCardnameList.size)
        val withoutOverride = profiles.items.last()
        assertEquals(false, withoutOverride.hasManualOverride)
        assertNull(withoutOverride.manualOverride)
        assertNull(withoutOverride.updatedAt)
    }

    @Test
    fun profileQueryDecodesUncertainCandidates() {
        val profile: ProfileQueryResponseDto = decode("profile-query")

        assertEquals("person-sample-1", profile.personId)
        assertEquals(false, profile.fromCache)
        assertEquals(true, profile.evidenceUnchanged)
        assertEquals(42L, profile.snapshotId)
        assertEquals(8, profile.profileVersion)
        assertEquals("auto_snapshot", profile.profileSource)
        assertEquals(1, profile.relationEdges.size)
        assertEquals(1, profile.vectorEvidence.size)
        assertEquals(1, profile.uncertainCandidates.size)
        assertEquals("示例待确认事实", profile.uncertainCandidates.single().text)
        assertEquals(true, profile.feedbackRefreshFailed)
        requireNotNull(profile.feedbackRefreshRequest) { "feedback_refresh_request 必须存在" }
        assertNull(profile.expiresAt)
    }

    @Test
    fun profileQueryCarriesBusinessFailure() {
        val profile: ProfileQueryResponseDto = decode("profile-query-failed")

        assertEquals(false, profile.success)
        assertEquals("person_id 无效，且未能通过别名解析", profile.message)
        assertTrue(profile.aliases.isEmpty())
    }

    @Test
    fun profileAliasesDecodeOverride() {
        val aliases: ProfileAliasesResponseDto = decode("profile-aliases")

        assertEquals("示例人物甲", aliases.primaryName)
        assertEquals(listOf("示例别名派生"), aliases.derivedAliases)
        assertEquals(listOf("示例别名人工"), aliases.effectiveAliases)
        assertEquals(true, aliases.hasOverride)
        assertEquals(2, aliases.memoryTraits.size)
        val override = aliases.override
        requireNotNull(override) { "override 必须存在" }
        assertEquals("sample-user", override.updatedBy)
    }

    @Test
    fun profileOverrideDecodesWrittenRecord() {
        val written: ProfileOverrideResponseDto = decode("profile-override")

        assertEquals(true, written.success)
        val override = written.override
        requireNotNull(override) { "override 必须存在" }
        assertEquals("person-sample-1", override.personId)
        assertEquals("webui", override.source)
    }

    @Test
    fun profileOverrideDeleteCarriesBusinessFailure() {
        val deleted: ProfileOverrideDeleteResponseDto = decode("profile-override-delete-failed")

        assertEquals(false, deleted.success)
        assertEquals(false, deleted.deleted)
        assertEquals("person-sample-1", deleted.personId)
        assertNull(deleted.message)
    }

    @Test
    fun profileEvidenceDecodesDeletableFlags() {
        val evidence: ProfileEvidenceResponseDto = decode("profile-evidence")

        assertEquals(2, evidence.evidence.size)
        assertEquals(3, evidence.evidenceCount)
        val relation = evidence.evidence.first()
        assertEquals("relation", relation.evidenceType)
        assertEquals("delete_relation", relation.correctionMode)
        assertEquals(true, relation.deletable)
        assertEquals(0.8, relation.confidence)
        val paragraph = evidence.evidence.last()
        assertEquals(false, paragraph.deletable)
        assertEquals("示例不可删除原因", paragraph.notDeletableReason)
        assertNull(paragraph.score)
        val rawProfile = requireNotNull(evidence.rawProfile) { "raw_profile 必须存在" }
        assertEquals(7, rawProfile["profile_version"]?.jsonPrimitive?.int)
    }

    @Test
    fun profileEvidenceCorrectDecodesDeleteAndRefresh() {
        val corrected: ProfileEvidenceCorrectResponseDto = decode("profile-evidence-correct")

        assertEquals(true, corrected.success)
        assertEquals("relation", corrected.evidence?.evidenceType)
        val deleteResult = corrected.deleteResult
        requireNotNull(deleteResult) { "delete_result 必须存在" }
        assertEquals("relation", deleteResult.mode)
        assertEquals(1, deleteResult.deletedRelationCount)
        assertEquals("operation-sample-0002", corrected.operationId)
        requireNotNull(corrected.refreshedProfile) { "refreshed_profile 必须存在" }
        val refreshedEvidence = requireNotNull(corrected.refreshedEvidence) { "refreshed_evidence 必须存在" }
        assertEquals(1, refreshedEvidence.evidenceCount)
    }

    @Test
    fun feedbackListDecodesTasks() {
        val list: FeedbackCorrectionListResponseDto = decode("feedback-list")

        assertEquals(2, list.count)
        val applied = list.items.first()
        assertEquals(101L, applied.taskId)
        assertEquals("applied", applied.taskStatus)
        assertEquals("none", applied.rollbackStatus)
        assertEquals(2, applied.feedbackMessageCount)
        assertEquals(1, applied.affectedCounts.correctionParagraphs)
        val pending = list.items.last()
        assertEquals("", pending.decision)
        assertEquals(0.0, pending.decisionConfidence)
    }

    @Test
    fun feedbackDetailDecodesInternalPayloads() {
        val detail: FeedbackCorrectionDetailResponseDto = decode("feedback-detail")

        val task = detail.task
        requireNotNull(task) { "task 必须存在" }
        assertEquals(101L, task.taskId)
        requireNotNull(task.querySnapshot) { "query_snapshot 必须存在" }
        requireNotNull(task.decisionPayload) { "decision_payload 必须存在" }
        val plan = task.rollbackPlanSummary
        requireNotNull(plan) { "rollback_plan_summary 必须存在" }
        assertEquals(listOf("sample-relation-hash"), plan.forgottenRelations)
        assertEquals(1, plan.affectedCounts.staleMarks)
        assertEquals(1, task.actionLogs.size)
        assertEquals("apply_correction", task.actionLogs.single().actionType)
    }

    @Test
    fun feedbackRollbackDecodesResultAndTask() {
        val rollback: FeedbackRollbackResponseDto = decode("feedback-rollback")

        assertEquals(true, rollback.success)
        assertEquals(false, rollback.alreadyRolledBack)
        val result = rollback.result
        requireNotNull(result) { "result 必须存在" }
        assertEquals(listOf("sample-relation-hash"), result.restoredRelationHashes)
        assertEquals(1, result.clearedStaleMarkCount)
        assertTrue(result.warnings.isEmpty())
        val rolledBackTask = requireNotNull(rollback.task) { "task 必须存在" }
        assertEquals("rolled_back", rolledBackTask.rollbackStatus)
    }

    @Test
    fun correctionPlansDecodeSummaries() {
        val plans: MemoryCorrectionPlanListResponseDto = decode("correction-plans")

        assertEquals(2, plans.count)
        val awaiting = plans.items.first()
        assertEquals("plan-sample-0001", awaiting.planId)
        assertEquals("awaiting_confirmation", awaiting.status)
        assertNull(awaiting.executedAt)
        val executed = plans.items.last()
        assertEquals("executed", executed.status)
        assertEquals(1761993600.0, executed.executedAt)
    }

    @Test
    fun correctionPreviewDecodesPlanAndCandidates() {
        val preview: MemoryCorrectionPreviewResponseDto = decode("correction-preview")

        assertEquals("plan-sample-0001", preview.planId)
        assertEquals(true, preview.requiresConfirmation)
        val plan = preview.plan
        requireNotNull(plan) { "plan 必须存在" }
        assertEquals("awaiting_confirmation", plan.status)
        val body = plan.plan
        requireNotNull(body) { "plan.plan 必须存在" }
        assertEquals("medium", body.riskLevel)
        assertEquals(3, body.operations.size)
        assertEquals("mark_superseded", body.operations.first().action)
        assertEquals(1762003600.0, body.operations.first().validTo)
        val planPreview = plan.preview
        requireNotNull(planPreview) { "plan.preview 必须存在" }
        assertEquals(1, planPreview.candidates.size)
        assertEquals(0.8, planPreview.confirmThreshold)
        assertEquals(1, planPreview.cascadePreview.counts.relationsMarkInactive)
        val topPreview = preview.preview
        requireNotNull(topPreview) { "preview 必须存在" }
        assertTrue(topPreview.candidates.isEmpty())
    }

    @Test
    fun correctionExecuteDecodesExecution() {
        val executed: MemoryCorrectionExecuteResponseDto = decode("correction-execute")

        assertEquals(true, executed.success)
        assertEquals("executed", executed.plan?.status)
        val execution = executed.execution
        requireNotNull(execution) { "execution 必须存在" }
        assertEquals(true, execution.success)
        assertEquals(listOf("sample-new-hash-0001"), execution.storedIds)
        assertEquals(1, execution.ingestResults.size)
        assertEquals("", execution.error)
        val attempt = execution.attempt
        requireNotNull(attempt) { "attempt 必须存在" }
        assertEquals("finished", attempt.status)
        assertEquals(false, attempt.recoveredFromStaleExecuting)
    }

    @Test
    fun correctionExecuteCarriesConfirmationFailure() {
        val rejected: MemoryCorrectionExecuteResponseDto = decode("correction-execute-rejected")

        assertEquals(false, rejected.success)
        assertEquals("需要用户确认后才能执行", rejected.message)
        assertEquals(true, rejected.requiresConfirmation)
        assertNull(rejected.plan)
    }

    @Test
    fun correctionRollbackDecodesResult() {
        val rollback: MemoryCorrectionPlanRollbackResponseDto = decode("correction-rollback")

        assertEquals(true, rollback.success)
        assertEquals("rolled_back", rollback.plan?.status)
        val result = rollback.rollback
        requireNotNull(result) { "rollback 必须存在" }
        assertEquals(true, result.success)
        assertEquals(listOf("sample-new-hash-0001"), result.storedIdsDeleted)
        assertEquals(2, result.restoredTargets.size)
        assertEquals("sample-hash-0001", result.restoredTargets.last().cascadeFrom)
        assertTrue(result.restoreFailures.isEmpty())
        assertEquals(1, result.restoredImageLinkCount)
        assertEquals(1, result.items.size)
    }

    @Test
    fun planDetailCarriesBusinessFailure() {
        val detail: MemoryCorrectionPlanDetailResponseDto = decode("correction-plan-missing")

        assertEquals(false, detail.success)
        assertNull(detail.plan)
        assertEquals("修改计划不存在", detail.message)
    }

    @Test
    fun factUpdateRequestOmitsUnsetFields() {
        val encoded: String = ContractJson.encodeToString(FactUpdateRequestDto(valueText = "示例新值"))

        assertTrue(encoded.contains("\"value_text\""))
        assertFalse(encoded.contains("fact_key"))
        assertFalse(encoded.contains("confidence"))
        assertFalse(encoded.contains("valid_from"))
    }

    @Test
    fun factCreateRequestEncodesRequiredFields() {
        val encoded: String =
            ContractJson.encodeToString(
                FactCreateRequestDto(
                    scopeId = "person-sample-1",
                    factKey = "喜好/称呼",
                    valueText = "示例称呼甲",
                ),
            )

        assertTrue(encoded.contains("\"scope_id\""))
        assertTrue(encoded.contains("\"fact_key\""))
        assertTrue(encoded.contains("\"value_text\""))
        assertFalse(encoded.contains("\"reason\""))
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/records", name))
}
