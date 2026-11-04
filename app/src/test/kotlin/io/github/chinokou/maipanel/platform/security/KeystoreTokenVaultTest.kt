package io.github.chinokou.maipanel.platform.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.SoftwareVaultKeyProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.security.UnrecoverableKeyException
import kotlin.test.assertFailsWith

/**
 * Keystore 加密的 vault（docs/ARCHITECTURE.md §9.1 第 2 条）。
 *
 * Robolectric 没有 AndroidKeyStore provider，密钥由 `core:testing` 的软件实现提供；文件位置取测试
 * 应用的私有目录，写入先写同目录的临时文件、`fsync` 后替换正式文件。
 */
@OptIn(ExperimentalCoroutinesApi::class) // StandardTestDispatcher 是协程库的实验 API，测试注入它以使用虚拟时间。
@RunWith(AndroidJUnit4::class)
class KeystoreTokenVaultTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun writeReadDeleteRoundTrip() =
        runTest {
            val provider: SoftwareVaultKeyProvider = SoftwareVaultKeyProvider()
            val vault: KeystoreTokenVault = newVault(provider = provider)
            val ref: CredentialRef = CredentialRef("profile-1")

            vault.write(ref = ref, secret = Secret.of("token-1"))
            assertEquals(Secret.of("token-1"), vault.read(ref = ref))

            vault.delete(ref = ref)
            assertNull(vault.read(ref = ref))
        }

    @Test
    fun multipleReferencesAreKeptSeparately() =
        runTest {
            val provider: SoftwareVaultKeyProvider = SoftwareVaultKeyProvider()
            val vault: KeystoreTokenVault = newVault(provider = provider)
            val first: CredentialRef = CredentialRef("profile-1")
            val second: CredentialRef = CredentialRef("profile-2")

            vault.write(ref = first, secret = Secret.of("token-1"))
            vault.write(ref = second, secret = Secret.of("token-2"))
            assertEquals(Secret.of("token-1"), vault.read(ref = first))
            assertEquals(Secret.of("token-2"), vault.read(ref = second))

            vault.delete(ref = first)
            assertNull(vault.read(ref = first))
            assertEquals(Secret.of("token-2"), vault.read(ref = second))
        }

    @Test
    fun invalidKeyClearsVaultAndReadReturnsNull() =
        runTest {
            val provider: SoftwareVaultKeyProvider = SoftwareVaultKeyProvider()
            val vault: KeystoreTokenVault = newVault(provider = provider)
            val ref: CredentialRef = CredentialRef("profile-1")
            vault.write(ref = ref, secret = Secret.of("token-1"))

            provider.failNext = UnrecoverableKeyException("密钥已失效")
            assertNull(vault.read(ref = ref))

            // 密钥恢复可用之后可以继续写入与读取（软件提供者不重建别名，见类 KDoc）。
            vault.write(ref = ref, secret = Secret.of("token-2"))
            assertEquals(Secret.of("token-2"), vault.read(ref = ref))
        }

    @Test
    fun failedWriteKeepsExistingVault() =
        runTest {
            val provider: SoftwareVaultKeyProvider = SoftwareVaultKeyProvider()
            val file: File = newVaultFile()
            val vault: KeystoreTokenVault = newVault(provider = provider, file = file)
            val ref: CredentialRef = CredentialRef("profile-1")
            vault.write(ref = ref, secret = Secret.of("token-1"))

            // 临时文件路径被目录占用时写入失败，正式文件保持原内容。
            val temporary = File(file.parentFile, "${file.name}.tmp")
            assertTrue("临时文件路径应可创建目录", temporary.mkdirs())
            assertFailsWith<IOException> { vault.write(ref = ref, secret = Secret.of("token-2")) }
            assertFalse("失败后应清理临时文件", temporary.exists())
            assertEquals(Secret.of("token-1"), vault.read(ref = ref))
        }

    @Test
    fun tamperedCiphertextClearsVaultAndReadReturnsNull() =
        runTest {
            val provider: SoftwareVaultKeyProvider = SoftwareVaultKeyProvider()
            val file: File = newVaultFile()
            val vault: KeystoreTokenVault = newVault(provider = provider, file = file)
            val ref: CredentialRef = CredentialRef("profile-1")
            vault.write(ref = ref, secret = Secret.of("token-1"))

            val tampered: ByteArray = file.readBytes()
            tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
            file.writeBytes(tampered)

            assertNull(vault.read(ref = ref))
            assertFalse("篡改后 vault 文件应被删除", file.exists())
        }

    @Test
    fun missingVaultReadsAsNull() =
        runTest {
            val vault: KeystoreTokenVault = newVault(provider = SoftwareVaultKeyProvider())
            assertNull(vault.read(ref = CredentialRef("profile-1")))
        }

    private fun TestScope.newVault(
        provider: SoftwareVaultKeyProvider,
        file: File = newVaultFile(),
    ): KeystoreTokenVault {
        val dispatchers =
            FakeAppDispatchers(
                io = StandardTestDispatcher(testScheduler),
                default = StandardTestDispatcher(testScheduler),
            )
        return KeystoreTokenVault(
            file = file,
            keyProvider = provider,
            dispatchers = dispatchers,
            logger = RecordingLogger(),
        )
    }

    private fun newVaultFile(): File = File(context.filesDir, "vault-test-${System.nanoTime()}.bin")
}
