package io.github.chinokou.maipanel.core.data.panel.connection

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.panel.settings.PanelSettingsDao
import io.github.chinokou.maipanel.core.data.panel.settings.PanelSettingsEntity
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelFlags
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 基于 Room 3 的实例档案持久化实现（docs/ARCHITECTURE.md §8）。 */
public class RoomProfileStore(
    private val database: MaiPanelDatabase,
    private val clock: Clock = SystemClock,
) : ProfileStore {
    private val profileDao: ProfileDao
        get() = database.room.profileDao()

    private val settingsDao: PanelSettingsDao
        get() = database.room.panelSettingsDao()

    override val profiles: Flow<List<BackendProfile>> =
        profileDao
            .observeAll()
            .map { rows -> rows.map(ProfileEntity::toDomain) }
            .distinctUntilChanged()

    override val currentProfileId: Flow<ProfileId?> =
        settingsDao
            .observeCurrentProfileId()
            .map { id -> id?.let(::ProfileId) }
            .distinctUntilChanged()

    override suspend fun currentProfile(): BackendProfile? =
        database.room.withReadTransaction {
            val currentId: String = settingsDao.getCurrentProfileId() ?: return@withReadTransaction null
            profileDao.findById(currentId)?.toDomain()
        }

    override suspend fun upsert(profile: BackendProfile) {
        val nowMillis: Long = clock.now().toEpochMilli()
        val (trustPolicyName: String, pinnedSha256: ByteArray?) =
            when (val policy: TrustPolicy = profile.trustPolicy) {
                TrustPolicy.System -> ProfileEntity.TRUST_POLICY_SYSTEM to null
                is TrustPolicy.PinnedCertificate -> ProfileEntity.TRUST_POLICY_PINNED to policy.sha256
            }
        val bridge: BridgeConfig? = profile.bridgeConfig
        val bridgeTunnelFlagsJson: String? =
            bridge?.let { cfg -> LocalJson.encodeToString(BridgeTunnelFlags.serializer(), cfg.tunnelFlags) }
        database.room.withWriteTransaction {
            if (profile.autoLogin) {
                profileDao.clearAllAutoLogin(updatedAtMillis = nowMillis)
            }
            val updated: Int =
                profileDao.updateFields(
                    id = profile.id.value,
                    displayName = profile.displayName,
                    scheme = profile.endpoint.scheme.name,
                    host = profile.endpoint.host,
                    port = profile.endpoint.port,
                    basePath = profile.endpoint.basePath,
                    trustPolicy = trustPolicyName,
                    pinnedCertSha256 = pinnedSha256,
                    cleartextAcknowledged = profile.cleartextAcknowledged,
                    autoLogin = profile.autoLogin,
                    accessToken = profile.accessToken?.reveal(),
                    connectionType = profile.connectionType.name,
                    bridgeNetworkName = bridge?.networkName,
                    bridgeNetworkSecret = bridge?.networkSecret?.reveal(),
                    bridgePeers = bridge?.peers.orEmpty(),
                    bridgeRemoteHost = bridge?.remoteOverlayHost,
                    bridgeRemotePort = bridge?.remotePort,
                    bridgeSniHost = bridge?.sniHost,
                    bridgePinnedCertSha256 = bridge?.pinnedCertSha256,
                    bridgeDeviceId = bridge?.deviceId,
                    bridgeKeystoreAlias = bridge?.keystoreAlias,
                    bridgeTunnelFlagsJson = bridgeTunnelFlagsJson,
                    updatedAtMillis = nowMillis,
                )
            if (updated == 0) {
                val nextOrder: Long = profileDao.nextSortOrder()
                profileDao.insert(
                    ProfileEntity(
                        id = profile.id.value,
                        displayName = profile.displayName,
                        scheme = profile.endpoint.scheme.name,
                        host = profile.endpoint.host,
                        port = profile.endpoint.port,
                        basePath = profile.endpoint.basePath,
                        trustPolicy = trustPolicyName,
                        pinnedCertSha256 = pinnedSha256,
                        cleartextAcknowledged = profile.cleartextAcknowledged,
                        autoLogin = profile.autoLogin,
                        accessToken = profile.accessToken?.reveal(),
                        connectionType = profile.connectionType.name,
                        bridgeNetworkName = bridge?.networkName,
                        bridgeNetworkSecret = bridge?.networkSecret?.reveal(),
                        bridgePeers = bridge?.peers.orEmpty(),
                        bridgeRemoteHost = bridge?.remoteOverlayHost,
                        bridgeRemotePort = bridge?.remotePort,
                        bridgeSniHost = bridge?.sniHost,
                        bridgePinnedCertSha256 = bridge?.pinnedCertSha256,
                        bridgeDeviceId = bridge?.deviceId,
                        bridgeKeystoreAlias = bridge?.keystoreAlias,
                        bridgeTunnelFlagsJson = bridgeTunnelFlagsJson,
                        sortOrder = nextOrder,
                        createdAtMillis = nowMillis,
                        updatedAtMillis = nowMillis,
                    ),
                )
            }
        }
    }

    override suspend fun updateAccessToken(
        id: ProfileId,
        accessToken: Secret?,
    ) {
        val nowMillis: Long = clock.now().toEpochMilli()
        database.room.withWriteTransaction {
            val updated: Int =
                profileDao.updateAccessToken(
                    id = id.value,
                    accessToken = accessToken?.reveal(),
                    updatedAtMillis = nowMillis,
                )
            require(updated > 0) { "要更新令牌的实例不存在：${id.value}" }
        }
    }

    override suspend fun delete(id: ProfileId) {
        database.room.withWriteTransaction {
            profileDao.deleteById(id.value)
        }
    }

    override suspend fun setCurrent(id: ProfileId?) {
        database.room.withWriteTransaction {
            if (id != null) {
                require(profileDao.exists(id.value)) { "当前实例必须存在于档案列表：${id.value}" }
            }
            if (settingsDao.getGeneral() == null) {
                settingsDao.insertGeneralIfMissing(PanelSettingsEntity())
            }
            settingsDao.updateCurrentProfileId(id?.value)
        }
    }

    override suspend fun setAutoLoginProfile(id: ProfileId?) {
        val nowMillis: Long = clock.now().toEpochMilli()
        database.room.withWriteTransaction {
            if (id != null) {
                require(profileDao.exists(id.value)) { "自动登录实例必须存在于档案列表：${id.value}" }
            }
            profileDao.clearAllAutoLogin(updatedAtMillis = nowMillis)
            if (id != null) {
                val updated: Int = profileDao.markAutoLogin(id = id.value, updatedAtMillis = nowMillis)
                require(updated > 0) { "自动登录实例必须存在于档案列表：${id.value}" }
            }
        }
    }

    override suspend fun reorderProfiles(orderedIds: List<ProfileId>) {
        val nowMillis: Long = clock.now().toEpochMilli()
        database.room.withWriteTransaction {
            val existingIds: List<String> = profileDao.findAllIdsOrdered()
            val existingSet: Set<String> = existingIds.toSet()
            val requestedValid: List<String> =
                orderedIds
                    .map(ProfileId::value)
                    .distinct()
                    .filter { id -> id in existingSet }
            val requestedSet: Set<String> = requestedValid.toSet()
            val finalOrder: List<String> = requestedValid + existingIds.filterNot { id -> id in requestedSet }
            finalOrder.forEachIndexed { index, id ->
                profileDao.updateSortOrder(
                    id = id,
                    sortOrder = index.toLong(),
                    updatedAtMillis = nowMillis,
                )
            }
        }
    }
}
