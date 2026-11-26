package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** [InMemoryProfileStore] 与 SQLite 实现一致的行为（docs/ARCHITECTURE.md §13 第 2 条）。 */
class InMemoryProfileStoreTest {
    @Test
    fun upsertAndCurrent() =
        runTest {
            val store: InMemoryProfileStore = InMemoryProfileStore()
            val first: BackendProfile = profile(id = "first")
            val second: BackendProfile = profile(id = "second")

            store.upsert(first)
            store.upsert(second)
            assertEquals(listOf(first, second), store.profiles.first(), "档案应按写入顺序排列")

            store.setCurrent(second.id)
            assertEquals(second.id, store.currentProfileId.first(), "当前实例 id 与设置值不一致")
            assertEquals(second, store.currentProfile(), "当前实例档案与设置值不一致")

            store.updateAccessToken(second.id, Secret.of("tok-2"))
            assertEquals(Secret.of("tok-2"), store.currentProfile()?.accessToken, "更新访问令牌应写入档案")

            store.upsert(profile(id = "first", displayName = "新的名称"))
            assertEquals(listOf("新的名称", second.displayName), store.profiles.first().map { it.displayName }, "同一 id 应按 id 替换")

            store.delete(second.id)
            assertNull(store.currentProfileId.first(), "删除当前档案后不应保留当前实例")
            assertNull(store.currentProfile(), "删除当前档案后不应返回当前实例档案")

            assertFailsWith<IllegalArgumentException> {
                store.setCurrent(ProfileId("missing"))
            }
        }

    private fun profile(
        id: String,
        displayName: String = "实例 $id",
    ): BackendProfile =
        BackendProfile(
            id = ProfileId(id),
            displayName = displayName,
            endpoint = ServerEndpoint(Scheme.Https, "maibot.example", 8000, ""),
            trustPolicy = TrustPolicy.System,
            cleartextAcknowledged = false,
        )
}
