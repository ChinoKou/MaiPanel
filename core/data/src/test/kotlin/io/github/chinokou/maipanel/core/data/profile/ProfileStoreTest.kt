package io.github.chinokou.maipanel.core.data.profile

import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Base64
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [DataStoreProfileStore] 的持久化行为（docs/ARCHITECTURE.md §8）。 */
@OptIn(ExperimentalCoroutinesApi::class) // StandardTestDispatcher 是协程库的实验 API，测试注入它以使用虚拟时间。
class ProfileStoreTest {
    @get:Rule
    val temporaryFolder: TemporaryFolder = TemporaryFolder()

    private val openedStores: MutableList<DataStoreProfileStore> = mutableListOf()

    @After
    fun tearDown() {
        openedStores.forEach { store -> store.close() }
    }

    @Test
    fun emptyDocument() =
        runTest {
            val store: DataStoreProfileStore = newStore(profileFile("empty"))

            assertTrue(store.profiles.first().isEmpty(), "新文件不应包含档案")
            assertNull(store.currentProfileId.first(), "新文件不应有当前实例")
            assertNull(store.currentProfile(), "新文件不应有当前实例档案")
        }

    @Test
    fun upsertAndRead() =
        runTest {
            val store: DataStoreProfileStore = newStore(profileFile("upsert-and-read"))
            val first: BackendProfile = profile(id = "first")
            val second: BackendProfile = profile(id = "second")

            store.upsert(first)
            store.upsert(second)

            val profiles: List<BackendProfile> = store.profiles.first()
            assertEquals(listOf(first, second), profiles, "档案应按写入顺序排列")
            store.setCurrent(first.id)
            assertEquals(first.id, store.currentProfileId.first(), "当前实例 id 与设置值不一致")
            assertEquals(profiles.single { profile -> profile.id == first.id }, store.currentProfile(), "当前实例档案与档案列表不一致")
        }

    @Test
    fun upsertReplaces() =
        runTest {
            val store: DataStoreProfileStore = newStore(profileFile("upsert-replaces"))
            val original: BackendProfile = profile(id = "same", displayName = "旧名称")
            val updated: BackendProfile = profile(id = "same", displayName = "新的名称")

            store.upsert(original)
            store.upsert(updated)

            val profiles: List<BackendProfile> = store.profiles.first()
            assertEquals(1, profiles.size, "同一 id 写入两次只应有一个档案")
            assertEquals("新的名称", profiles.single().displayName, "档案名称应为第二次写入的值")
        }

    @Test
    fun setCurrentRejectsUnknown() =
        runTest {
            val store: DataStoreProfileStore = newStore(profileFile("set-current-rejects"))
            store.upsert(profile(id = "known"))

            assertFailsWith<IllegalArgumentException> {
                store.setCurrent(ProfileId("missing"))
            }
        }

    @Test
    fun deleteClearsCurrent() =
        runTest {
            val store: DataStoreProfileStore = newStore(profileFile("delete-clears-current"))
            val first: BackendProfile = profile(id = "first")
            val second: BackendProfile = profile(id = "second")
            store.upsert(first)
            store.upsert(second)
            store.setCurrent(first.id)

            store.delete(first.id)

            assertEquals(listOf(second), store.profiles.first(), "删除后应只剩另一个档案")
            assertNull(store.currentProfileId.first(), "删除当前档案后不应保留当前实例")
            assertNull(store.currentProfile(), "删除当前档案后不应返回当前实例档案")
        }

    @Test
    fun persistsAcrossInstances() =
        runTest {
            val file: File = profileFile("persists")
            val first: BackendProfile = profile(id = "first")
            val second: BackendProfile = profile(id = "second")
            val firstStore: DataStoreProfileStore = newStore(file)
            firstStore.upsert(first)
            firstStore.upsert(second)
            firstStore.setCurrent(second.id)
            firstStore.close()
            testScheduler.advanceUntilIdle()

            val reopened: DataStoreProfileStore = newStore(file)

            assertEquals(listOf(first, second), reopened.profiles.first(), "重新打开后档案内容不一致")
            assertEquals(second.id, reopened.currentProfileId.first(), "重新打开后当前实例不一致")
        }

    @Test
    fun autoLoginRoundTrip() =
        runTest {
            val file: File = profileFile("auto-login")
            val expected: BackendProfile = profile(id = "auto").copy(autoLogin = true)
            val firstStore: DataStoreProfileStore = newStore(file)
            firstStore.upsert(expected)
            firstStore.close()
            testScheduler.advanceUntilIdle()

            val reopened: DataStoreProfileStore = newStore(file)

            assertEquals(expected, reopened.profiles.first().single(), "自动登录设置应随档案保存")
        }

    @Test
    fun trustPolicyRoundTrip() =
        runTest {
            val store: DataStoreProfileStore = newStore(profileFile("trust-policy"))
            val fingerprint: ByteArray = ByteArray(32) { index -> index.toByte() }
            val pinned: BackendProfile =
                profile(id = "pinned", trustPolicy = TrustPolicy.PinnedCertificate(fingerprint))
            val system: BackendProfile = profile(id = "system", trustPolicy = TrustPolicy.System)

            store.upsert(pinned)
            store.upsert(system)

            val profiles: List<BackendProfile> = store.profiles.first()
            val pinnedPolicy: TrustPolicy.PinnedCertificate =
                assertIs<TrustPolicy.PinnedCertificate>(profiles.single { it.id == pinned.id }.trustPolicy)
            assertContentEquals(fingerprint, pinnedPolicy.sha256, "证书指纹字节不一致")
            assertIs<TrustPolicy.System>(profiles.single { it.id == system.id }.trustPolicy)
        }

    @Test
    fun corruptFileResets() =
        runTest {
            val file: File = profileFile("corrupt")
            val firstStore: DataStoreProfileStore = newStore(file)
            firstStore.upsert(profile(id = "first"))
            firstStore.close()
            testScheduler.advanceUntilIdle()
            file.writeText("not json")

            assertCorruptDocumentResets(file = file, description = "内容不是 JSON")
        }

    @Test
    fun higherVersionResets() =
        runTest {
            val file: File = profileFile("higher-version")
            writeDocument(file = file, document = ProfileDocument(version = PROFILE_DOCUMENT_VERSION + 1))

            assertCorruptDocumentResets(file = file, description = "版本高于当前版本")
        }

    @Test
    fun lowerVersionResets() =
        runTest {
            val file: File = profileFile("lower-version")
            writeDocument(file = file, document = ProfileDocument(version = PROFILE_DOCUMENT_VERSION - 1))

            assertCorruptDocumentResets(file = file, description = "版本低于当前版本")
        }

    @Test
    fun unknownSchemeResets() =
        runTest {
            val file: File = profileFile("unknown-scheme")
            writeDocument(
                file = file,
                document = ProfileDocument(profiles = listOf(brokenRecord(scheme = "gopher"))),
            )

            assertCorruptDocumentResets(file = file, description = "协议名无法识别")
        }

    @Test
    fun invalidFingerprintResets() =
        runTest {
            val file: File = profileFile("invalid-fingerprint")
            val tooShort: String = Base64.getEncoder().encodeToString(ByteArray(4))
            writeDocument(
                file = file,
                document =
                    ProfileDocument(
                        profiles =
                            listOf(
                                brokenRecord(
                                    trustPolicy = "pinned",
                                    fingerprint = tooShort,
                                ),
                            ),
                    ),
            )

            assertCorruptDocumentResets(file = file, description = "证书指纹长度不对")
        }

    private fun TestScope.newStore(
        file: File,
        logger: RecordingLogger = RecordingLogger(),
    ): DataStoreProfileStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store: DataStoreProfileStore =
            DataStoreProfileStore(file, FakeAppDispatchers(io = dispatcher, default = dispatcher), logger)
        openedStores += store
        return store
    }

    /** 写入损坏的文档并确认读取时重置为空文档、记录一条错误日志。 */
    private suspend fun TestScope.assertCorruptDocumentResets(
        file: File,
        description: String,
    ) {
        val logger: RecordingLogger = RecordingLogger()
        val store: DataStoreProfileStore = newStore(file = file, logger = logger)

        assertTrue(store.profiles.first().isEmpty(), "$description 的文件应重置为空文档")
        assertNull(store.currentProfileId.first(), "$description 的文件不应有当前实例")
        val errorEntries: List<RecordingLogger.LoggerEntry> =
            logger.entries.filter { entry -> entry.level == RecordingLogger.Level.Error }
        assertEquals(1, errorEntries.size, "$description 的文件应记录一条错误日志")
    }

    private fun writeDocument(
        file: File,
        document: ProfileDocument,
    ) {
        file.writeText(LocalJson.encodeToString(ProfileDocument.serializer(), document))
    }

    private fun profileFile(name: String): File = File(temporaryFolder.newFolder(name), "profiles.json")

    private fun brokenRecord(
        scheme: String = "Https",
        trustPolicy: String = "system",
        fingerprint: String? = null,
    ): ProfileRecord =
        ProfileRecord(
            id = "broken",
            displayName = "损坏的档案",
            scheme = scheme,
            host = "maibot.example",
            port = 8000,
            basePath = "",
            trustPolicy = trustPolicy,
            pinnedCertificateSha256 = fingerprint,
            cleartextAcknowledged = false,
            credential = "credential-broken",
        )

    private fun profile(
        id: String,
        displayName: String = "实例 $id",
        trustPolicy: TrustPolicy = TrustPolicy.System,
    ): BackendProfile =
        BackendProfile(
            id = ProfileId(id),
            displayName = displayName,
            endpoint = ServerEndpoint(Scheme.Https, "maibot.example", 8000, ""),
            trustPolicy = trustPolicy,
            cleartextAcknowledged = false,
            credential = CredentialRef("credential-$id"),
        )
}
