package io.github.chinokou.maipanel.core.data.panel.connection

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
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
    fun bridgeProfileRoundTripsThroughRoomStore() {
        runBlocking {
            val dir = tempFolder.newFolder("bridge-profiles").toPath()
            val fpHex = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            val bridgeConfig =
                BridgeConfig(
                    networkName = "maipanel-0123456789abcdef0123456789abcdef",
                    networkSecret = Secret.of("secret-value-for-test"),
                    peers = listOf("wss://relay-a.example.invalid", "tcp://relay-b.example.invalid:11010"),
                    remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                    remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                    sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                    pinnedCertSha256 = fpHex,
                    deviceId = "dev-01",
                    keystoreAlias = "maipanel_bridge_b1",
                )
            val bridgeProfile =
                BackendProfile(
                    id = ProfileId("b1"),
                    displayName = "远程家机",
                    endpoint = ServerEndpoint(Scheme.Https, bridgeConfig.sniHost, bridgeConfig.remotePort, ""),
                    trustPolicy = TrustPolicy.PinnedCertificate(bridgeConfig.pinnedFingerprintBytes()),
                    cleartextAcknowledged = false,
                    accessToken = Secret.of("webui-token"),
                    autoLogin = true,
                    connectionType = ConnectionProfileType.Bridge,
                    bridgeConfig = bridgeConfig,
                )
            TestMaiPanelDatabase.create(dir).use { db ->
                val store = RoomProfileStore(db)
                store.upsert(bridgeProfile)
                store.setCurrent(bridgeProfile.id)
                assertEquals(bridgeProfile, store.currentProfile())
            }
            TestMaiPanelDatabase.create(dir).use { reopened ->
                val store = RoomProfileStore(reopened)
                val loaded = store.currentProfile()
                assertEquals(bridgeProfile, loaded)
                assertEquals("bridge://10.168.126.1:18443", loaded?.displayAddress())
            }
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
                assertFailsWith<IllegalArgumentException> {
                    store.setAutoLoginProfile(ProfileId("missing"))
                }
            }
        }
    }

    @Test
    fun setAutoLoginProfileEnforcesSingleAutoLoginAndAllowsClearing() {
        runBlocking {
            TestMaiPanelDatabase.inMemory().use { db ->
                val store = RoomProfileStore(db)
                val p1 =
                    BackendProfile(
                        id = ProfileId("p1"),
                        displayName = "One",
                        endpoint = ServerEndpoint(Scheme.Https, "one.local", 8001, ""),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = false,
                        accessToken = Secret.of("tok-1"),
                        autoLogin = true,
                    )
                val p2 =
                    BackendProfile(
                        id = ProfileId("p2"),
                        displayName = "Two",
                        endpoint = ServerEndpoint(Scheme.Https, "two.local", 8002, ""),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = false,
                        accessToken = Secret.of("tok-2"),
                        autoLogin = false,
                    )
                store.upsert(p1)
                store.upsert(p2)

                store.setAutoLoginProfile(p2.id)
                val afterSwitch = store.profiles.first().associateBy(BackendProfile::id)
                assertEquals(false, afterSwitch[p1.id]?.autoLogin)
                assertEquals(true, afterSwitch[p2.id]?.autoLogin)

                // upsert 启用 autoLogin 同样清除其他档案的 autoLogin
                store.upsert(p1.copy(autoLogin = true))
                val afterUpsert = store.profiles.first().associateBy(BackendProfile::id)
                assertEquals(true, afterUpsert[p1.id]?.autoLogin)
                assertEquals(false, afterUpsert[p2.id]?.autoLogin)

                store.setAutoLoginProfile(null)
                val afterClear = store.profiles.first().associateBy(BackendProfile::id)
                assertEquals(false, afterClear[p1.id]?.autoLogin)
                assertEquals(false, afterClear[p2.id]?.autoLogin)
            }
        }
    }

    @Test
    fun reorderProfilesPersistsCustomOrderAcrossReopen() {
        runBlocking {
            val dir = tempFolder.newFolder("reorder-profiles").toPath()
            val p1 =
                BackendProfile(
                    id = ProfileId("p1"),
                    displayName = "Alpha",
                    endpoint = ServerEndpoint(Scheme.Https, "a.local", 8001, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = false,
                    accessToken = Secret.of("tok-1"),
                )
            val p2 =
                BackendProfile(
                    id = ProfileId("p2"),
                    displayName = "Beta",
                    endpoint = ServerEndpoint(Scheme.Https, "b.local", 8002, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = false,
                    accessToken = Secret.of("tok-2"),
                )
            val p3 =
                BackendProfile(
                    id = ProfileId("p3"),
                    displayName = "Gamma",
                    endpoint = ServerEndpoint(Scheme.Https, "c.local", 8003, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = false,
                    accessToken = Secret.of("tok-3"),
                )

            TestMaiPanelDatabase.create(dir).use { db ->
                val store = RoomProfileStore(db)
                store.upsert(p1)
                store.upsert(p2)
                store.upsert(p3)
                assertEquals(listOf(p1.id, p2.id, p3.id), store.profiles.first().map(BackendProfile::id))

                store.reorderProfiles(listOf(p3.id, p1.id))
                assertEquals(listOf(p3.id, p1.id, p2.id), store.profiles.first().map(BackendProfile::id))
            }

            TestMaiPanelDatabase.create(dir).use { reopened ->
                val store = RoomProfileStore(reopened)
                assertEquals(listOf(p3.id, p1.id, p2.id), store.profiles.first().map(BackendProfile::id))
            }
        }
    }
}
