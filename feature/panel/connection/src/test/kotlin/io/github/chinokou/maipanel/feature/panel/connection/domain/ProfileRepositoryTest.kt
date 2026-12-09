package io.github.chinokou.maipanel.feature.panel.connection.domain

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.session.ProfileSaveOutcome
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 实例档案的领域入口（docs/ARCHITECTURE.md §6.1、§6.3、§8）。
 *
 * 保存经 `SessionController.saveProfile`：本机档案、连接凭证与当前项在会话互斥量中一起写入。
 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class ProfileRepositoryTest {
    @Test
    fun saveNewCreatesIdentityAndSelects() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val repository = newRepository(environment)

                val outcome: ProfileSaveOutcome =
                    repository.save(
                        profileId = null,
                        displayName = "家里的 MaiBot",
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                        connectionToken = null,
                    )

                assertEquals("家里的 MaiBot", outcome.profile.displayName)
                assertNull(outcome.profile.accessToken, "没有输入新令牌时档案不保存访问令牌")
                assertEquals(
                    outcome.profile,
                    environment.profileStore.profiles
                        .first()
                        .single(),
                )
                assertEquals(outcome.profile.id, environment.profileStore.currentProfileId.first(), "新建后成为当前实例")
                assertIs<SessionState.Ready>(outcome.sessionState, "新建实例后应握手")
            } finally {
                environment.close()
            }
        }

    @Test
    fun saveNewWithTokenWritesCredentialAndConnects() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val repository = newRepository(environment)

                val outcome: ProfileSaveOutcome =
                    repository.save(
                        profileId = null,
                        displayName = "家里的 MaiBot",
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                        connectionToken = Secret.of(TOKEN),
                    )

                assertEquals(Secret.of(TOKEN), outcome.profile.accessToken, "新令牌应写入档案")
                assertEquals(Secret.of(TOKEN), environment.profileStore.currentProfile()?.accessToken, "档案库应持久化新令牌")
                assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "新令牌应进入内存缓存")
                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported, serverVersion = CoreCompatibility.MIN_SUPPORTED),
                    environment.controller.state.value,
                    "保存并连接应握手就绪",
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
                val existing: BackendProfile = environment.seedProfile(id = "existing", accessToken = Secret.of(TOKEN))
                environment.controller.connect()
                val repository = newRepository(environment)

                val outcome: ProfileSaveOutcome =
                    repository.save(
                        profileId = existing.id,
                        displayName = "改名后的实例",
                        endpoint = existing.endpoint,
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                        connectionToken = null,
                    )

                assertEquals(existing.id, outcome.profile.id, "更新保留实例 id")
                assertEquals(Secret.of(TOKEN), outcome.profile.accessToken, "不填新值不动凭证")
                assertEquals(
                    "改名后的实例",
                    environment.profileStore.profiles
                        .first()
                        .single()
                        .displayName,
                )
                assertNull(outcome.sessionState, "只改名称不重新握手")
            } finally {
                environment.close()
            }
        }

    @Test
    fun saveExistingConnectionChangeReconnects() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val existing: BackendProfile = environment.seedProfile(accessToken = Secret.of(TOKEN))
                environment.controller.connect()
                val repository = newRepository(environment)
                val callsBefore: Int = environment.requests().size

                val outcome: ProfileSaveOutcome =
                    repository.save(
                        profileId = existing.id,
                        displayName = existing.displayName,
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.PinnedCertificate(ByteArray(32)),
                        cleartextAcknowledged = true,
                        connectionToken = null,
                    )

                assertTrue(environment.requests().size > callsBefore, "连接参数变化应重新握手")
                assertIs<SessionState.Ready>(outcome.sessionState, "握手结果应回到就绪")
                assertIs<TrustPolicy.PinnedCertificate>(outcome.profile.trustPolicy, "信任策略应写入档案")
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

                val outcome: ProfileSaveOutcome =
                    repository.save(
                        profileId = other.id,
                        displayName = "另一个实例",
                        endpoint = other.endpoint,
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                        connectionToken = null,
                    )

                assertEquals(current.id, environment.profileStore.currentProfileId.first(), "编辑其他实例不切换当前实例")
                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported, serverVersion = CoreCompatibility.MIN_SUPPORTED),
                    environment.controller.state.value,
                    "编辑其他实例不改变会话状态",
                )
                assertNull(outcome.sessionState, "编辑其他实例不重新握手")
            } finally {
                environment.close()
            }
        }

    @Test
    fun hasStoredCredentialReflectsProfile() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile()
                val repository = newRepository(environment)
                assertFalse(repository.hasStoredCredential(profile.id), "没有凭证时应为 false")

                environment.profileStore.updateAccessToken(profile.id, Secret.of(TOKEN))

                assertTrue(repository.hasStoredCredential(profile.id), "写入后应为 true")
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
                val other: BackendProfile = environment.seedProfile(id = "other", current = false, accessToken = Secret.of("other-token"))
                environment.controller.connect()
                val repository = newRepository(environment)

                repository.delete(other.id)

                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported, serverVersion = CoreCompatibility.MIN_SUPPORTED),
                    environment.controller.state.value,
                )
                assertEquals(listOf(current), environment.profileStore.profiles.first())
            } finally {
                environment.close()
            }
        }

    @Test
    fun savePropagatesProfileWriteIOException() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                environment.seedProfile(id = "current")
                environment.controller.connect()
                val repository = newRepository(environment)
                environment.profileStore.upsertFailure = IOException("档案写入失败")

                assertFailsWith<IOException> {
                    repository.save(
                        profileId = null,
                        displayName = "家里的 MaiBot",
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                        connectionToken = null,
                    )
                }
            } finally {
                environment.close()
            }
        }

    private fun newRepository(environment: TestSessionEnvironment): ProfileRepository =
        ProfileRepository(
            profileStore = environment.profileStore,
            sessionController = environment.controller,
        )

    private companion object {
        private const val TOKEN: String = "token-1"
    }
}
