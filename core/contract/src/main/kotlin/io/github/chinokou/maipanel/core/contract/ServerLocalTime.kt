package io.github.chinokou.maipanel.core.contract

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

/**
 * 解析服务端返回的本地日期时间（契约快照 `statistics.md`、`system.md`）。
 *
 * 服务端多数时间字段不带时区后缀，按服务端本地日期时间使用；带明确偏移的值保留它自己的墙上时间。
 * 空串、缺失与无法解析的文本返回 null，不抛异常。
 */
public fun parseServerLocalDateTime(text: String): LocalDateTime? {
    if (text.isBlank()) {
        return null
    }
    return try {
        LocalDateTime.parse(text)
    } catch (_: DateTimeParseException) {
        try {
            OffsetDateTime.parse(text).toLocalDateTime()
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
