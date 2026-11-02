package io.github.chinokou.maipanel.core.data

import kotlinx.serialization.json.Json

/**
 * 本机文件的 JSON 配置（docs/ARCHITECTURE.md §5.4 第 2 条、§8）。
 *
 * 本机文件只有这一处 JSON 配置。`ignoreUnknownKeys` 让新版本写入的字段在旧版本读取时被忽略；
 * `encodeDefaults` 让文件保存完整字段，读取时缺字段只可能来自旧版本或数据损坏。
 */
public val LocalJson: Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
