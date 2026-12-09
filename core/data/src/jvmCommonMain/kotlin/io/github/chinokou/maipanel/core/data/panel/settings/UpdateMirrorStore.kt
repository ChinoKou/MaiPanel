package io.github.chinokou.maipanel.core.data.panel.settings

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import androidx.room3.withWriteTransaction
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 默认内建 GitHub Release 检查与下载源目录（初始化建库、迁移与恢复默认共用）。 */
public object DefaultUpdateMirrors {
    public val BUILT_IN: List<UpdateMirror> =
        listOf(
            UpdateMirror(
                id = UpdateMirror.OFFICIAL_ID,
                name = "GitHub",
                urlPrefix = "",
                enabled = true,
                sortOrder = 0,
                builtIn = true,
            ),
            UpdateMirror(
                id = "ghfast-top",
                name = "ghfast.top",
                urlPrefix = "https://ghfast.top/",
                enabled = true,
                sortOrder = 1,
                builtIn = true,
            ),
            UpdateMirror(
                id = "gh-proxy-org",
                name = "gh-proxy.org",
                urlPrefix = "https://gh-proxy.org/",
                enabled = true,
                sortOrder = 2,
                builtIn = true,
            ),
            UpdateMirror(
                id = "gh-proxy-com",
                name = "gh-proxy.com",
                urlPrefix = "https://gh-proxy.com/",
                enabled = true,
                sortOrder = 3,
                builtIn = true,
            ),
            UpdateMirror(
                id = "hk-gh-proxy-org",
                name = "hk.gh-proxy.org",
                urlPrefix = "https://hk.gh-proxy.org/",
                enabled = true,
                sortOrder = 4,
                builtIn = true,
            ),
            UpdateMirror(
                id = "cdn-gh-proxy-org",
                name = "cdn.gh-proxy.org",
                urlPrefix = "https://cdn.gh-proxy.org/",
                enabled = true,
                sortOrder = 5,
                builtIn = true,
            ),
        )

    /** 在原生 SQLite 建库或迁移连接上写入内建镜像源（已存在主键时跳过）。 */
    internal fun seedInto(connection: SQLiteConnection) {
        BUILT_IN.forEach { mirror ->
            connection
                .prepare(
                    """
                    INSERT OR IGNORE INTO ${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS}
                        (id, name, url_prefix, enabled, sort_order, built_in)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.bindText(1, mirror.id)
                    stmt.bindText(2, mirror.name)
                    stmt.bindText(3, mirror.urlPrefix)
                    stmt.bindLong(4, if (mirror.enabled) 1L else 0L)
                    stmt.bindLong(5, mirror.sortOrder.toLong())
                    stmt.bindLong(6, if (mirror.builtIn) 1L else 0L)
                    stmt.step()
                }
        }
    }
}

/** `panel_settings_update_mirrors` 更新镜像源表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(tableName = DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS)
internal data class UpdateMirrorEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "url_prefix")
    val urlPrefix: String,
    @ColumnInfo(name = "enabled", defaultValue = "1")
    val enabled: Boolean = true,
    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "built_in", defaultValue = "0")
    val builtIn: Boolean = false,
) {
    fun toDomain(): UpdateMirror =
        UpdateMirror(
            id = id,
            name = name,
            urlPrefix = urlPrefix,
            enabled = enabled,
            sortOrder = sortOrder,
            builtIn = builtIn,
        )

    companion object {
        fun fromDomain(mirror: UpdateMirror): UpdateMirrorEntity =
            UpdateMirrorEntity(
                id = mirror.id,
                name = mirror.name,
                urlPrefix = mirror.urlPrefix,
                enabled = mirror.enabled,
                sortOrder = mirror.sortOrder,
                builtIn = mirror.builtIn,
            )
    }
}

@Dao
internal interface UpdateMirrorDao {
    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS} ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<UpdateMirrorEntity>>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS} ORDER BY sort_order ASC, id ASC")
    suspend fun listAll(): List<UpdateMirrorEntity>

    @Upsert
    suspend fun upsert(entity: UpdateMirrorEntity)

    @Upsert
    suspend fun upsertAll(entities: List<UpdateMirrorEntity>)

    @Query("UPDATE ${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS} SET enabled = :enabled WHERE id = :id")
    suspend fun updateEnabled(
        id: String,
        enabled: Boolean,
    )

    @Query("UPDATE ${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS} SET sort_order = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(
        id: String,
        sortOrder: Int,
    )

    @Query("DELETE FROM ${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS} WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM ${DatabaseTables.PANEL_SETTINGS_UPDATE_MIRRORS}")
    suspend fun deleteAll()
}

/** GitHub Release 更新镜像源的本机持久化仓储。 */
public interface UpdateMirrorStore {
    public val mirrors: Flow<List<UpdateMirror>>

    public suspend fun list(): List<UpdateMirror>

    public suspend fun upsert(mirror: UpdateMirror)

    public suspend fun setEnabled(
        id: String,
        enabled: Boolean,
    )

    public suspend fun delete(id: String)

    public suspend fun moveOrder(orderedIds: List<String>)

    public suspend fun resetToDefaults()
}

/** 基于 Room 3 的 [UpdateMirrorStore] 实现。 */
public class RoomUpdateMirrorStore(
    private val database: MaiPanelDatabase,
) : UpdateMirrorStore {
    private val dao: UpdateMirrorDao
        get() = database.room.updateMirrorDao()

    override val mirrors: Flow<List<UpdateMirror>> =
        dao.observeAll().map { entities -> entities.map(UpdateMirrorEntity::toDomain) }

    override suspend fun list(): List<UpdateMirror> = dao.listAll().map(UpdateMirrorEntity::toDomain)

    override suspend fun upsert(mirror: UpdateMirror) {
        val normalizedId: String = mirror.id.trim()
        val normalizedName: String = mirror.name.trim()
        val normalizedPrefix: String = mirror.urlPrefix.trim()
        require(normalizedId.isNotEmpty()) { "镜像源 id 不能为空" }
        require(normalizedName.isNotEmpty()) { "镜像源名称不能为空" }
        if (normalizedId == UpdateMirror.OFFICIAL_ID) {
            require(normalizedPrefix.isEmpty()) { "官方直连源的 urlPrefix 必须为空" }
        } else {
            require(normalizedPrefix.startsWith("https://", ignoreCase = true)) {
                "自定义镜像前缀必须以 https:// 开头：$normalizedPrefix"
            }
        }
        val finalPrefix: String =
            if (normalizedPrefix.isEmpty() || normalizedPrefix.endsWith("/")) {
                normalizedPrefix
            } else {
                "$normalizedPrefix/"
            }
        dao.upsert(
            UpdateMirrorEntity.fromDomain(
                mirror.copy(
                    id = normalizedId,
                    name = normalizedName,
                    urlPrefix = finalPrefix,
                ),
            ),
        )
    }

    override suspend fun setEnabled(
        id: String,
        enabled: Boolean,
    ) {
        dao.updateEnabled(id = id, enabled = enabled)
    }

    override suspend fun delete(id: String) {
        require(id != UpdateMirror.OFFICIAL_ID) { "不允许删除 GitHub 官方直连源" }
        dao.deleteById(id)
    }

    override suspend fun moveOrder(orderedIds: List<String>) {
        database.room.withWriteTransaction {
            orderedIds.forEachIndexed { index, id ->
                dao.updateSortOrder(id = id, sortOrder = index)
            }
        }
    }

    override suspend fun resetToDefaults() {
        database.room.withWriteTransaction {
            dao.deleteAll()
            dao.upsertAll(DefaultUpdateMirrors.BUILT_IN.map(UpdateMirrorEntity::fromDomain))
        }
    }
}
