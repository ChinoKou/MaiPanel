package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [FakeTokenVault] 的存取行为（docs/ARCHITECTURE.md §13 第 2 条）。 */
class FakeTokenVaultTest {
    @Test
    fun writeReadDelete() =
        runTest {
            val vault: FakeTokenVault = FakeTokenVault()
            val ref: CredentialRef = CredentialRef("instance-1")
            assertNull(vault.read(ref), "没有条目时应返回 null")

            val secret: Secret = Secret.of("test-token")
            vault.write(ref, secret)
            assertEquals(secret, vault.read(ref), "写入后的读取结果与写入值不一致")
            assertEquals(mapOf(ref to secret), vault.entries(), "条目表与写入内容不一致")

            vault.delete(ref)
            assertNull(vault.read(ref), "删除后的读取应为 null")
            assertTrue(vault.entries().isEmpty(), "删除后不应有条目")

            vault.delete(ref)
            assertTrue(vault.entries().isEmpty(), "删除不存在的条目不应改变条目表")
        }

    @Test
    fun deleteFailureKeepsEntry() =
        runTest {
            val vault: FakeTokenVault = FakeTokenVault()
            val ref: CredentialRef = CredentialRef("instance-1")
            val secret: Secret = Secret.of("test-token")
            vault.write(ref, secret)
            vault.deleteFailure = IOException("vault 无法写入")

            assertFailsWith<IOException> {
                vault.delete(ref)
            }
            assertEquals(mapOf(ref to secret), vault.entries(), "删除失败时条目应保持不变")

            vault.deleteFailure = null
            vault.delete(ref)
            assertTrue(vault.entries().isEmpty(), "故障注入关闭后删除应成功")
        }
}
