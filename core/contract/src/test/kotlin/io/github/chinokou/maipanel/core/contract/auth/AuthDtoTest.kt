package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import io.github.chinokou.maipanel.core.contract.error.ParsedError
import io.github.chinokou.maipanel.core.contract.error.parseErrorBody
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
    fun updateTokenSuccess() {
        val message: MessageResponseDto = decode("auth-update-success")

        assertEquals(true, message.success)
        assertEquals("Token 更新成功", message.message)
    }

    @Test
    fun updateTokenRejected() {
        val message: MessageResponseDto = decode("auth-update-rejected")

        assertEquals(false, message.success)
        assertEquals("Token 必须包含大写字母", message.message)
    }

    @Test
    fun updateTokenRequestWritesRawToken() {
        val request: UpdateTokenRequestDto = UpdateTokenRequestDto(newToken = Secret.of("Abcdefgh1!"))

        val json: String = ContractJson.encodeToString(request)

        assertTrue(json.contains(""""new_token":"Abcdefgh1!""""))
    }

    @Test
    fun regenerateToken() {
        val response: RegenerateTokenResponseDto = decode("auth-regenerate")

        assertEquals(true, response.success)
        assertEquals("Token 已重新生成", response.message)
        assertEquals(REGENERATED_TOKEN, response.token.reveal())
        assertEquals("Secret(***)", response.token.toString())
        assertFalse(response.toString().contains(REGENERATED_TOKEN))
    }

    @Test
    fun setupReset() {
        val message: MessageResponseDto = decode("setup-reset")

        assertEquals(true, message.success)
        assertEquals("配置状态已重置", message.message)
    }

    @Test
    fun setupResetFailed() {
        val message: MessageResponseDto = decode("setup-reset-failed")

        assertEquals(false, message.success)
        assertEquals("重置失败", message.message)
    }

    @Test
    fun resetSetupRequestWritesResetPassword() {
        val json: String = ContractJson.encodeToString(ResetSetupRequestDto(resetPassword = true))

        assertEquals("""{"reset_password":true}""", json)
    }

    @Test
    fun updateTokenTooShortBodyIsValidationError() {
        val parsed: ParsedError = parseErrorBody(Fixtures.read("auth", "auth-update-too-short"))

        assertNull(parsed.message)
        assertEquals(1, parsed.fieldErrors.size)
        assertEquals(listOf("body", "new_token"), parsed.fieldErrors.single().location)
        assertEquals("string_too_short", parsed.fieldErrors.single().type)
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
    fun wsTokenIssued() {
        val response: WsTokenDto =
            ContractJson.decodeFromString(
                """{"success":true,"token":"$WS_TOKEN","expires_in":60}""",
            )

        assertTrue(response.success)
        assertNull(response.message)
        assertEquals(WS_TOKEN, response.token?.reveal())
        assertEquals(60, response.expiresInSeconds)
        assertEquals("Secret(***)", response.token.toString(), "一次性 token 按凭证类型掩码")
        assertFalse(response.toString().contains(WS_TOKEN))
    }

    @Test
    fun wsTokenUnauthenticated() {
        val response: WsTokenDto =
            ContractJson.decodeFromString(
                """{"success":false,"message":"未登录","token":null,"expires_in":0}""",
            )

        assertFalse(response.success)
        assertEquals("未登录", response.message)
        assertNull(response.token)
        assertEquals(0, response.expiresInSeconds)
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

    private companion object {
        private const val REGENERATED_TOKEN: String =
            "3f9c1d7a52b84e60a1c9d3f70b26e85c4d18a7f902b6e3c5a01d8f47b29e63c0"

        private const val WS_TOKEN: String = "one-time-token-7c1a9e3b"
    }
}
