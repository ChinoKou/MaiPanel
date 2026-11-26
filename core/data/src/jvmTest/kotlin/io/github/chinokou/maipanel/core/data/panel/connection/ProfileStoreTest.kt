package io.github.chinokou.maipanel.core.data.panel.connection

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ProfileStoreTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun upsertReadUpdateDeleteAndReopenPersistAcrossRestarts(): Unit =
        runBlocking {
            val dir = tempFolder.newFolder("profiles").toPath()
            val fingerprint = ByteArray(32) { index -> (index * 3).toByte() }
            val first =
                BackendProfile(
                    id = ProfileId("p1"),
                    displayName = "Alpha",
                    endpoint = ServerEndpoint(Scheme.Https, "alpha.local", 8001, "/mai"),
                    trustPolicy = TrustPolicy.PinnedCertificate(fingerprint),
                    cleartextAcknowledged = false,
                    accessToken = Secret.of("tok-alpha"),
                    autoLogin = true,
                )
            val second =
                BackendProfile(
                    id = ProfileId("p2"),
                    displayName = "Beta",
                    endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8002, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = true,
                    accessToken = null,
                    autoLogin = false,
                )

            TestMaiPanelDatabase.create(dir).use { db ->
                val store = RoomProfileStore(db)
                assertEquals(emptyList(), store.profiles.first())
                assertNull(store.currentProfileId.first())
                assertNull(store.currentProfile())

                store.upsert(first)
                store.upsert(second)
                store.setCurrent(first.id)
                assertEquals(listOf(first, second), store.profiles.first())
                assertEquals(first, store.currentProfile())

                val renamedFirst = first.copy(displayName = "Alpha Renamed")
                store.upsert(renamedFirst)
                assertEquals(listOf(renamedFirst, second), store.profiles.first())

                store.updateAccessToken(second.id, Secret.of("tok-beta"))
                assertEquals(
                    Secret.of("tok-beta"),
                    store.profiles
                        .first()
                        .last()
                        .accessToken,
                )
                store.updateAccessToken(second.id, null)
                assertNull(
                    store.profiles
                        .first()
                        .last()
                        .accessToken,
                )
            }

            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                val store = RoomProfileStore(reopenedDb)
                val profiles = store.profiles.first()
                assertEquals(2, profiles.size)
                assertEquals("Alpha Renamed", profiles[0].displayName)
                assertEquals(TrustPolicy.PinnedCertificate(fingerprint), profiles[0].trustPolicy)
                assertEquals(Secret.of("tok-alpha"), profiles[0].accessToken)
                assertEquals(ProfileId("p1"), store.currentProfileId.first())

                store.delete(ProfileId("p1"))
                assertEquals(listOf(second), store.profiles.first())
                assertNull(store.currentProfileId.first())
                assertNull(store.currentProfile())
            }
        }

    @Test
    fun setCurrentAndUpdateAccessTokenRejectUnknownProfile() {
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                val store = RoomProfileStore(db)
                assertFailsWith<IllegalArgumentException> {
                    store.setCurrent(ProfileId("missing"))
                }
                assertFailsWith<IllegalArgumentException> {
                    store.updateAccessToken(ProfileId("missing"), Secret.of("tok"))
                }
            }
        }
    }
}
