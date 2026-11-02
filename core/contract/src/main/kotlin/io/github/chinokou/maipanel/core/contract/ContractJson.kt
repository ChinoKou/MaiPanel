package io.github.chinokou.maipanel.core.contract

import kotlinx.serialization.json.Json

/**
 * 服务端 JSON 的唯一配置（docs/ARCHITECTURE.md §5.4 第 2 条、R6）。
 *
 * 未知字段静默忽略；编码时省略值为 null 的字段，解码时把显式 null 按缺省处理。
 * `core:contract` 与 `core:data` 之外的模块与文件不得定义 Json 配置实例。
 */
public val ContractJson: Json =
    Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
