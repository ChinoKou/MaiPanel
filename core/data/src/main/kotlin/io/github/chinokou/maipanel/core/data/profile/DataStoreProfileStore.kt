package io.github.chinokou.maipanel.core.data.profile

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.data.LocalJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * 用 DataStore 保存实例档案与当前实例（docs/ARCHITECTURE.md §8）。
 *
 * 同一文件只能有一个活动实例：本类在应用装配时创建一次，[close] 取消内部 scope 释放文件。
 * 内部 scope 使用注入的 [AppDispatchers.io]，测试传入 `StandardTestDispatcher` 才能推进虚拟时间。
 * 文件损坏时重置为空文档并记日志，实例列表需要用户重新添加（凭证仍在 vault 中）。
 */
public class DataStoreProfileStore(
    file: File,
    dispatchers: AppDispatchers,
    logger: Logger,
) : ProfileStore {
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    private val dataStore: DataStore<ProfileDocument> =
        DataStoreFactory.create(
            serializer = ProfileDocumentSerializer(),
            corruptionHandler =
                ReplaceFileCorruptionHandler { error ->
                    logger.error("实例档案文件无法读取，已重置为空档案", error)
                    ProfileDocument()
                },
            scope = scope,
            produceFile = { file },
        )

    override val profiles: Flow<List<BackendProfile>> =
        dataStore.data.map { document -> document.toProfiles() }

    override val currentProfileId: Flow<ProfileId?> =
        dataStore.data.map { document -> document.currentProfileId?.let { id -> ProfileId(id) } }

    override suspend fun currentProfile(): BackendProfile? {
        val document: ProfileDocument = dataStore.data.first()
        val currentId: String = document.currentProfileId ?: return null
        return document.toProfiles().firstOrNull { profile -> profile.id.value == currentId }
    }

    override suspend fun upsert(profile: BackendProfile) {
        dataStore.updateData { document ->
            val existing: List<BackendProfile> = document.toProfiles()
            val updated: List<BackendProfile> =
                if (existing.any { candidate -> candidate.id == profile.id }) {
                    existing.map { candidate -> if (candidate.id == profile.id) profile else candidate }
                } else {
                    existing + profile
                }
            toDocument(profiles = updated, currentId = document.currentId())
        }
    }

    override suspend fun delete(id: ProfileId) {
        dataStore.updateData { document ->
            val remaining: List<BackendProfile> = document.toProfiles().filterNot { profile -> profile.id == id }
            val currentId: ProfileId? = document.currentId().takeUnless { current -> current == id }
            toDocument(profiles = remaining, currentId = currentId)
        }
    }

    override suspend fun setCurrent(id: ProfileId?) {
        dataStore.updateData { document ->
            require(id == null || document.profiles.any { record -> record.id == id.value }) {
                "当前实例必须存在于档案列表：${id?.value}"
            }
            toDocument(profiles = document.toProfiles(), currentId = id)
        }
    }

    override fun close() {
        scope.cancel()
    }
}

private fun ProfileDocument.currentId(): ProfileId? = currentProfileId?.let { id -> ProfileId(id) }

/**
 * 实例档案文件的序列化器（docs/ARCHITECTURE.md §8）。
 *
 * 只有数据确实损坏时才抛 [CorruptionException]：文件系统的 `IOException` 原样抛出，否则
 * `corruptionHandler` 会把正常故障当成数据损坏处理。版本与当前版本不一致（高于 1 来自降级安装，
 * 低于 1 只可能来自损坏）与记录无法还原为档案时同样按数据损坏处理。
 */
private class ProfileDocumentSerializer : Serializer<ProfileDocument> {
    override val defaultValue: ProfileDocument = ProfileDocument()

    override suspend fun readFrom(input: InputStream): ProfileDocument {
        // 读取失败是文件系统的故障，原样抛出。
        val text: String = input.readBytes().decodeToString()
        val document: ProfileDocument =
            try {
                LocalJson.decodeFromString(ProfileDocument.serializer(), text)
            } catch (error: SerializationException) {
                throw CorruptionException("实例档案文件无法解析", error)
            }
        if (document.version != PROFILE_DOCUMENT_VERSION) {
            throw CorruptionException(
                "实例档案文件的版本 ${document.version} 与当前版本 $PROFILE_DOCUMENT_VERSION 不一致",
            )
        }
        return try {
            document.also { validated -> validated.toProfiles() }
        } catch (error: IllegalArgumentException) {
            throw CorruptionException("实例档案文件的记录无法还原", error)
        }
    }

    override suspend fun writeTo(
        t: ProfileDocument,
        output: OutputStream,
    ) {
        output.write(LocalJson.encodeToString(ProfileDocument.serializer(), t).encodeToByteArray())
    }
}
