package io.github.chinokou.maipanel.core.data.preferences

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
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * 用 DataStore 保存应用设置（docs/ARCHITECTURE.md §8）。
 *
 * 实现约定与 `DataStoreProfileStore` 相同：同一文件在应用装配时创建一次，[close] 取消内部 scope
 * 释放文件；文件无法解析或版本不一致时重置为默认设置并记日志。单个字段的非法取值只让该字段取默认值
 * 并记日志，文件内容不改写。内部 scope 使用注入的 [AppDispatchers.io]，测试传入 `StandardTestDispatcher`
 * 才能推进虚拟时间。
 */
public class DataStorePreferencesStore(
    file: File,
    dispatchers: AppDispatchers,
    private val logger: Logger,
) : PreferencesStore {
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    private val dataStore: DataStore<PreferencesDocument> =
        DataStoreFactory.create(
            serializer = PreferencesDocumentSerializer(),
            corruptionHandler =
                ReplaceFileCorruptionHandler { error ->
                    logger.error("应用设置文件无法读取，已重置为默认设置", error)
                    PreferencesDocument()
                },
            scope = scope,
            produceFile = { file },
        )

    override val preferences: Flow<AppPreferences> =
        dataStore.data.map { document -> document.readWithLog(logger) }

    override suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        dataStore.updateData { document -> transform(document.readWithLog(logger)).toDocument() }
    }

    override fun close() {
        scope.cancel()
    }
}

/** 归一文件内容，并为每个取到非法取值的字段记一条警告。 */
private fun PreferencesDocument.readWithLog(logger: Logger): AppPreferences {
    val read: PreferencesRead = toPreferences()
    read.invalidFields.forEach { field ->
        logger.warn("应用设置文件中的 $field 不在允许取值内，已使用默认值")
    }
    return read.preferences
}

/**
 * 应用设置文件的序列化器（docs/ARCHITECTURE.md §8）。
 *
 * 只有数据确实损坏时才抛 [CorruptionException]：文件系统的 `IOException` 原样抛出，否则
 * `corruptionHandler` 会把正常故障当作数据损坏处理。版本与当前版本不一致（高于 1 来自降级安装，
 * 低于 1 只可能来自损坏）同样按数据损坏处理。
 */
private class PreferencesDocumentSerializer : Serializer<PreferencesDocument> {
    override val defaultValue: PreferencesDocument = PreferencesDocument()

    override suspend fun readFrom(input: InputStream): PreferencesDocument {
        // 读取失败是文件系统的故障，原样抛出。
        val text: String = input.readBytes().decodeToString()
        val document: PreferencesDocument =
            try {
                LocalJson.decodeFromString(PreferencesDocument.serializer(), text)
            } catch (error: SerializationException) {
                throw CorruptionException("应用设置文件无法解析", error)
            }
        if (document.version != PREFERENCES_DOCUMENT_VERSION) {
            throw CorruptionException(
                "应用设置文件的版本 ${document.version} 与当前版本 $PREFERENCES_DOCUMENT_VERSION 不一致",
            )
        }
        return document
    }

    override suspend fun writeTo(
        t: PreferencesDocument,
        output: OutputStream,
    ) {
        output.write(LocalJson.encodeToString(PreferencesDocument.serializer(), t).encodeToByteArray())
    }
}
