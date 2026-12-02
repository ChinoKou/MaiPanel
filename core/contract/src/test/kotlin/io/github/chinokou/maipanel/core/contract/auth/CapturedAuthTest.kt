package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CapturedAuthTest {
    @Test
    fun healthAndVersionCompatibilityDecodeRealResponses() {
        val health = ContractJson.decodeFromString<HealthDto>(Fixtures.read("auth", "health-real"))
        assertTrue(!health.status.isNullOrBlank(), "健康探针应返回非空状态")

        val version =
            ContractJson.decodeFromString<VersionCompatibilityDto>(
                Fixtures.read("auth", "version-compatibility-real"),
            )
        assertTrue(version.mainProgramVersion.isNotBlank(), "主程序版本不能为空")
    }

    @Test
    fun authCheckAndSetupStatusDecodeRealResponses() {
        val authCheck = ContractJson.decodeFromString<AuthCheckDto>(Fixtures.read("auth", "auth-check-real"))
        assertTrue(authCheck.authenticated, "登录后鉴权探测应为已认证")

        val setup = ContractJson.decodeFromString<SetupStatusDto>(Fixtures.read("auth", "setup-status-real"))
        assertFalse(setup.isFirstSetup, "活体场景完成后首次配置状态应为 false")
    }
}
