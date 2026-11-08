package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.dispositions.avatarEmojiDispositions
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 头像与表情域处置登记的完整性用例（docs/ARCHITECTURE.md §2 第 2、3 条）。 */
class AvatarEmojiDispositionTest {
    @Test
    fun twentyOneEndpointsRegisteredAsTyped() {
        assertEquals(21, avatarEmojiDispositions.size, "本单元共 21 个端点")
        assertTrue(avatarEmojiDispositions.all { entry -> entry.disposition is EndpointDisposition.Typed })
    }

    @Test
    fun noDuplicateRegistration() {
        val keys: List<Pair<EndpointMethod, String>> =
            avatarEmojiDispositions.map { entry -> entry.method to entry.pathTemplate }

        assertEquals(keys.size, keys.distinct().size, "每个端点只登记一次")
    }

    @Test
    fun everyEntryExistsInAvatarEmojiDomain() {
        val domainKeys: Set<Pair<EndpointMethod, String>> =
            Endpoints.all
                .filter { endpoint -> endpoint.domain == EndpointDomain.AvatarEmoji }
                .map { endpoint -> endpoint.method to endpoint.pathTemplate }
                .toSet()

        avatarEmojiDispositions.forEach { entry ->
            assertTrue(
                (entry.method to entry.pathTemplate) in domainKeys,
                "登记条目不在端点索引的 AvatarEmoji 域：${entry.method.name} ${entry.pathTemplate}",
            )
        }
    }

    @Test
    fun noEndpointLeftPendingInDomain() {
        val registered: Set<Pair<EndpointMethod, String>> =
            avatarEmojiDispositions.map { entry -> entry.method to entry.pathTemplate }.toSet()
        val pending: List<Pair<EndpointMethod, String>> =
            Endpoints.all
                .filter { endpoint -> endpoint.domain == EndpointDomain.AvatarEmoji }
                .map { endpoint -> endpoint.method to endpoint.pathTemplate }
                .filter { key -> key !in registered }

        assertTrue(pending.isEmpty(), "AvatarEmoji 域仍有未登记的端点：$pending")
    }
}
