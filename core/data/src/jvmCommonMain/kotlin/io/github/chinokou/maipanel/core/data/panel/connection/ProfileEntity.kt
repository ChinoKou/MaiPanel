package io.github.chinokou.maipanel.core.data.panel.connection

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelFlags
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException

/** `panel_connection_profiles` 表实体定义（docs/ARCHITECTURE.md §8）。 */
@Entity(
    tableName = DatabaseTables.PANEL_CONNECTION_PROFILES,
    indices = [
        Index(
            value = ["sort_order", "created_at_ms"],
            name = "idx_panel_connection_profiles_sort",
        ),
    ],
)
internal data class ProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "scheme")
    val scheme: String,
    @ColumnInfo(name = "host")
    val host: String,
    @ColumnInfo(name = "port")
    val port: Int,
    @ColumnInfo(name = "base_path", defaultValue = "''")
    val basePath: String,
    @ColumnInfo(name = "trust_policy")
    val trustPolicy: String,
    @ColumnInfo(name = "pinned_cert_sha256", typeAffinity = ColumnInfo.BLOB)
    val pinnedCertSha256: ByteArray?,
    @ColumnInfo(name = "cleartext_acknowledged", defaultValue = "0")
    val cleartextAcknowledged: Boolean,
    @ColumnInfo(name = "auto_login", defaultValue = "0")
    val autoLogin: Boolean,
    @ColumnInfo(name = "access_token")
    val accessToken: String?,
    @ColumnInfo(name = "connection_type", defaultValue = "'Direct'")
    val connectionType: String = ConnectionProfileType.Direct.name,
    @ColumnInfo(name = "bridge_network_name")
    val bridgeNetworkName: String? = null,
    @ColumnInfo(name = "bridge_network_secret")
    val bridgeNetworkSecret: String? = null,
    @ColumnInfo(name = "bridge_peers_json", defaultValue = "'[]'")
    val bridgePeers: List<String> = emptyList(),
    @ColumnInfo(name = "bridge_remote_host")
    val bridgeRemoteHost: String? = null,
    @ColumnInfo(name = "bridge_remote_port")
    val bridgeRemotePort: Int? = null,
    @ColumnInfo(name = "bridge_sni_host")
    val bridgeSniHost: String? = null,
    @ColumnInfo(name = "bridge_pinned_cert_sha256")
    val bridgePinnedCertSha256: String? = null,
    @ColumnInfo(name = "bridge_device_id")
    val bridgeDeviceId: String? = null,
    @ColumnInfo(name = "bridge_keystore_alias")
    val bridgeKeystoreAlias: String? = null,
    @ColumnInfo(name = "bridge_tunnel_flags_json")
    val bridgeTunnelFlagsJson: String? = null,
    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Long,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMillis: Long,
) {
    fun toDomain(): BackendProfile {
        val resolvedPolicy: TrustPolicy =
            when (trustPolicy) {
                TRUST_POLICY_SYSTEM -> TrustPolicy.System
                TRUST_POLICY_PINNED -> TrustPolicy.PinnedCertificate(checkNotNull(pinnedCertSha256) { "固定证书策略缺少指纹字节" })
                else -> error("未知证书信任策略：$trustPolicy")
            }
        val type: ConnectionProfileType =
            ConnectionProfileType.entries.firstOrNull { entry -> entry.name == connectionType }
                ?: error("未知连接类型：$connectionType")
        val bridge: BridgeConfig? =
            if (type == ConnectionProfileType.Bridge) {
                val decodedFlags: BridgeTunnelFlags =
                    bridgeTunnelFlagsJson
                        ?.takeIf(String::isNotBlank)
                        ?.let { raw ->
                            try {
                                LocalJson.decodeFromString(BridgeTunnelFlags.serializer(), raw)
                            } catch (_: SerializationException) {
                                BridgeTunnelFlags.DEFAULT
                            } catch (_: IllegalArgumentException) {
                                BridgeTunnelFlags.DEFAULT
                            }
                        }
                        ?: BridgeTunnelFlags.DEFAULT
                BridgeConfig(
                    networkName = checkNotNull(bridgeNetworkName) { "远程接入桥缺少网络标识" },
                    networkSecret = Secret.of(checkNotNull(bridgeNetworkSecret) { "远程接入桥缺少网络密钥" }),
                    peers = bridgePeers,
                    remoteOverlayHost = checkNotNull(bridgeRemoteHost) { "远程接入桥缺少远端地址" },
                    remotePort = checkNotNull(bridgeRemotePort) { "远程接入桥缺少远端端口" },
                    sniHost = checkNotNull(bridgeSniHost) { "远程接入桥缺少主机名" },
                    pinnedCertSha256 = checkNotNull(bridgePinnedCertSha256) { "远程接入桥缺少证书指纹" },
                    deviceId = checkNotNull(bridgeDeviceId) { "远程接入桥缺少设备标识" },
                    keystoreAlias = checkNotNull(bridgeKeystoreAlias) { "远程接入桥缺少密钥别名" },
                    tunnelFlags = decodedFlags,
                )
            } else {
                null
            }
        return BackendProfile(
            id = ProfileId(id),
            displayName = displayName,
            endpoint =
                ServerEndpoint(
                    scheme = Scheme.valueOf(scheme),
                    host = host,
                    port = port,
                    basePath = basePath,
                ),
            trustPolicy = resolvedPolicy,
            cleartextAcknowledged = cleartextAcknowledged,
            accessToken = accessToken?.takeIf(String::isNotEmpty)?.let(Secret::of),
            autoLogin = autoLogin,
            connectionType = type,
            bridgeConfig = bridge,
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ProfileEntity) return false
        return id == other.id &&
            displayName == other.displayName &&
            scheme == other.scheme &&
            host == other.host &&
            port == other.port &&
            basePath == other.basePath &&
            trustPolicy == other.trustPolicy &&
            pinnedCertSha256.contentEquals(other.pinnedCertSha256) &&
            cleartextAcknowledged == other.cleartextAcknowledged &&
            autoLogin == other.autoLogin &&
            accessToken == other.accessToken &&
            connectionType == other.connectionType &&
            bridgeNetworkName == other.bridgeNetworkName &&
            bridgeNetworkSecret == other.bridgeNetworkSecret &&
            bridgePeers == other.bridgePeers &&
            bridgeRemoteHost == other.bridgeRemoteHost &&
            bridgeRemotePort == other.bridgeRemotePort &&
            bridgeSniHost == other.bridgeSniHost &&
            bridgePinnedCertSha256 == other.bridgePinnedCertSha256 &&
            bridgeDeviceId == other.bridgeDeviceId &&
            bridgeKeystoreAlias == other.bridgeKeystoreAlias &&
            bridgeTunnelFlagsJson == other.bridgeTunnelFlagsJson &&
            sortOrder == other.sortOrder &&
            createdAtMillis == other.createdAtMillis &&
            updatedAtMillis == other.updatedAtMillis
    }

    override fun hashCode(): Int {
        var result: Int = id.hashCode()
        result = 31 * result + displayName.hashCode()
        result = 31 * result + scheme.hashCode()
        result = 31 * result + host.hashCode()
        result = 31 * result + port
        result = 31 * result + basePath.hashCode()
        result = 31 * result + trustPolicy.hashCode()
        result = 31 * result + (pinnedCertSha256?.contentHashCode() ?: 0)
        result = 31 * result + cleartextAcknowledged.hashCode()
        result = 31 * result + autoLogin.hashCode()
        result = 31 * result + (accessToken?.hashCode() ?: 0)
        result = 31 * result + connectionType.hashCode()
        result = 31 * result + (bridgeNetworkName?.hashCode() ?: 0)
        result = 31 * result + (bridgeNetworkSecret?.hashCode() ?: 0)
        result = 31 * result + bridgePeers.hashCode()
        result = 31 * result + (bridgeRemoteHost?.hashCode() ?: 0)
        result = 31 * result + (bridgeRemotePort ?: 0)
        result = 31 * result + (bridgeSniHost?.hashCode() ?: 0)
        result = 31 * result + (bridgePinnedCertSha256?.hashCode() ?: 0)
        result = 31 * result + (bridgeDeviceId?.hashCode() ?: 0)
        result = 31 * result + (bridgeKeystoreAlias?.hashCode() ?: 0)
        result = 31 * result + (bridgeTunnelFlagsJson?.hashCode() ?: 0)
        result = 31 * result + sortOrder.hashCode()
        result = 31 * result + createdAtMillis.hashCode()
        result = 31 * result + updatedAtMillis.hashCode()
        return result
    }

    companion object {
        const val TRUST_POLICY_SYSTEM: String = "System"
        const val TRUST_POLICY_PINNED: String = "PinnedCertificate"
    }
}

@Dao
internal interface ProfileDao {
    @Query("SELECT * FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES} ORDER BY sort_order ASC, created_at_ms ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT id FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES}")
    fun observeAllIds(): Flow<List<String>>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES} WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): ProfileEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES} WHERE id = :id)")
    suspend fun exists(id: String): Boolean

    @Query("SELECT COALESCE(MAX(sort_order) + 1, 0) FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES}")
    suspend fun nextSortOrder(): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ProfileEntity)

    @Query(
        """
        UPDATE ${DatabaseTables.PANEL_CONNECTION_PROFILES}
        SET display_name = :displayName,
            scheme = :scheme,
            host = :host,
            port = :port,
            base_path = :basePath,
            trust_policy = :trustPolicy,
            pinned_cert_sha256 = :pinnedCertSha256,
            cleartext_acknowledged = :cleartextAcknowledged,
            auto_login = :autoLogin,
            access_token = :accessToken,
            connection_type = :connectionType,
            bridge_network_name = :bridgeNetworkName,
            bridge_network_secret = :bridgeNetworkSecret,
            bridge_peers_json = :bridgePeers,
            bridge_remote_host = :bridgeRemoteHost,
            bridge_remote_port = :bridgeRemotePort,
            bridge_sni_host = :bridgeSniHost,
            bridge_pinned_cert_sha256 = :bridgePinnedCertSha256,
            bridge_device_id = :bridgeDeviceId,
            bridge_keystore_alias = :bridgeKeystoreAlias,
            bridge_tunnel_flags_json = :bridgeTunnelFlagsJson,
            updated_at_ms = :updatedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateFields(
        id: String,
        displayName: String,
        scheme: String,
        host: String,
        port: Int,
        basePath: String,
        trustPolicy: String,
        pinnedCertSha256: ByteArray?,
        cleartextAcknowledged: Boolean,
        autoLogin: Boolean,
        accessToken: String?,
        connectionType: String,
        bridgeNetworkName: String?,
        bridgeNetworkSecret: String?,
        bridgePeers: List<String>,
        bridgeRemoteHost: String?,
        bridgeRemotePort: Int?,
        bridgeSniHost: String?,
        bridgePinnedCertSha256: String?,
        bridgeDeviceId: String?,
        bridgeKeystoreAlias: String?,
        bridgeTunnelFlagsJson: String?,
        updatedAtMillis: Long,
    ): Int

    @Query(
        """
        UPDATE ${DatabaseTables.PANEL_CONNECTION_PROFILES}
        SET access_token = :accessToken, updated_at_ms = :updatedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateAccessToken(
        id: String,
        accessToken: String?,
        updatedAtMillis: Long,
    ): Int

    @Query(
        """
        UPDATE ${DatabaseTables.PANEL_CONNECTION_PROFILES}
        SET auto_login = 0, updated_at_ms = :updatedAtMillis
        WHERE auto_login = 1
        """,
    )
    suspend fun clearAllAutoLogin(updatedAtMillis: Long): Int

    @Query(
        """
        UPDATE ${DatabaseTables.PANEL_CONNECTION_PROFILES}
        SET auto_login = 1, updated_at_ms = :updatedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun markAutoLogin(
        id: String,
        updatedAtMillis: Long,
    ): Int

    @Query("SELECT id FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES} ORDER BY sort_order ASC, created_at_ms ASC")
    suspend fun findAllIdsOrdered(): List<String>

    @Query(
        """
        UPDATE ${DatabaseTables.PANEL_CONNECTION_PROFILES}
        SET sort_order = :sortOrder, updated_at_ms = :updatedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateSortOrder(
        id: String,
        sortOrder: Long,
        updatedAtMillis: Long,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES} WHERE id = :id")
    suspend fun deleteById(id: String): Int
}
