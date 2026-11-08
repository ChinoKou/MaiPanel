package io.github.chinokou.maipanel.core.data.preferences

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * 应用设置文件的逐级迁移（docs/ARCHITECTURE.md §8）。
 *
 * 文件内容先按版本字段逐级升级到当前版本，再解码为 [PreferencesDocument]。接受版本 `1..当前版本`；
 * 低于 1、高于当前版本或版本字段缺失按数据损坏处理。迁移在 JSON 对象上执行，因此旧版本里已经删除的
 * 字段不会进入内存模型，也不需要在当前模型里保留占位字段；新版本新增的字段由对应的一级写入默认值。
 */
internal fun migratePreferences(raw: JsonObject): JsonObject {
    val version: Int = raw[FIELD_VERSION]?.jsonPrimitive?.intOrNull ?: throw CorruptedPreferencesException("应用设置文件没有版本字段")
    if (version < 1 || version > PREFERENCES_DOCUMENT_VERSION) {
        throw CorruptedPreferencesException(
            "应用设置文件的版本 $version 不在 1..$PREFERENCES_DOCUMENT_VERSION 范围内",
        )
    }
    var migrated: JsonObject = raw
    for (from in version until PREFERENCES_DOCUMENT_VERSION) {
        migrated = migrateStep(from = from, document = migrated)
    }
    return migrated
}

/** 单步迁移；没有登记的来源版本属于编程错误。 */
private fun migrateStep(
    from: Int,
    document: JsonObject,
): JsonObject =
    when (from) {
        1 -> {
            // 版本 2 删除概览的固定入口：字段本身不再进入模型，这里只从旧文件里去掉它并写入新版本。
            val withoutPinned: JsonObject = JsonObject(document - FIELD_PINNED_AREA_IDS)
            JsonObject(withoutPinned + (FIELD_VERSION to JsonPrimitive(2)))
        }

        2 -> {
            // 版本 3 增加底栏挂载字段；默认跟随注册表挂载全部可挂载模块，旧文件只需改变版本号。
            JsonObject(document + (FIELD_VERSION to JsonPrimitive(3)))
        }

        else -> {
            throw IllegalStateException("没有登记版本 $from 的迁移函数")
        }
    }

/** 文件版本不在可迁移范围内；由序列化器转成 `CorruptionException`。 */
internal class CorruptedPreferencesException(
    message: String,
) : Exception(message)

private const val FIELD_VERSION: String = "version"

/** 版本 1 中的概览固定入口字段；版本 2 起删除。 */
private const val FIELD_PINNED_AREA_IDS: String = "pinnedAreaIds"
