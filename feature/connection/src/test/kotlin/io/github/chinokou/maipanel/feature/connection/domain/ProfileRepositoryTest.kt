package io.github.chinokou.maipanel.feature.connection.domain

import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.draft.Draft
import io.github.chinokou.maipanel.core.data.draft.DraftStore
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryDraftStore
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 实例档案的领域入口（docs/ARCHITECTURE.md §6.1、§8）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class ProfileRepositoryTest {
    @Test
    fun saveNewCreatesIdentityAndSelects() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val repository = newRepository(environment)

                val saved: BackendProfile =
                    repository.save(
                        profileId = null,
                        displayName = "家里的 MaiBot",
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                    )

                assertEquals("家里的 MaiBot", saved.displayName)
                assertEquals("credential-" + saved.id.value, saved.credential.value, "凭证引用由实例 id 推出")
                assertEquals(
                    saved,
                    environment.profileStore.profiles
                        .first()
                        .single(),
                )
                assertEquals(saved.id, environment.profileStore.currentProfileId.first(), "新建后成为当前实例")
                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported),
                    environment.controller.state.value,
                    "新建实例后应握手",
                )
            } finally {
                environment.close()
            }
        }

    @Test
    fun saveExistingKeepsIdentityAndCredential() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val existing: BackendProfile = environment.seedProfile(id = "existing")
                environment.tokenVault.write(ref = existing.credential, secret = Secret.of("token-1"))
                val repository = newRepository(environment)

                val saved: BackendProfile =
                    repository.save(
                        profileId = existing.id,
                        displayName = "改名后的实例",
                        endpoint = existing.endpoint,
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                    )

                assertEquals(existing.id, saved.id, "更新保留实例 id")
                assertEquals(existing.credential, saved.credential, "更新保留凭证引用")
                assertEquals(Secret.of("token-1"), environment.tokenVault.read(existing.credential), "更新不动凭证")
                assertEquals(
                    "改名后的实例",
                    environment.profileStore.profiles
                        .first()
                        .single()
                        .displayName,
                )
            } finally {
                environment.close()
            }
        }

    @Test
    fun saveOtherProfileDoesNotSwitchCurrent() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val current: BackendProfile = environment.seedProfile(id = "current")
                val other: BackendProfile = environment.seedProfile(id = "other", current = false)
                environment.controller.connect()
                val repository = newRepository(environment)

                repository.save(
                    profileId = other.id,
                    displayName = "另一个实例",
                    endpoint = other.endpoint,
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = true,
                )

                assertEquals(current.id, environment.profileStore.currentProfileId.first(), "编辑其他实例不切换当前实例")
                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported),
                    environment.controller.state.value,
                    "编辑其他实例不改变会话状态",
                )
            } finally {
                environment.close()
            }
        }

    @Test
    fun selectProfileWritesCurrent() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val first: BackendProfile = environment.seedProfile(id = "first")
                val second: BackendProfile = environment.seedProfile(id = "second", current = false)
                environment.controller.connect()
                val repository = newRepository(environment)

                repository.select(second.id)

                assertEquals(second.id, environment.profileStore.currentProfileId.first())
                assertNotEquals(first.id, environment.profileStore.currentProfileId.first())
            } finally {
                environment.close()
            }
        }

    @Test
    fun deleteCurrentProfilePublishesNoProfile() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                environment.routeLogout()
                val profile: BackendProfile = environment.seedProfile()
                environment.controller.connect()
                val repository = newRepository(environment)

                repository.delete(profile.id)

                assertEquals(SessionState.NoProfile, environment.controller.state.value)
                assertTrue(
                    environment.profileStore.profiles
                        .first()
                        .isEmpty(),
                )
                assertNull(environment.controller.activeSession.value)
            } finally {
                environment.close()
            }
        }

    @Test
    fun deleteOtherProfileKeepsSession() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val current: BackendProfile = environment.seedProfile(id = "current")
                val other: BackendProfile = environment.seedProfile(id = "other", current = false)
                environment.tokenVault.write(ref = other.credential, secret = Secret.of("other-token"))
                environment.controller.connect()
                val repository = newRepository(environment)

                repository.delete(other.id)

                assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), environment.controller.state.value)
                assertEquals(listOf(current), environment.profileStore.profiles.first())
                assertTrue(environment.tokenVault.entries().isEmpty(), "其他实例的凭证应被删除")
            } finally {
                environment.close()
            }
        }

    @Test
    fun savePropagatesIOException() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val repository = newRepository(environment)
                environment.profileStore.upsertFailure = IOException("档案文件无法写入")

                assertFailsWith<IOException> {
                    repository.save(
                        profileId = null,
                        displayName = "实例",
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                    )
                }

                assertTrue(
                    environment.profileStore.profiles
                        .first()
                        .isEmpty(),
                    "写入失败时不应留下档案",
                )
                assertNull(environment.profileStore.currentProfileId.first(), "写入失败时不应切换当前实例")
            } finally {
                environment.close()
            }
        }

    @Test
    fun deletePropagatesIOException() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val profile: BackendProfile = environment.seedProfile()
                val repository = newRepository(environment)
                environment.profileStore.deleteFailure = IOException("档案文件无法写入")

                assertFailsWith<IOException> { repository.delete(profile.id) }

                assertEquals(
                    1,
                    environment.profileStore.profiles
                        .first()
                        .size,
                    "删除失败时档案仍在",
                )
            } finally {
                environment.close()
            }
        }

    @Test
    fun profileByIdReturnsStoredProfile() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val profile: BackendProfile = environment.seedProfile(id = "lookup")
                val repository = newRepository(environment)

                assertEquals(profile, repository.profile(ProfileId("lookup")))
                assertNull(repository.profile(ProfileId("missing")))
            } finally {
                environment.close()
            }
        }

    @Test
    fun deleteCurrentProfileClearsDrafts() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                environment.routeLogout()
                val profile: BackendProfile = environment.seedProfile()
                environment.controller.connect()
                val draftStore: InMemoryDraftStore = InMemoryDraftStore()
                draftStore.write(
                    Draft(
                        profileId = profile.id,
                        target = "setup/bot",
                        baselineFingerprint = "fingerprint",
                        values = emptyMap(),
                        updatedAt = Instant.parse("2026-11-04T00:00:00Z"),
                    ),
                )
                val repository = newRepository(environment = environment, draftStore = draftStore)

                repository.delete(profile.id)

                assertTrue(draftStore.allDrafts().isEmpty(), "删除实例后应清理该实例的草稿")
            } finally {
                environment.close()
            }
        }

    @Test
    fun draftCleanupFailureOnlyLogs() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                environment.routeLogout()
                val profile: BackendProfile = environment.seedProfile()
                environment.controller.connect()
                val draftStore: InMemoryDraftStore = InMemoryDraftStore()
                draftStore.deleteAllFailure = IOException("草稿文件无法写入")
                val repository = newRepository(environment = environment, draftStore = draftStore)

                repository.delete(profile.id)

                assertEquals(SessionState.NoProfile, environment.controller.state.value, "草稿清理失败不影响实例删除")
                assertTrue(
                    environment.logger.entries.any { entry ->
                        entry.level == RecordingLogger.Level.Error && entry.message.contains("草稿")
                    },
                    "草稿清理失败应记录日志",
                )
            } finally {
                environment.close()
            }
        }

    private fun newRepository(
        environment: TestSessionEnvironment,
        draftStore: DraftStore = InMemoryDraftStore(),
    ): ProfileRepository =
        ProfileRepository(
            profileStore = environment.profileStore,
            sessionController = environment.controller,
            draftStore = draftStore,
            logger = environment.logger,
        )
}
