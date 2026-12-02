package io.github.chinokou.maipanel.core.contract.files

/*
 * 文件域的解析规则（docs/ARCHITECTURE.md §2 第 6 条；契约快照）。
 *
 * 枚举：DTO 保留服务端原文，解析函数把已知取值归一为枚举，未知取值归为 Unknown 且不抛出异常；
 * 文本编码是请求参数，只接受快照列出的四个取值，其余返回 null。
 */

/** 附件的来源（`origin`）。 */
public enum class FileOrigin {
    /** 本地上传或生成，原件由实例持有。 */
    Local,

    /** 平台下发，字节尚未保存到本地。 */
    Remote,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [FileOrigin]：忽略 ASCII 大小写，其余（含 null）为 [FileOrigin.Unknown]。 */
public fun parseFileOrigin(value: String?): FileOrigin =
    when (value?.lowercase()) {
        "local" -> FileOrigin.Local
        "remote" -> FileOrigin.Remote
        else -> FileOrigin.Unknown
    }

/** [FileAssetDto] 的来源。 */
public fun FileAssetDto.originKind(): FileOrigin = parseFileOrigin(origin)

/** 附件的传输与可用状态（`state`）。 */
public enum class FileState {
    /** 平台来源，字节尚未保存到本地。 */
    Remote,

    /** 正在从平台下载。 */
    Downloading,

    /** 正在接收上传。 */
    Uploading,

    /** 字节可用。 */
    Ready,

    /** 上次传输失败，原因在 `error`。 */
    Failed,

    /** 已删除，不再出现在列表里。 */
    Deleted,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [FileState]：忽略 ASCII 大小写，其余（含 null）为 [FileState.Unknown]。 */
public fun parseFileState(value: String?): FileState =
    when (value?.lowercase()) {
        "remote" -> FileState.Remote
        "downloading" -> FileState.Downloading
        "uploading" -> FileState.Uploading
        "ready" -> FileState.Ready
        "failed" -> FileState.Failed
        "deleted" -> FileState.Deleted
        else -> FileState.Unknown
    }

/** [FileAssetDto] 的传输与可用状态。 */
public fun FileAssetDto.stateKind(): FileState = parseFileState(state)

/** 文本附件的解析状态（列表项的 `parse_state`）。 */
public enum class FileParseState {
    /** 尚未解析；列表里未解析的条目取这个值。 */
    Pending,

    /** 解析完成，可经文本端点读取。 */
    Ready,

    /** 解析失败，原因在 `parse_error`。 */
    Failed,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

/** 把服务端取值归一为 [FileParseState]：忽略 ASCII 大小写，其余（含 null）为 [FileParseState.Unknown]。 */
public fun parseFileParseState(value: String?): FileParseState =
    when (value?.lowercase()) {
        "pending" -> FileParseState.Pending
        "ready" -> FileParseState.Ready
        "failed" -> FileParseState.Failed
        else -> FileParseState.Unknown
    }

/** [FileAssetDto] 的文本解析状态。 */
public fun FileAssetDto.parseStateKind(): FileParseState = parseFileParseState(parseState)

/** 发送附件的结果状态（`status`）。 */
public enum class FileSendStatus {
    /** 已送达，`message_id` 是平台消息 id。 */
    Sent,

    /** 发送超时或没有拿到回执，可能已经送达；服务端要求不要自动重试。无法识别的取值也按这个处理。 */
    Unknown,
}

/** 把服务端取值归一为 [FileSendStatus]：忽略 ASCII 大小写，其余（含 null）为 [FileSendStatus.Unknown]。 */
public fun parseFileSendStatus(value: String?): FileSendStatus =
    when (value?.lowercase()) {
        "sent" -> FileSendStatus.Sent
        else -> FileSendStatus.Unknown
    }

/** [FileSendResultDto] 的发送结果状态。 */
public fun FileSendResultDto.statusKind(): FileSendStatus = parseFileSendStatus(status)

/** 文本读取接受的编码（`GET /api/webui/files/{file_ref}/text` 的 `encoding` 查询参数）。 */
public enum class FileTextEncoding(
    /** 请求里的取值。 */
    public val wireValue: String,
) {
    /** 无 BOM 的 UTF-8。 */
    Utf8("utf-8"),

    /** 带 BOM 的 UTF-8，服务端默认值。 */
    Utf8Sig("utf-8-sig"),

    /** UTF-16。 */
    Utf16("utf-16"),

    /** 国标 18030。 */
    Gb18030("gb18030"),
}

/** 把请求取值归一为 [FileTextEncoding]：忽略 ASCII 大小写，服务端不接受的取值返回 null。 */
public fun parseFileTextEncoding(value: String?): FileTextEncoding? =
    FileTextEncoding.entries.firstOrNull { encoding -> encoding.wireValue == value?.lowercase() }

/**
 * 从下载准备票据的相对路径或完整 URL 中提取限时下载 `{token}`。
 *
 * 服务端返回形态如 `/api/webui/files/transfers/<token>`（可能携带查询串）；缺少有效令牌段时返回 null。
 */
public fun FileDownloadTicketDto.extractTransferToken(): String? {
    val pathWithoutQuery: String = url.substringBefore('?').substringBefore('#').trimEnd('/')
    if (pathWithoutQuery.isBlank()) return null
    val token: String = pathWithoutQuery.substringAfterLast('/').trim()
    return token.takeIf { it.isNotEmpty() && !it.contains('{') && !it.contains('}') }
}
