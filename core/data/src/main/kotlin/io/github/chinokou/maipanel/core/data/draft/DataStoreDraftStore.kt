package io.github.chinokou.maipanel.core.data.draft

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * 用 DataStore 保存编辑器草稿（docs/ARCHITECTURE.md §8）。
 *
 * 实现约定与 `DataStoreProfileStore` 相同：同一文件在应用装配时创建一次，[close] 取消内部 scope
 * 释放文件；文件损坏时重置为空文档并记日志。内部 scope 使用注入的 [AppDispatchers.io]，
 * 测试传入 `StandardTestDispatcher` 才能推进虚拟时间。
 */
public class DataStoreDraftStore(
    file: File,
    dispatchers: AppDispatchers,
    logger: Logger,
) : DraftStore {
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    private val dataStore: DataStore<DraftDocument> =
        DataStoreFactory.create(
            serializer = DraftDocumentSerializer(),
            corruptionHandler =
                ReplaceFileCorruptionHandler { error ->
                    logger.error("草稿文件无法读取，已重置为空草稿", error)
                    DraftDocument()
                },
            scope = scope,
            produceFile = { file },
        )

    override suspend fun read(
        profileId: ProfileId,
        target: String,
    ): Draft? {
        val document: DraftDocument = dataStore.data.first()
        return document.toDrafts().firstOrNull { draft ->
            draft.profileId == profileId && draft.target == target
        }
    }

    override suspend fun write(draft: Draft) {
        dataStore.updateData { document ->
            val existing: List<Draft> = document.toDrafts()
            val updated: List<Draft> =
                if (existing.any { candidate ->
                        candidate.profileId == draft.profileId && candidate.target == draft.target
                    }
                ) {
                    existing.map { candidate ->
                        if (candidate.profileId == draft.profileId && candidate.target == draft.target) {
                            draft
                        } else {
                            candidate
                        }
                    }
                } else {
                    existing + draft
                }
            toDocument(updated)
        }
    }

    override suspend fun delete(
        profileId: ProfileId,
        target: String,
    ) {
        dataStore.updateData { document ->
            toDocument(
                document.toDrafts().filterNot { draft ->
                    draft.profileId == profileId && draft.target == target
                },
            )
        }
    }

    override suspend fun deleteAll(profileId: ProfileId) {
        dataStore.updateData { document ->
            toDocument(document.toDrafts().filterNot { draft -> draft.profileId == profileId })
        }
    }

    override fun close() {
        scope.cancel()
    }
}

/**
 * 草稿文件的序列化器（docs/ARCHITECTURE.md §8）。
 *
 * 只有数据确实损坏时才抛 [CorruptionException]：文件系统的 `IOException` 原样抛出，否则
 * `corruptionHandler` 会把正常故障当成数据损坏处理。版本不一致与记录无法还原同样按数据损坏处理。
 */
private class DraftDocumentSerializer : Serializer<DraftDocument> {
    override val defaultValue: DraftDocument = DraftDocument()

    override suspend fun readFrom(input: InputStream): DraftDocument {
        // 读取失败是文件系统的故障，原样抛出。
        val text: String = input.readBytes().decodeToString()
        val document: DraftDocument =
            try {
                LocalJson.decodeFromString(DraftDocument.serializer(), text)
            } catch (error: SerializationException) {
                throw CorruptionException("草稿文件无法解析", error)
            }
        if (document.version != DRAFT_DOCUMENT_VERSION) {
            throw CorruptionException(
                "草稿文件的版本 ${document.version} 与当前版本 $DRAFT_DOCUMENT_VERSION 不一致",
            )
        }
        return try {
            document.also { validated -> validated.toDrafts() }
        } catch (error: IllegalArgumentException) {
            throw CorruptionException("草稿文件的记录无法还原", error)
        }
    }

    override suspend fun writeTo(
        t: DraftDocument,
        output: OutputStream,
    ) {
        output.write(LocalJson.encodeToString(DraftDocument.serializer(), t).encodeToByteArray())
    }
}
