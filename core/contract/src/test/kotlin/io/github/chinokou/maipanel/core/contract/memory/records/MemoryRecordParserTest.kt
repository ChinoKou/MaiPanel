package io.github.chinokou.maipanel.core.contract.memory.records

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.CorrectionAttemptStatus
import io.github.chinokou.maipanel.core.contract.memory.CorrectionPlanStatus
import io.github.chinokou.maipanel.core.contract.memory.CorrectionRiskLevel
import io.github.chinokou.maipanel.core.contract.memory.EvidenceCorrectionMode
import io.github.chinokou.maipanel.core.contract.memory.FactAuthority
import io.github.chinokou.maipanel.core.contract.memory.FactCardinality
import io.github.chinokou.maipanel.core.contract.memory.FactListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.FactPolarity
import io.github.chinokou.maipanel.core.contract.memory.FactProfileSection
import io.github.chinokou.maipanel.core.contract.memory.FactScopeType
import io.github.chinokou.maipanel.core.contract.memory.FactStability
import io.github.chinokou.maipanel.core.contract.memory.FactStatus
import io.github.chinokou.maipanel.core.contract.memory.FeedbackCorrectionListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.FeedbackRollbackStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionExecuteResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPlanListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPreviewResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordSearchResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordType
import io.github.chinokou.maipanel.core.contract.memory.MemorySourceKind
import io.github.chinokou.maipanel.core.contract.memory.MemorySourceListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTimelineCategory
import io.github.chinokou.maipanel.core.contract.memory.MemoryTimelineEventType
import io.github.chinokou.maipanel.core.contract.memory.MemoryTimelineResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileEvidenceResponseDto
import io.github.chinokou.maipanel.core.contract.memory.ProfileEvidenceType
import io.github.chinokou.maipanel.core.contract.memory.authorityKind
import io.github.chinokou.maipanel.core.contract.memory.cardinalityKind
import io.github.chinokou.maipanel.core.contract.memory.categoryKind
import io.github.chinokou.maipanel.core.contract.memory.correctionModeKind
import io.github.chinokou.maipanel.core.contract.memory.createdInstant
import io.github.chinokou.maipanel.core.contract.memory.eventTypeKind
import io.github.chinokou.maipanel.core.contract.memory.evidenceTypeKind
import io.github.chinokou.maipanel.core.contract.memory.lastUpdatedInstant
import io.github.chinokou.maipanel.core.contract.memory.memoryRecordSearchAllTypes
import io.github.chinokou.maipanel.core.contract.memory.occurredInstant
import io.github.chinokou.maipanel.core.contract.memory.parseCorrectionAttemptStatus
import io.github.chinokou.maipanel.core.contract.memory.parseCorrectionPlanStatus
import io.github.chinokou.maipanel.core.contract.memory.parseCorrectionRiskLevel
import io.github.chinokou.maipanel.core.contract.memory.parseEpochSeconds
import io.github.chinokou.maipanel.core.contract.memory.parseEvidenceCorrectionMode
import io.github.chinokou.maipanel.core.contract.memory.parseFactAuthority
import io.github.chinokou.maipanel.core.contract.memory.parseFactCardinality
import io.github.chinokou.maipanel.core.contract.memory.parseFactPolarity
import io.github.chinokou.maipanel.core.contract.memory.parseFactProfileSection
import io.github.chinokou.maipanel.core.contract.memory.parseFactScopeType
import io.github.chinokou.maipanel.core.contract.memory.parseFactStability
import io.github.chinokou.maipanel.core.contract.memory.parseFactStatus
import io.github.chinokou.maipanel.core.contract.memory.parseFeedbackRollbackStatus
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryRecordType
import io.github.chinokou.maipanel.core.contract.memory.parseMemorySourceKind
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryTimelineCategory
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryTimelineEventType
import io.github.chinokou.maipanel.core.contract.memory.parseProfileEvidenceType
import io.github.chinokou.maipanel.core.contract.memory.polarityKind
import io.github.chinokou.maipanel.core.contract.memory.profileSectionKind
import io.github.chinokou.maipanel.core.contract.memory.recordType
import io.github.chinokou.maipanel.core.contract.memory.recordTypes
import io.github.chinokou.maipanel.core.contract.memory.riskLevelKind
import io.github.chinokou.maipanel.core.contract.memory.rollbackStatusKind
import io.github.chinokou.maipanel.core.contract.memory.scopeKind
import io.github.chinokou.maipanel.core.contract.memory.sourceKind
import io.github.chinokou.maipanel.core.contract.memory.stabilityKind
import io.github.chinokou.maipanel.core.contract.memory.statusKind
import io.github.chinokou.maipanel.core.contract.memory.toEpochSecondsValue
import io.github.chinokou.maipanel.core.contract.memory.updatedInstant
import io.github.chinokou.maipanel.core.contract.memory.validFromInstant
import io.github.chinokou.maipanel.core.contract.memory.validToInstant
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 记忆域第一组的解析规则（docs/ARCHITECTURE.md §2 第 6 条、§11.9 第 2 条）。 */
class MemoryRecordParserTest {
    @Test
    fun factScopeTypesAreNormalized() {
        assertEquals(FactScopeType.Person, parseFactScopeType("person"))
        assertEquals(FactScopeType.Chat, parseFactScopeType("CHAT"))
        assertEquals(FactScopeType.Unknown, parseFactScopeType("group"))
        assertEquals(FactScopeType.Unknown, parseFactScopeType(null))
        assertEquals("person", FactScopeType.Person.wireValue)
    }

    @Test
    fun factPolaritiesAreNormalized() {
        assertEquals(FactPolarity.Positive, parseFactPolarity("positive"))
        assertEquals(FactPolarity.Negative, parseFactPolarity("Negative"))
        assertEquals(FactPolarity.Unknown, parseFactPolarity("neutral"))
        assertEquals(FactPolarity.Unknown, parseFactPolarity(null))
    }

    @Test
    fun factCardinalitiesAreNormalized() {
        assertEquals(FactCardinality.Single, parseFactCardinality("single"))
        assertEquals(FactCardinality.Set, parseFactCardinality("SET"))
        assertEquals(FactCardinality.Unknown, parseFactCardinality("many"))
        assertEquals(FactCardinality.Unknown, parseFactCardinality(null))
    }

    @Test
    fun factStabilitiesAreNormalized() {
        assertEquals(FactStability.Stable, parseFactStability("stable"))
        assertEquals(FactStability.Temporal, parseFactStability("temporal"))
        assertEquals(FactStability.Uncertain, parseFactStability("uncertain"))
        assertEquals(FactStability.Unknown, parseFactStability("permanent"))
        assertEquals(FactStability.Unknown, parseFactStability(null))
    }

    @Test
    fun factStatusesAreNormalized() {
        assertEquals(FactStatus.Active, parseFactStatus("active"))
        assertEquals(FactStatus.Conflicted, parseFactStatus("conflicted"))
        assertEquals(FactStatus.Superseded, parseFactStatus("superseded"))
        assertEquals(FactStatus.Retracted, parseFactStatus("retracted"))
        assertEquals(FactStatus.Unknown, parseFactStatus("deleted"))
        assertEquals(FactStatus.Unknown, parseFactStatus(null))
    }

    @Test
    fun factProfileSectionsAreNormalized() {
        FactProfileSection.entries
            .filter { section -> section != FactProfileSection.Unknown }
            .forEach { section ->
                assertEquals(section, parseFactProfileSection(section.wireValue))
            }
        assertEquals(FactProfileSection.Unknown, parseFactProfileSection("other_section"))
        assertEquals(FactProfileSection.Unknown, parseFactProfileSection(null))
    }

    @Test
    fun factAuthoritiesAreNormalized() {
        assertEquals(FactAuthority.Manual, parseFactAuthority("manual"))
        assertEquals(FactAuthority.DirectUser, parseFactAuthority("direct_user"))
        assertEquals(FactAuthority.Imported, parseFactAuthority("imported"))
        assertEquals(FactAuthority.SummaryDerived, parseFactAuthority("SUMMARY_DERIVED"))
        assertEquals(FactAuthority.Unknown, parseFactAuthority("inferred"))
        assertEquals(FactAuthority.Unknown, parseFactAuthority(null))
    }

    @Test
    fun recordTypesAreNormalized() {
        assertEquals(MemoryRecordType.Paragraph, parseMemoryRecordType("paragraph"))
        assertEquals(MemoryRecordType.Entity, parseMemoryRecordType("ENTITY"))
        assertEquals(MemoryRecordType.Relation, parseMemoryRecordType("relation"))
        assertEquals(MemoryRecordType.Fact, parseMemoryRecordType("fact"))
        assertEquals(MemoryRecordType.Episode, parseMemoryRecordType("episode"))
        assertEquals(MemoryRecordType.Unknown, parseMemoryRecordType("profile"))
        assertEquals(MemoryRecordType.Unknown, parseMemoryRecordType(null))
        assertEquals("paragraph", MemoryRecordType.Paragraph.wireValue)
    }

    @Test
    fun searchTypesFallBackToAllRecordTypes() {
        val empty: MemoryRecordSearchResponseDto = decode("record-search-empty")

        assertTrue(empty.types.isEmpty())
        assertEquals(memoryRecordSearchAllTypes, empty.recordTypes())
    }

    @Test
    fun searchTypesMapKnownValues() {
        val search: MemoryRecordSearchResponseDto = decode("record-search")

        assertEquals(listOf(MemoryRecordType.Paragraph, MemoryRecordType.Fact), search.recordTypes())
    }

    @Test
    fun sourceKindsAreNormalized() {
        assertEquals(MemorySourceKind.ChatSummary, parseMemorySourceKind("chat_summary"))
        assertEquals(MemorySourceKind.ChatStream, parseMemorySourceKind("chat_stream"))
        assertEquals(MemorySourceKind.ChatHistory, parseMemorySourceKind("chat_history"))
        assertEquals(MemorySourceKind.PersonFact, parseMemorySourceKind("PERSON_FACT"))
        assertEquals(MemorySourceKind.Unknown, parseMemorySourceKind("episode"))
        assertEquals(MemorySourceKind.Unknown, parseMemorySourceKind(null))
    }

    @Test
    fun timelineCategoriesAreNormalized() {
        assertEquals(MemoryTimelineCategory.Paragraph, parseMemoryTimelineCategory("paragraph"))
        assertEquals(MemoryTimelineCategory.Episode, parseMemoryTimelineCategory("episode"))
        assertEquals(MemoryTimelineCategory.Feedback, parseMemoryTimelineCategory("feedback"))
        assertEquals(MemoryTimelineCategory.Profile, parseMemoryTimelineCategory("profile"))
        assertEquals(MemoryTimelineCategory.Delete, parseMemoryTimelineCategory("delete"))
        assertEquals(MemoryTimelineCategory.Maintenance, parseMemoryTimelineCategory("maintenance"))
        assertEquals(MemoryTimelineCategory.Unknown, parseMemoryTimelineCategory("graph"))
        assertEquals(MemoryTimelineCategory.Unknown, parseMemoryTimelineCategory(null))
    }

    @Test
    fun timelineEventTypesAreNormalized() {
        assertEquals(MemoryTimelineEventType.ParagraphCreated, parseMemoryTimelineEventType("paragraph_created"))
        assertEquals(MemoryTimelineEventType.EpisodeUpdated, parseMemoryTimelineEventType("episode_updated"))
        assertEquals(
            MemoryTimelineEventType.FeedbackCorrectionApplied,
            parseMemoryTimelineEventType("feedback_correction_applied"),
        )
        assertEquals(
            MemoryTimelineEventType.FeedbackCorrectionRollback,
            parseMemoryTimelineEventType("feedback_correction_rollback"),
        )
        assertEquals(MemoryTimelineEventType.ProfileOverrideSet, parseMemoryTimelineEventType("profile_override_set"))
        assertEquals(MemoryTimelineEventType.DeleteRestored, parseMemoryTimelineEventType("delete_restored"))
        assertEquals(MemoryTimelineEventType.RelationReinforced, parseMemoryTimelineEventType("RELATION_REINFORCED"))
        assertEquals(MemoryTimelineEventType.RelationFrozen, parseMemoryTimelineEventType("relation_frozen"))
        assertEquals(MemoryTimelineEventType.RelationProtected, parseMemoryTimelineEventType("relation_protected"))
        assertEquals(MemoryTimelineEventType.RelationAccessed, parseMemoryTimelineEventType("relation_accessed"))
        assertEquals(MemoryTimelineEventType.Unknown, parseMemoryTimelineEventType("relation_accessed_more"))
        assertEquals(MemoryTimelineEventType.Unknown, parseMemoryTimelineEventType(null))
    }

    @Test
    fun profileEvidenceTypesAreNormalized() {
        assertEquals(ProfileEvidenceType.Relation, parseProfileEvidenceType("relation"))
        assertEquals(ProfileEvidenceType.Paragraph, parseProfileEvidenceType("paragraph"))
        assertEquals(ProfileEvidenceType.PersonFact, parseProfileEvidenceType("person_fact"))
        assertEquals(ProfileEvidenceType.ChatSummary, parseProfileEvidenceType("CHAT_SUMMARY"))
        assertEquals(ProfileEvidenceType.Unknown, parseProfileEvidenceType("episode"))
        assertEquals(ProfileEvidenceType.Unknown, parseProfileEvidenceType(null))
    }

    @Test
    fun evidenceCorrectionModesAreNormalized() {
        assertEquals(EvidenceCorrectionMode.DeleteRelation, parseEvidenceCorrectionMode("delete_relation"))
        assertEquals(EvidenceCorrectionMode.DeleteParagraph, parseEvidenceCorrectionMode("Delete_Paragraph"))
        assertEquals(EvidenceCorrectionMode.Unknown, parseEvidenceCorrectionMode("delete_entity"))
        assertEquals(EvidenceCorrectionMode.Unknown, parseEvidenceCorrectionMode(null))
    }

    @Test
    fun feedbackRollbackStatusesAreNormalized() {
        assertEquals(FeedbackRollbackStatus.None, parseFeedbackRollbackStatus("none"))
        assertEquals(FeedbackRollbackStatus.Running, parseFeedbackRollbackStatus("running"))
        assertEquals(FeedbackRollbackStatus.RolledBack, parseFeedbackRollbackStatus("rolled_back"))
        assertEquals(FeedbackRollbackStatus.Error, parseFeedbackRollbackStatus("error"))
        assertEquals(FeedbackRollbackStatus.Unknown, parseFeedbackRollbackStatus("paused"))
        assertEquals(FeedbackRollbackStatus.Unknown, parseFeedbackRollbackStatus(null))
    }

    @Test
    fun correctionPlanStatusesAreNormalized() {
        assertEquals(CorrectionPlanStatus.AwaitingConfirmation, parseCorrectionPlanStatus("awaiting_confirmation"))
        assertEquals(CorrectionPlanStatus.Executing, parseCorrectionPlanStatus("executing"))
        assertEquals(CorrectionPlanStatus.Executed, parseCorrectionPlanStatus("executed"))
        assertEquals(CorrectionPlanStatus.Failed, parseCorrectionPlanStatus("failed"))
        assertEquals(CorrectionPlanStatus.RolledBack, parseCorrectionPlanStatus("rolled_back"))
        assertEquals(CorrectionPlanStatus.RollbackFailed, parseCorrectionPlanStatus("rollback_failed"))
        assertEquals(CorrectionPlanStatus.Unknown, parseCorrectionPlanStatus("cancelled"))
        assertEquals(CorrectionPlanStatus.Unknown, parseCorrectionPlanStatus(null))
    }

    @Test
    fun correctionRiskLevelsAreNormalized() {
        assertEquals(CorrectionRiskLevel.Low, parseCorrectionRiskLevel("low"))
        assertEquals(CorrectionRiskLevel.Medium, parseCorrectionRiskLevel("Medium"))
        assertEquals(CorrectionRiskLevel.High, parseCorrectionRiskLevel("high"))
        assertEquals(CorrectionRiskLevel.Unknown, parseCorrectionRiskLevel("critical"))
        assertEquals(CorrectionRiskLevel.Unknown, parseCorrectionRiskLevel(null))
    }

    @Test
    fun correctionAttemptStatusesAreNormalized() {
        assertEquals(CorrectionAttemptStatus.Executing, parseCorrectionAttemptStatus("executing"))
        assertEquals(CorrectionAttemptStatus.Finished, parseCorrectionAttemptStatus("finished"))
        assertEquals(CorrectionAttemptStatus.Failed, parseCorrectionAttemptStatus("failed"))
        assertEquals(CorrectionAttemptStatus.Unknown, parseCorrectionAttemptStatus("skipped"))
        assertEquals(CorrectionAttemptStatus.Unknown, parseCorrectionAttemptStatus(null))
    }

    @Test
    fun epochSecondsParseToInstant() {
        assertEquals(Instant.ofEpochSecond(1762000000), parseEpochSeconds(1762000000.0))
        assertEquals(Instant.ofEpochSecond(1762000000, 750000000), parseEpochSeconds(1762000000.75))
        assertEquals(Instant.ofEpochMilli(-500), parseEpochSeconds(-0.5))
    }

    @Test
    fun epochSecondsRejectMissingAndUnusableValues() {
        assertNull(parseEpochSeconds(null))
        assertNull(parseEpochSeconds(Double.NaN))
        assertNull(parseEpochSeconds(Double.POSITIVE_INFINITY))
        assertNull(parseEpochSeconds(1.0e30))
    }

    @Test
    fun instantWritesBackAsEpochSeconds() {
        assertEquals(1762003600.0, Instant.ofEpochSecond(1762003600).toEpochSecondsValue())
        assertEquals(1762003600.25, Instant.ofEpochSecond(1762003600, 250000000).toEpochSecondsValue())
    }

    @Test
    fun factClaimTimesComeFromFixture() {
        val list: FactListResponseDto = decode("facts-list")
        val first = list.items.first()
        val second = list.items.last()

        assertEquals(Instant.ofEpochSecond(1762000000), first.validFromInstant())
        assertNull(first.validToInstant())
        assertEquals(Instant.ofEpochSecond(1762000000, 750000000), first.createdInstant())
        assertEquals(Instant.ofEpochSecond(1762003600, 250000000), first.updatedInstant())
        assertEquals(Instant.ofEpochSecond(1762090000), second.validToInstant())
    }

    @Test
    fun recordAndTimelineTimesComeFromFixture() {
        val search: MemoryRecordSearchResponseDto = decode("record-search")
        val record = search.items.first()

        assertEquals(Instant.ofEpochSecond(1762000000), record.createdInstant())
        assertEquals(Instant.ofEpochSecond(1762003600), record.updatedInstant())
        val timeline: MemoryTimelineResponseDto = decode("timeline")
        assertEquals(Instant.ofEpochSecond(1762003600), timeline.items.first().occurredInstant())
        val sources: MemorySourceListResponseDto = decode("sources")
        assertEquals(Instant.ofEpochSecond(1762003600), sources.items.first().lastUpdatedInstant())
        assertNull(sources.items.last().lastUpdatedInstant())
    }

    @Test
    fun fixtureEnumsUseTheParser() {
        val facts: FactListResponseDto = decode("facts-list")
        val claim = facts.items.first()
        assertEquals(FactScopeType.Person, claim.scopeKind())
        assertEquals(FactPolarity.Positive, claim.polarityKind())
        assertEquals(FactCardinality.Set, claim.cardinalityKind())
        assertEquals(FactStability.Stable, claim.stabilityKind())
        assertEquals(FactProfileSection.StableFacts, claim.profileSectionKind())
        assertEquals(FactAuthority.Manual, claim.authorityKind())
        assertEquals(FactStatus.Active, claim.statusKind())
        val search: MemoryRecordSearchResponseDto = decode("record-search")
        assertEquals(MemoryRecordType.Fact, search.items.last().recordType())
        val source = decode<MemorySourceListResponseDto>("sources").items.first()
        assertEquals(MemorySourceKind.ChatSummary, source.sourceKind())
        val event = decode<MemoryTimelineResponseDto>("timeline").items.first()
        assertEquals(MemoryTimelineCategory.Profile, event.categoryKind())
        assertEquals(MemoryTimelineEventType.ProfileUpdated, event.eventTypeKind())
        val evidence = decode<ProfileEvidenceResponseDto>("profile-evidence").evidence.first()
        assertEquals(ProfileEvidenceType.Relation, evidence.evidenceTypeKind())
        assertEquals(EvidenceCorrectionMode.DeleteRelation, evidence.correctionModeKind())
        val feedback = decode<FeedbackCorrectionListResponseDto>("feedback-list").items.first()
        assertEquals(FeedbackRollbackStatus.None, feedback.rollbackStatusKind())
        val plans: MemoryCorrectionPlanListResponseDto = decode("correction-plans")
        assertEquals(CorrectionPlanStatus.AwaitingConfirmation, plans.items.first().statusKind())
        val preview: MemoryCorrectionPreviewResponseDto = decode("correction-preview")
        assertEquals(CorrectionPlanStatus.AwaitingConfirmation, preview.plan?.statusKind())
        assertEquals(CorrectionRiskLevel.Medium, preview.plan?.plan?.riskLevelKind())
        val executed: MemoryCorrectionExecuteResponseDto = decode("correction-execute")
        assertEquals(CorrectionAttemptStatus.Finished, executed.execution?.attempt?.statusKind())
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/records", name))
}
