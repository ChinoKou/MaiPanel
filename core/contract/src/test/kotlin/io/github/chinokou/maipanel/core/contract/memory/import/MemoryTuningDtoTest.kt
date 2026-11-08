package io.github.chinokou.maipanel.core.contract.memory.import

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningApplyResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningFusionMethod
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningIntensity
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningObjective
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningProfileResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningReportFormat
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningReportResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningRollbackResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningRoundsResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningSettingsResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningSparseMode
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningVectorPoolMode
import io.github.chinokou.maipanel.core.contract.memory.appliedInstant
import io.github.chinokou.maipanel.core.contract.memory.defaultIntensityKind
import io.github.chinokou.maipanel.core.contract.memory.defaultObjectiveKind
import io.github.chinokou.maipanel.core.contract.memory.formatKind
import io.github.chinokou.maipanel.core.contract.memory.intensityKind
import io.github.chinokou.maipanel.core.contract.memory.methodKind
import io.github.chinokou.maipanel.core.contract.memory.modeKind
import io.github.chinokou.maipanel.core.contract.memory.objectiveKind
import io.github.chinokou.maipanel.core.contract.memory.rolledBackInstant
import io.github.chinokou.maipanel.core.contract.memory.statusKind
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 检索调优的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryTuningDtoTest {
    @Test
    fun profileDecodesNormalizedParameters() {
        val response: MemoryTuningProfileResponseDto = decode("tuning-profile")

        assertTrue(response.success)
        val profile = assertNotNull(response.profile)
        assertEquals(200, profile.retrieval.topKParagraphs)
        assertEquals(30, profile.retrieval.topKFinal)
        assertEquals(0.6, profile.retrieval.alpha)
        assertTrue(profile.retrieval.enablePpr)
        assertEquals(MemoryTuningSparseMode.Hybrid, profile.retrieval.sparse.modeKind())
        assertEquals(120, profile.retrieval.sparse.candidateK)
        assertEquals(MemoryTuningFusionMethod.WeightedRrf, profile.retrieval.fusion.methodKind())
        assertEquals(60, profile.retrieval.fusion.rrfK)
        assertEquals(MemoryTuningVectorPoolMode.Dual, profile.retrieval.vectorPools.modeKind())
        assertEquals(40, profile.retrieval.vectorPools.relationIntent.graphTopK)
        assertEquals(0.9, profile.threshold.maxThreshold)
        assertEquals(5, profile.threshold.minResults)
        assertEquals(profile, response.runtimeProfile)
        assertEquals(profile, response.persistableProfile)
        assertEquals("示例 TOML 片段", response.toml)
        val settings = assertNotNull(response.settings)
        assertEquals(MemoryTuningObjective.Balanced, settings.defaultObjectiveKind())
        assertEquals(MemoryTuningIntensity.Standard, settings.defaultIntensityKind())
        assertEquals(20, settings.defaultRounds)
    }

    @Test
    fun profileFailureKeepsSettingsObject() {
        val response: MemoryTuningProfileResponseDto = decode("tuning-profile-failed")

        assertFalse(response.success)
        assertEquals("tuning manager 未初始化", response.message)
        assertNull(response.profile)
        assertNotNull(response.settings)
    }

    @Test
    fun applyProfileDecodesSnapshotAndRuntimeRebuild() {
        val response: MemoryTuningApplyResponseDto = decode("tuning-profile-apply")

        assertTrue(response.success)
        assertEquals("manual", response.reason)
        assertNotNull(response.appliedInstant())
        assertFalse(response.persisted)
        assertTrue(response.runtimeRebuilt)
        assertTrue(response.validationPassed)
        assertEquals(240, response.applied?.retrieval?.topKParagraphs)
        assertEquals(200, response.rollbackSnapshot?.retrieval?.topKParagraphs)
        assertEquals("", response.applyError)
        assertNull(response.persistError)
    }

    @Test
    fun applyProfileFailureCarriesError() {
        val response: MemoryTuningApplyResponseDto = decode("tuning-profile-apply-failed")

        assertFalse(response.success)
        assertEquals("检索运行时热重建失败", response.message)
        assertNull(response.applied)
    }

    @Test
    fun settingsDecodeLimits() {
        val response: MemoryTuningSettingsResponseDto = decode("tuning-settings")

        val settings = assertNotNull(response.settings)
        assertTrue(settings.enabled)
        assertEquals(8, settings.maxQueueSize)
        assertEquals(1200, settings.pollIntervalMs)
        assertEquals(10.0, settings.evalQueryTimeoutSeconds)
        assertEquals(3, settings.llmRetry.maxAttempts)
        assertEquals(2.0, settings.llmRetry.backoffMultiplier)
    }

    @Test
    fun taskListDecodesStatusesAndObjectives() {
        val response: MemoryTuningTaskListResponseDto = decode("tuning-tasks")

        assertEquals(2, response.count)
        val running = response.items.first()
        assertEquals(MemoryTuningTaskStatus.Running, running.statusKind())
        assertEquals(MemoryTuningObjective.Balanced, running.objectiveKind())
        assertEquals(7, running.roundsDone)
        assertNull(running.finishedAt)
        val completed = response.items.last()
        assertEquals(MemoryTuningTaskStatus.Completed, completed.statusKind())
        assertEquals(MemoryTuningObjective.PrecisionPriority, completed.objectiveKind())
        assertEquals(MemoryTuningIntensity.Quick, completed.intensityKind())
        assertTrue(completed.recommended)
        assertEquals(0.71, completed.bestScore)
        assertEquals("imports/tuning/report.md", completed.artifactPaths["report_md"])
    }

    @Test
    fun createdTaskStartsQueued() {
        val response: MemoryTuningTaskResponseDto = decode("tuning-task-created")

        val task = assertNotNull(response.task)
        assertEquals(MemoryTuningTaskStatus.Queued, task.statusKind())
        assertEquals(-1.0, task.bestScore)
        assertEquals(32, task.roundsTotal)
        assertNull(task.startedAt)
    }

    @Test
    fun taskCreationFailureCarriesQueueError() {
        val response: MemoryTuningTaskResponseDto = decode("tuning-task-failed")

        assertFalse(response.success)
        assertEquals("调优任务队列已满，请稍后重试", response.message)
        assertNull(response.task)
    }

    @Test
    fun cancelledTaskIsCancelRequested() {
        val response: MemoryTuningTaskResponseDto = decode("tuning-task-cancelled")

        val task = assertNotNull(response.task)
        assertEquals(MemoryTuningTaskStatus.CancelRequested, task.statusKind())
        assertEquals(8, task.roundsDone)
    }

    @Test
    fun taskDetailDecodesParamsAndRounds() {
        val response: MemoryTuningTaskDetailResponseDto = decode("tuning-task-detail")

        val task = assertNotNull(response.task)
        assertEquals(MemoryTuningTaskStatus.Completed, task.statusKind())
        val params = assertNotNull(task.params)
        assertEquals(24, params.sampleSize)
        assertEquals(20, params.topKEval)
        assertEquals(20261108, params.seed)
        assertTrue(params.llmEnabled)
        assertEquals(
            MemoryTuningSparseMode.Hybrid,
            task.bestProfile
                ?.retrieval
                ?.sparse
                ?.modeKind(),
        )
        assertEquals(
            MemoryTuningFusionMethod.AlphaLegacy,
            task.bestProfile
                ?.retrieval
                ?.fusion
                ?.methodKind(),
        )
        assertEquals(
            MemoryTuningVectorPoolMode.Single,
            task.bestProfile
                ?.retrieval
                ?.vectorPools
                ?.modeKind(),
        )
        assertEquals(0.71, task.bestMetrics["precision"]?.jsonPrimitive?.double)
        assertEquals(1, task.applyLog.size)
        assertNotNull(task.applyLog.single().appliedInstant())
        assertEquals(2, task.rounds.size)
        assertEquals(1, task.rounds.last().roundIndex)
        assertEquals(290.25, task.rounds.last().latencyMs)
        assertEquals("", response.message)
    }

    @Test
    fun roundsPageDecodesItems() {
        val response: MemoryTuningRoundsResponseDto = decode("tuning-rounds")

        assertEquals(2, response.total)
        assertEquals(0, response.offset)
        assertEquals(50, response.limit)
        assertEquals(0.61, response.items.first().score)
    }

    @Test
    fun reportDecodesMarkdownContent() {
        val response: MemoryTuningReportResponseDto = decode("tuning-report")

        assertTrue(response.success)
        assertEquals(MemoryTuningReportFormat.Markdown, response.formatKind())
        assertTrue(response.content.startsWith("# 示例调优对比报告"))
        assertEquals("/srv/maibot/data/imports/tuning/report.md", response.path)
        assertEquals("", response.message)
    }

    @Test
    fun reportMissingTaskIsBusinessFailure() {
        val response: MemoryTuningReportResponseDto = decode("tuning-report-missing")

        assertFalse(response.success)
        assertEquals("", response.content)
        assertEquals("任务不存在", response.message)
    }

    @Test
    fun applyBestDecodesPersistResult() {
        val response: MemoryTuningApplyResponseDto = decode("tuning-apply-best")

        assertTrue(response.persisted)
        assertTrue(response.runtimeRebuilt)
        assertTrue(response.validationPassed)
        assertTrue(response.reason.startsWith("task:tuning-task-sample-0002"))
        assertNotNull(response.appliedInstant())
        assertNotNull(response.persistResult)
        assertNotNull(response.applied)
        val applied = assertNotNull(response.applied)
        assertEquals(0.85, applied.threshold.maxThreshold)
    }

    @Test
    fun applyBestFailureKeepsPersistedFlag() {
        val response: MemoryTuningApplyResponseDto = decode("tuning-apply-best-failed")

        assertFalse(response.success)
        assertFalse(response.persisted)
        assertEquals("任务未完成，无法应用最优参数", response.message)
    }

    @Test
    fun rollbackDecodesSnapshot() {
        val response: MemoryTuningRollbackResponseDto = decode("tuning-rollback")

        assertTrue(response.runtimeRebuilt)
        assertNotNull(response.rolledBackInstant())
        assertEquals(200, response.rolledBackTo?.retrieval?.topKParagraphs)
        assertEquals(0.9, response.rolledBackTo?.threshold?.maxThreshold)
    }

    @Test
    fun rollbackWithoutSnapshotIsBusinessFailure() {
        val response: MemoryTuningRollbackResponseDto = decode("tuning-rollback-failed")

        assertFalse(response.success)
        assertEquals("暂无可回滚的参数快照", response.message)
        assertNull(response.rolledBackTo)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/import", name))
}
