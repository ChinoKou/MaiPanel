package io.github.chinokou.maipanel.core.data.draft

import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 草稿的持久化行为（docs/ARCHITECTURE.md §8、§11.6 第 7 条）。 */
@OptIn(ExperimentalCoroutinesApi::class) // StandardTestDispatcher 是协程库的实验 API，测试注入它以使用虚拟时间。
class DraftStoreTest {
    @get:Rule
    val temporaryFolder: TemporaryFolder = TemporaryFolder()

    private val openedStores: MutableList<DataStoreDraftStore> = mutableListOf()

    @After
    fun tearDown() {
        openedStores.forEach { store -> store.close() }
    }

    @Test
    fun readWriteDelete() =
        runTest {
            val store: DataStoreDraftStore = newStore(draftFile("read-write-delete"))
            val draft: Draft = draft(profileId = "profile-1", target = TARGET_BOT, values = mapOf("bot.nickname" to JsonPrimitive("麦子")))

            assertNull(store.read(draft.profileId, draft.target), "新文件不应有草稿")
            store.write(draft)
            val readBack: Draft = store.read(draft.profileId, draft.target) ?: error("草稿应可读回")
            assertEquals(draft, readBack, "读回的草稿应与写入的一致")

            store.delete(draft.profileId, draft.target)
            assertNull(store.read(draft.profileId, draft.target), "删除后不应再读到草稿")
        }

    @Test
    fun writeReplacesSameTarget() =
        runTest {
            val store: DataStoreDraftStore = newStore(draftFile("replace"))
            val first: Draft = draft(profileId = "profile-1", target = TARGET_BOT, values = mapOf("bot.nickname" to JsonPrimitive("甲")))
            val second: Draft = draft(profileId = "profile-1", target = TARGET_BOT, values = mapOf("bot.nickname" to JsonPrimitive("乙")))

            store.write(first)
            store.write(second)

            assertEquals(second, store.read(first.profileId, first.target))
        }

    @Test
    fun deleteAllClearsOneProfile() =
        runTest {
            val store: DataStoreDraftStore = newStore(draftFile("delete-all"))
            store.write(draft(profileId = "profile-1", target = TARGET_BOT, values = emptyMap()))
            store.write(draft(profileId = "profile-1", target = TARGET_MODELS, values = emptyMap()))
            store.write(draft(profileId = "profile-2", target = TARGET_BOT, values = emptyMap()))

            store.deleteAll(ProfileId("profile-1"))

            assertNull(store.read(ProfileId("profile-1"), TARGET_BOT))
            assertNull(store.read(ProfileId("profile-1"), TARGET_MODELS))
            assertTrue(store.read(ProfileId("profile-2"), TARGET_BOT) != null, "其他实例的草稿应保留")
        }

    @Test
    fun persistsAcrossInstances() =
        runTest {
            val file: File = draftFile("persists")
            val draft: Draft = draft(profileId = "profile-1", target = TARGET_BOT, values = mapOf("bot.nickname" to JsonPrimitive("麦子")))
            val firstStore: DataStoreDraftStore = newStore(file)
            firstStore.write(draft)
            firstStore.close()
            testScheduler.advanceUntilIdle()

            val reopened: DataStoreDraftStore = newStore(file)

            assertEquals(draft, reopened.read(draft.profileId, draft.target), "重新打开后草稿内容不一致")
        }

    /** 草稿值原样往返；密码字段的过滤由向导 ViewModel 在写入前完成（docs/ARCHITECTURE.md §11.6 第 7 条）。 */
    @Test
    fun valuesRoundTripThroughStore() =
        runTest {
            val store: DataStoreDraftStore = newStore(draftFile("no-password"))
            val values: Map<String, JsonElement> =
                mapOf(
                    "bot.nickname" to JsonPrimitive("麦子"),
                    "bot.platform" to JsonPrimitive("qq"),
                )
            store.write(draft(profileId = "profile-1", target = TARGET_BOT, values = values))

            val readBack: Draft = store.read(ProfileId("profile-1"), TARGET_BOT) ?: error("草稿应可读回")
            assertEquals(values, readBack.values)
        }

    @Test
    fun corruptFileResets() =
        runTest {
            val file: File = draftFile("corrupt")
            val firstStore: DataStoreDraftStore = newStore(file)
            firstStore.write(draft(profileId = "profile-1", target = TARGET_BOT, values = emptyMap()))
            firstStore.close()
            testScheduler.advanceUntilIdle()
            file.writeText("not json")

            val logger: RecordingLogger = RecordingLogger()
            val reopened: DataStoreDraftStore = newStore(file = file, logger = logger)

            assertNull(reopened.read(ProfileId("profile-1"), TARGET_BOT), "损坏文件应重置为空文档")
            val errors: List<RecordingLogger.LoggerEntry> =
                logger.entries.filter { entry -> entry.level == RecordingLogger.Level.Error }
            assertEquals(1, errors.size, "损坏文件应记录一条错误日志")
        }

    @Test
    fun higherVersionResets() =
        runTest {
            val file: File = draftFile("higher-version")
            writeDocument(file = file, document = DraftDocument(version = DRAFT_DOCUMENT_VERSION + 1))

            val logger: RecordingLogger = RecordingLogger()
            val store: DataStoreDraftStore = newStore(file = file, logger = logger)

            assertNull(store.read(ProfileId("profile-1"), TARGET_BOT), "版本高于当前版本的文件应重置")
            assertTrue(logger.entries.any { entry -> entry.level == RecordingLogger.Level.Error })
        }

    private fun TestScope.newStore(
        file: File,
        logger: RecordingLogger = RecordingLogger(),
    ): DataStoreDraftStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store: DataStoreDraftStore =
            DataStoreDraftStore(file, FakeAppDispatchers(io = dispatcher, default = dispatcher), logger)
        openedStores += store
        return store
    }

    private fun writeDocument(
        file: File,
        document: DraftDocument,
    ) {
        file.writeText(LocalJson.encodeToString(DraftDocument.serializer(), document))
    }

    private fun draftFile(name: String): File = File(temporaryFolder.newFolder(name), "drafts.json")

    private fun draft(
        profileId: String,
        target: String,
        values: Map<String, JsonElement>,
    ): Draft =
        Draft(
            profileId = ProfileId(profileId),
            target = target,
            baselineFingerprint = "fingerprint",
            values = values,
            updatedAt = Instant.parse("2026-11-04T00:00:00Z"),
        )

    private companion object {
        private const val TARGET_BOT: String = "setup/bot"
        private const val TARGET_MODELS: String = "setup/models"
    }
}
