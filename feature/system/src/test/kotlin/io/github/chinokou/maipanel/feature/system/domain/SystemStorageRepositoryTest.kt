package io.github.chinokou.maipanel.feature.system.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 服务端存储仓库的映射与失败分支。 */
class SystemStorageRepositoryTest {
    @Test
    fun storageMapsDirectoriesAndDatabase() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/system/local-cache") {
                    FakeResponse(body = Fixtures.read("system", "local-cache"))
                }
                val repository = SystemStorageRepository(sessionController = environment.controller)

                val result: ApiResult<ServerStorage> = repository.storage()

                val storage: ServerStorage = requireSuccess(result)
                assertEquals(3, storage.directories.size)
                assertEquals("images", storage.directories.first().key)
                assertEquals(12L, storage.directories.first().fileCount)
                assertEquals(49152L, storage.database.databaseFreePageBytes)
                assertEquals(3, storage.database.files.size)
                assertEquals(
                    false,
                    storage.database.files
                        .last()
                        .exists,
                )
                assertEquals(22093923L, storage.totalBytes)
            } finally {
                environment.close()
            }
        }

    @Test
    fun serverFailureIsReturned() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/system/local-cache") {
                    FakeResponse(status = 500, body = """{"detail": "获取本地缓存统计失败: 目录不可读"}""")
                }
                val repository = SystemStorageRepository(sessionController = environment.controller)

                val result: ApiResult<ServerStorage> = repository.storage()

                assertTrue(result is ApiResult.Failure, "500 应返回失败：$result")
            } finally {
                environment.close()
            }
        }

    private suspend fun connectedEnvironment(): TestSessionEnvironment {
        val environment = TestSessionEnvironment()
        environment.routeHandshake()
        val profile = environment.seedProfile()
        environment.tokenVault.write(ref = profile.credential, secret = Secret.of("token-1"))
        environment.controller.connect()
        return environment
    }

    private fun requireSuccess(result: ApiResult<ServerStorage>): ServerStorage =
        when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> error("请求应成功：${result.error}")
        }
}
