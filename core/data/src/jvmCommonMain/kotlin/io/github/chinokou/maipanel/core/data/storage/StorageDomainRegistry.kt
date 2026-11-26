package io.github.chinokou.maipanel.core.data.storage

import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId

/**
 * 统一本机存储域注册表（docs/ARCHITECTURE.md §8）。
 *
 * 管理所有已注册的结构化存储域，共享同一 [MaiPanelDatabase] 提供整库占用统计、空间整理（`VACUUM`）
 * 以及按作用域的多维筛选浏览、条件批量删除、保留策略应用、结构化导出与清空能力。
 */
public class StorageDomainRegistry(
    private val databaseSizeProvider: () -> Long,
    private val vacuumAction: suspend () -> Unit,
    private val handlers: Set<StorageDomainHandler>,
) {
    public constructor(
        database: MaiPanelDatabase,
        handlers: Set<@JvmSuppressWildcards StorageDomainHandler>,
    ) : this(
        databaseSizeProvider = database::databaseSizeBytes,
        vacuumAction = database::vacuum,
        handlers = handlers,
    )

    private val handlersById: Map<String, StorageDomainHandler> by lazy {
        handlers.associateBy { handler -> handler.domainId }
    }

    /** 返回单库文件及其伴生日志的总占用字节数。 */
    public fun databaseSizeBytes(): Long = databaseSizeProvider()

    /** 执行全库 `VACUUM` 整理闲置页并回收磁盘空间。 */
    public suspend fun vacuum() {
        vacuumAction()
    }

    public fun findHandler(domainId: String): StorageDomainHandler? = handlersById[domainId]

    public fun registeredHandlers(): List<StorageDomainHandler> = handlers.sortedBy { handler -> handler.domainId }

    /** 列出设备级已注册域以及全部已知实例下的按实例隔离已注册域。 */
    public suspend fun listSummaries(
        knownProfiles: List<BackendProfile>,
        selectedProfileId: ProfileId? = null,
    ): List<StorageDomainSummary> {
        val result: MutableList<StorageDomainSummary> = ArrayList()

        handlers
            .filter { handler -> handler.scope == StorageScopeKind.Device }
            .sortedBy { handler -> handler.domainId }
            .forEach { handler ->
                result.add(handler.summary(null))
            }

        val orderedProfiles: List<ProfileId> =
            buildList {
                selectedProfileId?.let { add(it) }
                knownProfiles
                    .map { profile -> profile.id }
                    .filter { id -> id != selectedProfileId }
                    .forEach { add(it) }
            }.distinct()

        val perProfileHandlers: List<StorageDomainHandler> =
            handlers
                .filter { handler -> handler.scope == StorageScopeKind.PerProfile }
                .sortedBy { handler -> handler.domainId }

        orderedProfiles.forEach { profileId ->
            perProfileHandlers.forEach { handler ->
                result.add(handler.summary(profileId))
            }
        }

        return result
    }

    /** 按域标识与作用域查询摘要；若对应模块因构建裁剪或 KSP 丢失未注册则返回 null。 */
    public suspend fun findSummary(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
    ): StorageDomainSummary? = matchingHandler(domainId, scope)?.summary(profileId)

    public suspend fun queryRecords(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
        limit: Int = 50,
        offset: Int = 0,
    ): List<StorageRecordView> {
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return emptyList()
        return handler.queryRecords(profileId, filter.normalized(), limit, offset)
    }

    public suspend fun countRecords(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): Int {
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return 0
        return handler.countRecords(profileId, filter.normalized())
    }

    public suspend fun queryTimeSpan(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): StorageTimeSpan? {
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return null
        return handler.queryTimeSpan(profileId, filter.normalized())
    }

    public suspend fun deleteMatching(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int {
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return 0
        return handler.deleteMatching(profileId, filter.normalized())
    }

    public suspend fun deleteRecords(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
        seqs: Set<Long>,
    ): Int {
        if (seqs.isEmpty()) return 0
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return 0
        return handler.deleteRecords(profileId, seqs)
    }

    public suspend fun clearDomain(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
    ) {
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return
        handler.clear(profileId)
    }

    public suspend fun exportRecords(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): List<StorageExportRecord> {
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return emptyList()
        return handler.exportRecords(profileId, filter.normalized())
    }

    public suspend fun applyPolicy(
        domainId: String,
        scope: StorageScopeKind,
        profileId: ProfileId?,
        policy: DomainStoragePolicy,
    ) {
        val handler: StorageDomainHandler = matchingHandler(domainId, scope) ?: return
        handler.applyPolicy(profileId, policy)
    }

    private fun matchingHandler(
        domainId: String,
        scope: StorageScopeKind,
    ): StorageDomainHandler? = handlersById[domainId]?.takeIf { candidate -> candidate.scope == scope }
}
