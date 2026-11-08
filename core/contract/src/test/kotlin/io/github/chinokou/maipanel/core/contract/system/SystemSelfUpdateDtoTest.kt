package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 自更新域的 fixtures 解码与解析（契约快照 `system.md` 的自更新一节）。 */
class SystemSelfUpdateDtoTest {
    @Test
    fun statusDecodesLocalAndRemoteState() {
        val status: SelfUpdateStatusDto = decode("self-update-status")

        assertTrue(status.supported)
        assertEquals(SelfUpdateDeploymentType.Git, status.deploymentTypeKind())
        assertEquals("https://github.com/MaiM-with-u/MaiBot", status.repositoryUrl)
        assertEquals("1.3.18", status.currentVersion)
        assertEquals("0123456789abcdef0123456789abcdef01234567", status.currentCommit)
        assertEquals("main", status.branch)
        assertEquals(Instant.ofEpochSecond(1762570000L), status.checkedInstant())
        assertEquals("1.3.19", status.latestVersion)
        assertEquals(2, status.behind)
        assertEquals(1, status.ahead)
        assertTrue(status.updateAvailable)
        assertFalse(status.canApply, "有阻断原因时不能执行更新")
        assertEquals(listOf(SelfUpdateBlocker.DirtyWorktree, SelfUpdateBlocker.Diverged), status.blockerKinds())
        assertEquals(listOf("config/bot_config.toml"), status.dirtyFiles)
        assertTrue(status.dependenciesChanged)
        assertEquals("uv", status.dependencyTool)
        val commit: SelfUpdateCommitDto = status.commits.single()
        assertEquals("89abcdef", commit.shortId)
        assertEquals(LocalDateTime.parse("2026-11-01T09:30:00"), commit.committedLocalDateTime())
        assertEquals("github", status.sourceId)
        assertEquals("GitHub API", status.sourceName)
    }

    @Test
    fun runResultDecodesStagesAndInstants() {
        val status: SelfUpdateStatusDto = decode("self-update-status")
        val result: SelfUpdateRunResultDto = status.lastResult ?: error("fixture 带 last_result")

        assertTrue(result.success)
        assertEquals(Instant.ofEpochSecond(1762480000L), result.startedInstant())
        assertEquals(Instant.ofEpochSecond(1762480060L, 500000000), result.finishedInstant())
        assertEquals("done", result.stage)
        assertEquals("1.3.18", result.fromVersion)
        assertEquals("1.3.19", result.toVersion)
        assertFalse(result.rolledBack)
        assertTrue(result.dependenciesSynced)
    }

    @Test
    fun unfinishedRunHasNoFinishedInstant() {
        val result: SelfUpdateRunResultDto = SelfUpdateRunResultDto(success = false, stage = "merge")

        assertNull(result.startedInstant(), "开始时间为 0 按缺少时间处理")
        assertNull(result.finishedInstant())
    }

    @Test
    fun statusDefaultsWhenNeverChecked() {
        val status: SelfUpdateStatusDto = ContractJson.decodeFromString("""{"supported":false}""")

        assertNull(status.checkedInstant())
        assertNull(status.latestVersion)
        assertNull(status.lastResult)
        assertEquals(0, status.behind)
        assertTrue(status.blockers.isEmpty())
        assertTrue(status.blockerKinds().isEmpty())
        assertEquals("git", status.deploymentType)
    }

    @Test
    fun unknownDeploymentAndBlockersBecomeUnknown() {
        assertEquals(SelfUpdateDeploymentType.Package, parseSelfUpdateDeploymentType("PACKAGE"))
        assertEquals(SelfUpdateDeploymentType.Unknown, parseSelfUpdateDeploymentType("docker"))
        assertEquals(SelfUpdateDeploymentType.Unknown, parseSelfUpdateDeploymentType(null))
        assertEquals(SelfUpdateBlocker.GitMissing, parseSelfUpdateBlocker("git_missing"))
        assertEquals(SelfUpdateBlocker.PackageBusy, parseSelfUpdateBlocker("package_busy"))
        assertEquals(SelfUpdateBlocker.Unknown, parseSelfUpdateBlocker("new_blocker"))
        assertEquals(SelfUpdateBlocker.Unknown, parseSelfUpdateBlocker(null))
        assertEquals(
            listOf(SelfUpdateBlocker.GitMissing, SelfUpdateBlocker.Unknown),
            SelfUpdateStatusDto(blockers = listOf("git_missing", "new_blocker")).blockerKinds(),
        )
    }

    @Test
    fun checkRequestOmitsDefaults() {
        val json: String = ContractJson.encodeToString(SelfUpdateCheckRequestDto(sourceId = "github"))

        assertEquals("""{"source_id":"github"}""", json, "默认前缀与 force=true 不写出，服务端按默认值处理")
    }

    @Test
    fun checkRequestWritesExplicitValues() {
        val json: String =
            ContractJson.encodeToString(
                SelfUpdateCheckRequestDto(sourceId = "custom", customPrefix = "https://mirror.example.com", force = false),
            )

        assertEquals(
            """{"source_id":"custom","custom_prefix":"https://mirror.example.com","force":false}""",
            json,
        )
    }

    @Test
    fun applyRequestWritesExpectedCommit() {
        val json: String =
            ContractJson.encodeToString(
                SelfUpdateApplyRequestDto(sourceId = "github", expectedCommit = "89abcdef0123456789abcdef0123456789abcdef"),
            )

        assertEquals(
            """{"source_id":"github","expected_commit":"89abcdef0123456789abcdef0123456789abcdef"}""",
            json,
        )
    }

    @Test
    fun streamFixtureDecodesToTypedEvents() {
        val lines: List<String> = streamLines("self-update-stream")
        val events: List<SelfUpdateStreamEventDto> =
            lines.map { line -> ContractJson.decodeFromString(SelfUpdateCheckStreamEndpoint.elementSerializer, line) }

        assertEquals(4, events.size)
        assertEquals(SelfUpdateStreamEventDto.Progress("正在读取本地仓库状态"), events[0])
        assertEquals(SelfUpdateStreamEventDto.Heartbeat, events[2])
        val completed: SelfUpdateStreamEventDto.Completed = events[3] as SelfUpdateStreamEventDto.Completed
        assertTrue(completed.status.supported)
        assertEquals(0, completed.status.behind)
        assertNull(completed.status.lastResult)
    }

    @Test
    fun streamErrorLineIsTerminalEvent() {
        val event: SelfUpdateStreamEventDto =
            ContractJson.decodeFromString(SelfUpdateCheckStreamEndpoint.elementSerializer, """{"type":"error","message":"远端获取失败"}""")

        assertEquals(SelfUpdateStreamEventDto.Failed("远端获取失败"), event)
    }

    @Test
    fun unknownStreamLineFailsThenFollowingLineStillDecodes() {
        val events: List<String> = listOf("""{"type":"unknown"}""", """{"type":"heartbeat"}""")

        assertFailsWith<SerializationException> {
            ContractJson.decodeFromString<SelfUpdateStreamEventDto>(SelfUpdateCheckStreamEndpoint.elementSerializer, events[0])
        }
        assertEquals(
            SelfUpdateStreamEventDto.Heartbeat,
            ContractJson.decodeFromString(SelfUpdateCheckStreamEndpoint.elementSerializer, events[1]),
            "单行失败不影响后续行",
        )
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("system", name))

    private fun streamLines(name: String): List<String> = Fixtures.read("system", name).lines().filter { line -> line.isNotBlank() }
}
