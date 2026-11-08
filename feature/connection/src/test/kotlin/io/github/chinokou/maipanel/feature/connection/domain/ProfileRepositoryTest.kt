package io.github.chinokou.maipanel.feature.connection.domain

import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.ProfileSaveOutcome
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.InMemoryDraftStore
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 实例档案的领域入口（docs/ARCHITECTURE.md §6.1、§6.3、§8）。
 *
 * 保存经 `SessionController.saveProfile`：本机档案、连接凭证与当前项在会话互斥量中一起写入，结果按
 * `ProfileSaveOutcome` 分步表达。这里核对新建与更新、只改名称不重连、保存其他实例不影响当前连接、
 * 凭证写入失败与档案写入失败。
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
                assertEquals(
                    "credential-" + outcome.profile.id.value,
                    outcome.profile.credential.value,
                    "凭证引用由实例 id 推出",
                )
                assertFalse(outcome.credentialSaveFailed, "没有输入新令牌时不存在凭证写入失败")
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

                assertFalse(outcome.credentialSaveFailed, "本机凭证应写入成功")
                assertEquals(Secret.of(TOKEN), environment.tokenVault.read(outcome.profile.credential), "新令牌应写入 vault")
                assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "新令牌应进入内存缓存")
                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported),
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
                val existing: BackendProfile = environment.seedProfile(id = "existing")
                environment.tokenVault.write(ref = existing.credential, secret = Secret.of(TOKEN))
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
                assertEquals(existing.credential, outcome.profile.credential, "更新保留凭证引用")
                assertEquals(Secret.of(TOKEN), environment.tokenVault.read(existing.credential), "不填新值不动凭证")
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
                val existing: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(ref = existing.credential, secret = Secret.of(TOKEN))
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
                    SessionState.Ready(compatibility = CoreSupport.Supported),
                    environment.controller.state.value,
                    "编辑其他实例不改变会话状态",
                )
                assertNull(outcome.sessionState, "编辑其他实例不重新握手")
            } finally {
                environment.close()
            }
        }

    @Test
    fun saveReportsCredentialWriteFailure() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val repository = newRepository(environment)
                environment.tokenVault.writeFailure = IOException("vault 无法写入")

                val outcome: ProfileSaveOutcome =
                    repository.save(
                        profileId = null,
                        displayName = "家里的 MaiBot",
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                        connectionToken = Secret.of(TOKEN),
                    )

                assertTrue(outcome.credentialSaveFailed, "凭证写入失败应由结果表达")
                assertEquals(
                    outcome.profile,
                    environment.profileStore.profiles
                        .first()
                        .single(),
                    "档案已经写入，重试沿用同一组实例 id 与凭证引用",
                )
                assertNotNull(environment.credentialCache.currentSecret(), "内存缓存保留新令牌供重试保存")
            } finally {
                environment.close()
            }
        }

    @Test
    fun retryCredentialSaveWritesCachedToken() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val repository = newRepository(environment)
                environment.tokenVault.writeFailure = IOException("vault 无法写入")
                val outcome: ProfileSaveOutcome =
                    repository.save(
                        profileId = null,
                        displayName = "家里的 MaiBot",
                        endpoint = environment.endpointOf(environment.server),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                        connectionToken = Secret.of(TOKEN),
                    )
                assertTrue(outcome.credentialSaveFailed, "前置状态应为本机保存失败")
                environment.tokenVault.writeFailure = null
                val serverCalls: Int = environment.requests().size

                val result = repository.retryCredentialSave(outcome.profile.id)

                assertIs<io.github.chinokou.maipanel.core.common.result.ApiResult.Success<Unit>>(result, "重试应成功")
                assertEquals(Secret.of(TOKEN), environment.tokenVault.read(outcome.profile.credential), "重试应写入缓存中的令牌")
                assertEquals(serverCalls, environment.requests().size, "重试保存不发送服务器请求")
            } finally {
                environment.close()
            }
        }

    @Test
    fun hasStoredCredentialReflectsVault() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile()
                val repository = newRepository(environment)
                assertFalse(repository.hasStoredCredential(profile.id), "没有凭证时应为 false")

                environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))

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
            tokenVault = environment.tokenVault,
            draftStore = InMemoryDraftStore(),
            logger = environment.logger,
        )

    private companion object {
        private const val TOKEN: String = "token-1"
    }
}
