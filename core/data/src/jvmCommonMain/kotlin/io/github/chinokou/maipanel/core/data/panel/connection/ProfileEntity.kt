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
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import kotlinx.coroutines.flow.Flow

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

    @Query("DELETE FROM ${DatabaseTables.PANEL_CONNECTION_PROFILES} WHERE id = :id")
    suspend fun deleteById(id: String): Int
}
