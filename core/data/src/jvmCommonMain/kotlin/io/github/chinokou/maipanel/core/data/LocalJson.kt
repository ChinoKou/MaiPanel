package io.github.chinokou.maipanel.core.data

import kotlinx.serialization.json.Json

/**
 * 本机数据库 JSON 列的统一配置（docs/ARCHITECTURE.md §5.4 第 2 条、§8）。
 *
 * 仅在 `:core:data` 内部用于列表、集合等结构化列的序列化转换。
 */
internal val LocalJson: Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
