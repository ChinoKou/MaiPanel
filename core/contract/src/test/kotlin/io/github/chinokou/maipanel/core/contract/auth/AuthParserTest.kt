package io.github.chinokou.maipanel.core.contract.auth

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [AuthParsers] 的归一用例；输入是直接构造的 DTO，不经 JSON。 */
class AuthParserTest {
    @Test
    fun tokenSourceValues() {
        assertEquals(TokenSource.Temporary, parseTokenSource("temporary"))
        assertEquals(TokenSource.Temporary, parseTokenSource("TEMPORARY"))
        assertEquals(TokenSource.Configured, parseTokenSource("configured"))
    }

    @Test
    fun unknownTokenSource() {
        assertEquals(TokenSource.Unknown, parseTokenSource("rotated"))
        assertEquals(TokenSource.Unknown, parseTokenSource(null))
    }

    @Test
    fun explicitFlagWins() {
        val check: AuthCheckDto =
            AuthCheckDto(authenticated = true, tokenSource = "temporary", requiresCustomToken = false)

        assertEquals(false, check.isCustomTokenRequired())
    }

    @Test
    fun flagFallsBackToSource() {
        val temporary: AuthCheckDto = AuthCheckDto(authenticated = true, tokenSource = "temporary")
        val configured: AuthCheckDto = AuthCheckDto(authenticated = true, tokenSource = "configured")
        val missing: AuthCheckDto = AuthCheckDto(authenticated = true, tokenSource = null)

        assertEquals(true, temporary.isCustomTokenRequired())
        assertEquals(false, configured.isCustomTokenRequired())
        assertEquals(false, missing.isCustomTokenRequired())
    }

    @Test
    fun verifySetupRequired() {
        val firstSetup: VerifyResponseDto =
            VerifyResponseDto(valid = true, isFirstSetup = true, requiresCustomToken = false)
        val customToken: VerifyResponseDto =
            VerifyResponseDto(valid = true, isFirstSetup = false, requiresCustomToken = true)

        assertEquals(true, firstSetup.isSetupRequired())
        assertEquals(true, customToken.isSetupRequired())
    }

    @Test
    fun statusSetupRequired() {
        val firstSetup: SetupStatusDto = SetupStatusDto(isFirstSetup = true, requiresCustomToken = false)
        val customToken: SetupStatusDto = SetupStatusDto(isFirstSetup = false, requiresCustomToken = true)

        assertEquals(true, firstSetup.isSetupRequired())
        assertEquals(true, customToken.isSetupRequired())
    }

    @Test
    fun authCheckHasNoSetupFlag() {
        val check: AuthCheckDto = AuthCheckDto(authenticated = true, tokenSource = "temporary")

        assertEquals(true, check.isCustomTokenRequired())
        assertTrue(
            AuthCheckDto::class.java.declaredMethods.none { method -> method.name == "isSetupRequired" },
            "auth/check 的响应没有首次配置状态，不应有 isSetupRequired",
        )
    }

    @Test
    fun healthIdentity() {
        assertTrue(HealthDto(service = "MaiBot WebUI").isMaiBotWebUi())
        assertEquals(false, HealthDto(service = "MaiBot WebUI ").isMaiBotWebUi())
        assertEquals(false, HealthDto(service = null).isMaiBotWebUi())
    }

    @Test
    fun coreVersionParsed() {
        val version =
            assertNotNull(VersionCompatibilityDto(mainProgramVersion = "1.2.3").coreVersion())

        assertEquals("1.2.3", version.toString())
    }

    @Test
    fun coreVersionInvalidReturnsNull() {
        assertNull(VersionCompatibilityDto(mainProgramVersion = "french toast").coreVersion())
    }
}
