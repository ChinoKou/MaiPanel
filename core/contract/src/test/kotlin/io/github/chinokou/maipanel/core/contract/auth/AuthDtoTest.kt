package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `auth` 域 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class AuthDtoTest {
    @Test
    fun healthOk() {
        val health: HealthDto = decode("health-ok")

        assertEquals("healthy", health.status)
        assertEquals("MaiBot WebUI", health.service)
        assertTrue(health.isMaiBotWebUi())
    }

    @Test
    fun healthOtherService() {
        val health: HealthDto = decode("health-other-service")

        assertEquals("SomeOtherService", health.service)
        assertEquals(false, health.isMaiBotWebUi())
    }

    @Test
    fun versionCompatibility() {
        val compatibility: VersionCompatibilityDto = decode("version-compatibility")

        assertEquals("1.2.3", compatibility.mainProgramVersion)
        assertEquals("compatible", compatibility.status)
        assertEquals("1.2.3", compatibility.webuiVersion)
        assertEquals("1.2.3", compatibility.requiredWebuiVersion)
        assertNotNull(compatibility.coreVersion())
    }

    @Test
    fun authCheckAuthenticated() {
        val check: AuthCheckDto = decode("auth-check-authenticated")

        assertEquals(true, check.authenticated)
        assertEquals("temporary", check.tokenSource)
        assertEquals(true, check.requiresCustomToken)
        assertEquals(TokenSource.Temporary, check.tokenSourceKind())
        assertEquals(true, check.isCustomTokenRequired())
    }

    @Test
    fun authCheckAnonymous() {
        val check: AuthCheckDto = decode("auth-check-anonymous")

        assertEquals(false, check.authenticated)
        assertNull(check.tokenSource)
        assertNull(check.requiresCustomToken)
        assertEquals(false, check.isCustomTokenRequired())
    }

    @Test
    fun verifySuccess() {
        val verify: VerifyResponseDto = decode("auth-verify-success")

        assertEquals(true, verify.valid)
        assertEquals("Token 验证成功", verify.message)
        assertEquals(true, verify.isFirstSetup)
        assertEquals("temporary", verify.tokenSource)
        assertEquals(true, verify.requiresCustomToken)
        assertEquals(true, verify.isSetupRequired())
    }

    @Test
    fun verifyInvalid() {
        val verify: VerifyResponseDto = decode("auth-verify-invalid")

        assertEquals(false, verify.valid)
        assertEquals("Token 无效或已过期", verify.message)
        assertEquals(false, verify.isSetupRequired())
    }

    @Test
    fun verifyExtraFields() {
        val verify: VerifyResponseDto = decode("auth-verify-success-extra-fields")

        assertEquals(true, verify.valid)
        assertEquals("Token 验证成功", verify.message)
        assertEquals(true, verify.isFirstSetup)
        assertEquals("temporary", verify.tokenSource)
        assertEquals(true, verify.requiresCustomToken)
        assertEquals(true, verify.isSetupRequired())
    }

    @Test
    fun logout() {
        val message: MessageResponseDto = decode("auth-logout")

        assertEquals(true, message.success)
        assertEquals("已成功登出", message.message)
    }

    @Test
    fun setupStatusFirst() {
        val status: SetupStatusDto = decode("setup-status-first")

        assertEquals(true, status.isFirstSetup)
        assertEquals("temporary", status.tokenSource)
        assertEquals(true, status.requiresCustomToken)
        assertEquals("需要设置自定义 Token", status.message)
        assertEquals(true, status.isSetupRequired())
    }

    @Test
    fun setupStatusDone() {
        val status: SetupStatusDto = decode("setup-status-done")

        assertEquals(false, status.isFirstSetup)
        assertEquals("configured", status.tokenSource)
        assertEquals(false, status.requiresCustomToken)
        assertEquals("已完成配置", status.message)
        assertEquals(false, status.isSetupRequired())
    }

    @Test
    fun missingRequiredFieldFails() {
        val json: String = """{"token_source":"temporary","requires_custom_token":true}"""

        val failure: SerializationException =
            assertFailsWith<SerializationException> { ContractJson.decodeFromString<AuthCheckDto>(json) }

        assertTrue(failure.message.orEmpty().contains("authenticated"))
    }

    @Test
    fun verifyRequestKeepsRawToken() {
        val request: VerifyRequestDto = VerifyRequestDto(token = Secret.of("中文 abc!"))
        val json: String = ContractJson.encodeToString(request)

        assertTrue(json.contains("中文 abc!"))
        assertFalse(json.contains("%"))
    }

    @Test
    fun verifyRequestToStringMasksToken() {
        val request: VerifyRequestDto = VerifyRequestDto(token = Secret.of("中文 abc!"))

        assertTrue(request.toString().contains("***"))
        assertFalse(request.toString().contains("中文 abc!"))
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("auth", name))
}
