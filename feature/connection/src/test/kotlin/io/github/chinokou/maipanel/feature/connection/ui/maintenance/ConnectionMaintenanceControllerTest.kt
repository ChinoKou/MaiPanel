package io.github.chinokou.maipanel.feature.connection.ui.maintenance

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.MaintenanceOutcome
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 服务器维护的稳定执行（docs/ARCHITECTURE.md §6.3、§9.2）。
 *
 * 结果按 `MaintenanceOutcome` 分步表达：本机保存失败与会话未就绪分别是两个布尔字段，目标已变化时
 * 不写服务器；重试本机保存与重新握手不重复发送令牌变更请求；配置向导完成只调用一次 setup/complete，
 * 并把来源实例记在维护状态里供外壳恢复编辑页。
 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class ConnectionMaintenanceControllerTest {
    @Test
    fun updateServerTokenReportsLocalSaveFailureAndRetryWritesOnlyLocally() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                environment.routeUpdateToken()
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
                environment.controller.connect()
                val maintenance = newController(environment)
                maintenance.onTargetChanged(profile.id.value)
                environment.tokenVault.writeFailure = IOException("vault 无法写入")
                val updatesBefore: Int = updates(environment)

                val outcome: MaintenanceOutcome<Unit> = maintenance.updateServerToken(profile.id, Secret.of(NEW_TOKEN))

                val completed: MaintenanceOutcome.Completed<Unit> =
                    assertIs<MaintenanceOutcome.Completed<Unit>>(outcome, "服务器已接受新令牌")
                assertTrue(completed.localSaveFailed, "本机写入失败应由结果表达")
                assertEquals(updatesBefore + 1, updates(environment), "只发送一次 auth/update")
                assertTrue(maintenance.state.value.pendingLocalSave, "界面保留重试入口")

                environment.tokenVault.writeFailure = null
                val retry: ApiResult<Unit> = maintenance.retryLocalSave()

                assertIs<ApiResult.Success<Unit>>(retry, "重试应成功")
                assertEquals(Secret.of(NEW_TOKEN), environment.tokenVault.read(profile.credential), "重试写入新令牌")
                assertFalse(maintenance.state.value.pendingLocalSave, "重试成功后清除待保存标记")
                assertEquals(updatesBefore + 1, updates(environment), "重试不重复发送服务器请求")
            } finally {
                environment.close()
            }
        }

    @Test
    fun updateServerTokenReportsReconnectFailureWithoutDuplicateWrites() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                environment.routeUpdateToken()
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
                environment.controller.connect()
                val maintenance = newController(environment)
                maintenance.onTargetChanged(profile.id.value)
                environment.server.on("GET", "/api/webui/health") { FakeResponse(status = 500) }
                val updatesBefore: Int = updates(environment)

                val outcome: MaintenanceOutcome<Unit> = maintenance.updateServerToken(profile.id, Secret.of(NEW_TOKEN))

                val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(outcome)
                assertFalse(completed.localSaveFailed, "本机写入成功")
                assertFalse(completed.sessionState is SessionState.Ready, "握手失败时结果保留真实会话状态")
                val feedback: MaintenanceFeedback.Succeeded = assertIs<MaintenanceFeedback.Succeeded>(maintenance.state.value.feedback)
                assertTrue(feedback.reconnectFailed, "界面据此提供重新连接")
                assertEquals(updatesBefore + 1, updates(environment), "失败不重复写服务器")

                maintenance.reconnect()

                assertEquals(updatesBefore + 1, updates(environment), "重新连接只做握手")
            } finally {
                environment.close()
            }
        }

    @Test
    fun resetSetupReachesSetupRequiredAndCompleteIsCalledOnce() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = FIRST_SETUP_READY_FOR_COMPLETE)
                environment.routeResetSetup()
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
                environment.controller.connect()
                val maintenance = newController(environment)
                maintenance.onTargetChanged(profile.id.value)

                val outcome: MaintenanceOutcome<Unit> = maintenance.resetSetupWizard(profile.id)

                val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(outcome)
                assertIs<SessionState.SetupRequired>(completed.sessionState, "重置后应进入首次配置")
                assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "reset 保留当前令牌")
                assertEquals(1, resets(environment), "只发送一次 setup/reset")

                environment.routeCompleteSetup()
                val result: ApiResult<Unit> = maintenance.completeSetupWizard()

                assertIs<ApiResult.Success<Unit>>(result, "向导完成应成功")
                assertEquals(1, completes(environment), "只调用一次 setup/complete")
                val state: ConnectionMaintenanceState = maintenance.state.value
                assertTrue(state.wizardCompleted, "记录向导已完成")
                assertEquals(profile.id.value, state.targetProfileId, "记录来源实例供外壳恢复编辑页")
                assertIs<MaintenanceFeedback.Succeeded>(state.feedback, "维护完成结果仍可见")

                maintenance.consumeWizardReturn()

                assertFalse(maintenance.state.value.wizardCompleted, "恢复编辑页后清除待恢复标记")
            } finally {
                environment.close()
            }
        }

    @Test
    fun changedTargetIsRejectedWithoutServerWrite() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                val current: BackendProfile = environment.seedProfile(id = "current")
                val other: BackendProfile = environment.seedProfile(id = "other", current = false)
                environment.tokenVault.write(ref = current.credential, secret = Secret.of(TOKEN))
                environment.controller.connect()
                val maintenance = newController(environment)
                maintenance.onTargetChanged(current.id.value)
                val updatesBefore: Int = updates(environment)

                val outcome: MaintenanceOutcome<Unit> = maintenance.updateServerToken(other.id, Secret.of(NEW_TOKEN))

                assertIs<MaintenanceOutcome.TargetChanged>(outcome, "目标已不是当前实例时不执行")
                assertEquals(updatesBefore, updates(environment), "目标变化不写服务器")
                assertIs<MaintenanceFeedback.TargetChanged>(maintenance.state.value.feedback, "界面提示目标已变化")
            } finally {
                environment.close()
            }
        }

    @Test
    fun regenerateExposesIssuedTokenOnce() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                environment.routeRegenerateToken()
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
                environment.controller.connect()
                val maintenance = newController(environment)
                maintenance.onTargetChanged(profile.id.value)

                val outcome: MaintenanceOutcome<Secret> = maintenance.regenerateServerToken(profile.id)

                val completed: MaintenanceOutcome.Completed<Secret> = assertIs<MaintenanceOutcome.Completed<Secret>>(outcome)
                assertEquals(Secret.of(ISSUED_TOKEN), completed.value, "新令牌由结果交出")
                assertNotNull(maintenance.issuedToken.value, "安全展示层读取同一个值")
                assertEquals(Secret.of(ISSUED_TOKEN), environment.tokenVault.read(profile.credential), "新令牌已写入 vault")

                maintenance.acknowledgeIssuedToken()

                assertNull(maintenance.issuedToken.value, "确认后清理待展示令牌")
            } finally {
                environment.close()
            }
        }

    private fun TestScope.newController(environment: TestSessionEnvironment): ConnectionMaintenanceController =
        ConnectionMaintenanceController(
            sessionController = environment.controller,
            profileStore = environment.profileStore,
            scope = this,
            logger = environment.logger,
        )

    private fun updates(environment: TestSessionEnvironment): Int =
        environment.requests().count { request -> request.url.encodedPath.startsWith("/api/webui/auth/update") }

    private fun resets(environment: TestSessionEnvironment): Int =
        environment.requests().count { request -> request.url.encodedPath.startsWith("/api/webui/setup/reset") }

    private fun completes(environment: TestSessionEnvironment): Int =
        environment.requests().count { request -> request.url.encodedPath.startsWith("/api/webui/setup/complete") }

    private companion object {
        private const val TOKEN: String = "token-1"
        private const val NEW_TOKEN: String = "token-2"
        private const val ISSUED_TOKEN: String = "3f9c1d7a52b84e60a1c9d3f70b26e85c4d18a7f902b6e3c5a01d8f47b29e63c0"

        /** 首次配置尚未完成、但已使用自定义令牌的服务端状态：此时可以完成首次配置。 */
        private const val FIRST_SETUP_READY_FOR_COMPLETE: String =
            """{"is_first_setup": true, "token_source": "configured", "requires_custom_token": false, "message": "已完成令牌设置"}"""
    }
}
