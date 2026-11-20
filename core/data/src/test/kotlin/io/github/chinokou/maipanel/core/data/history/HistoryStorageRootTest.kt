package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.data.profile.ProfileId
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** 本机历史记录目录隔离、路径安全与整实例删除测试（docs/ARCHITECTURE.md §8）。 */
class HistoryStorageRootTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun safeProfileIdUsesDirectDirectoryAndUnsafeIdsAvoidCollisions() {
        val baseDir: Path = tempFolder.newFolder("history").toPath()
        val root = HistoryStorageRoot(baseDir)

        val normalDir: Path = root.profileDir(ProfileId("profile-123_abc"))
        assertEquals(baseDir.resolve("profiles").resolve("profile-123_abc"), normalDir)

        val slashIdDir: Path = root.profileDir(ProfileId("a/b"))
        val underscoreIdDir: Path = root.profileDir(ProfileId("a_b"))
        assertNotEquals(slashIdDir, underscoreIdDir)
        assertTrue(slashIdDir.normalize().startsWith(baseDir))
        assertTrue(underscoreIdDir.normalize().startsWith(baseDir))
    }

    @Test
    fun deleteProfileHistoryRemovesAllDomainDirectoriesWithoutTouchingPeers() {
        val baseDir: Path = tempFolder.newFolder("history").toPath()
        val root = HistoryStorageRoot(baseDir)
        val first = ProfileId("first")
        val second = ProfileId("second")

        val firstLogs: Path = root.domainDir(first, "logs").resolve("segments")
        val firstChat: Path = root.domainDir(first, "chat").resolve("segments")
        val secondLogs: Path = root.domainDir(second, "logs").resolve("segments")
        Files.createDirectories(firstLogs)
        Files.createDirectories(firstChat)
        Files.createDirectories(secondLogs)
        Files.writeString(firstLogs.resolve("2026-11-18_0001.jsonl"), "{}\n")
        Files.writeString(firstChat.resolve("2026-11-18_0001.jsonl"), "{}\n")
        val secondFile: Path = Files.writeString(secondLogs.resolve("2026-11-18_0001.jsonl"), "{}\n")

        root.deleteProfileHistory(first)

        assertFalse(Files.exists(root.profileDir(first)))
        assertTrue(Files.exists(secondFile))
    }
}
