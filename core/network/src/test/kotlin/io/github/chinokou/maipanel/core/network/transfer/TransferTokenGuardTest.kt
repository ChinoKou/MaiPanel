package io.github.chinokou.maipanel.core.network.transfer

import kotlin.test.Test
import kotlin.test.assertFailsWith

/** 原始请求的令牌路径守卫（docs/ARCHITECTURE.md §6.6 第 3 条）。 */
class TransferTokenGuardTest {
    @Test
    fun rejectsTokenPath() {
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "/api/files/transfers/token-1")
        }
    }

    @Test
    fun rejectsTokenPathUnderBasePath() {
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "/maibot/api/files/transfers/token-1")
        }
    }

    @Test
    fun rejectsEncodedSeparators() {
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "/api/files%2ftransfers/token-1")
        }
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "/api%2Ffiles/transfers/token-1")
        }
    }

    @Test
    fun rejectsDotSegments() {
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "/api/files/./transfers/token-1")
        }
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "/api/files/../files/transfers/token-1")
        }
    }

    @Test
    fun rejectsLeadingDoubleSlash() {
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "//api/files/transfers/token-1")
        }
    }

    @Test
    fun rejectsUpperCaseTokenPath() {
        assertFailsWith<IllegalArgumentException> {
            TransferTokenGuard.requireRawPathAllowed(finalPath = "/API/FILES/TRANSFERS/token-1")
        }
    }

    @Test
    fun allowsOtherRawPaths() {
        TransferTokenGuard.requireRawPathAllowed(finalPath = "/api/webui/health")
        TransferTokenGuard.requireRawPathAllowed(finalPath = "/maibot/api/webui/files")
        TransferTokenGuard.requireRawPathAllowed(finalPath = "/api/files/transfers")
    }
}
