package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bot 账号域的 fixtures 解码与解析（契约快照 `system.md` 的 bot-accounts 一节）。 */
class SystemBotAccountDtoTest {
    @Test
    fun botAccountsDecodeAllFields() {
        val accounts: BotAccountsDto = decode("bot-accounts")

        assertTrue(accounts.success)
        assertEquals(2, accounts.data.size)
        val qq: BotAccountDto = accounts.data.first()
        assertEquals(1L, qq.id)
        assertEquals("qq", qq.platform)
        assertEquals("10001", qq.accountId)
        assertFalse(qq.disabled)
        assertEquals("2026-11-01T08:00:00", qq.firstSeenAt)
        assertEquals("2026-11-08T12:00:00", qq.lastSeenAt)
        assertNull(qq.disabledAt)
        assertEquals("ready", qq.lastSource)
        assertEquals("napcat", qq.lastAdapterId)
        assertEquals("sample_plugin", qq.lastPluginId)
        assertEquals("本地网关", qq.lastGatewayName)
        assertTrue(qq.online)
        assertEquals(LocalDateTime.parse("2026-11-01T08:00:00"), qq.firstSeenLocalDateTime())
        assertEquals(LocalDateTime.parse("2026-11-08T12:00:00"), qq.lastSeenLocalDateTime())
        assertNull(qq.disabledLocalDateTime())
    }

    @Test
    fun disabledAccountKeepsDisabledTime() {
        val account: BotAccountDto = decode<BotAccountsDto>("bot-accounts").data.last()

        assertTrue(account.disabled)
        assertNull(account.lastAdapterId)
        assertNull(account.lastPluginId)
        assertNull(account.lastGatewayName)
        assertEquals(LocalDateTime.parse("2026-11-07T20:05:00"), account.disabledLocalDateTime())
    }

    @Test
    fun missingFieldsUseDefaults() {
        val accounts: BotAccountsDto = ContractJson.decodeFromString("""{"data":[{"id":7}]}""")

        assertTrue(accounts.success, "success 缺省为 true")
        val account: BotAccountDto = accounts.data.single()
        assertEquals(7L, account.id)
        assertEquals("", account.platform)
        assertFalse(account.disabled)
        assertFalse(account.online)
        assertNull(account.firstSeenLocalDateTime())
        assertNull(account.lastSeenLocalDateTime())
        assertNull(account.disabledLocalDateTime())
    }

    @Test
    fun mutationKeepsUpdatedAccount() {
        val dto: BotAccountMutationDto =
            ContractJson.decodeFromString(
                """{"success":true,"data":{"id":2,"platform":"internal","disabled":false}}""",
            )

        assertTrue(dto.success)
        val account: BotAccountDto? = dto.data
        assertEquals(2L, account?.id)
        assertEquals(false, account?.disabled)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("system", name))
}
