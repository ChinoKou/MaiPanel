package io.github.chinokou.maipanel.core.network.transfer

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import kotlinx.coroutines.flow.Flow
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

/** 上传数据的来源（docs/ARCHITECTURE.md §6.6 第 2 条）。 */
public interface TransferSource {
    /** 打开一次读取；调用方负责关闭。中断后从头重发时会再次调用。 */
    public fun open(): InputStream

    /** 内容长度；未知时返回 -1。 */
    public fun contentLength(): Long = -1L
}

/** 以字节数组或本机文件构造 [TransferSource]。 */
public object TransferSources {
    /** 以内存字节作为上传来源。 */
    public fun ofBytes(bytes: ByteArray): TransferSource =
        object : TransferSource {
            override fun open(): InputStream = ByteArrayInputStream(bytes)

            override fun contentLength(): Long = bytes.size.toLong()
        }

    /** 以本机文件作为上传来源；每次 [TransferSource.open] 都重新打开文件。 */
    public fun ofFile(file: File): TransferSource =
        object : TransferSource {
            override fun open(): InputStream = FileInputStream(file)

            override fun contentLength(): Long = file.length()
        }
}

/** 一个待上传的文件：展示名、内容类型与数据来源。 */
public data class TransferFile(
    public val name: String,
    public val contentType: String,
    public val source: TransferSource,
)

/** 下载数据的写入目标（docs/ARCHITECTURE.md §6.6 第 2 条）。 */
public interface TransferSink {
    /** 已写入的字节数；续传从这里继续。 */
    public fun existingBytes(): Long

    /** 从头写入：丢弃目标已有的数据。 */
    public fun reset()

    /** 追加写入 [buffer] 从 [offset] 起的 [length] 字节。 */
    public fun append(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    )

    /** 关闭写入目标；下载结束、失败或被取消时调用。 */
    public fun close()
}

/** 以本机文件作为下载目标。 */
public object TransferSinks {
    /** 写入 [file]；续传时从文件的当前长度继续。 */
    public fun ofFile(file: File): TransferSink = FileTransferSink(file)
}

/** 基于 [FileOutputStream] 的下载目标；文件长度就是已写入的字节数。 */
private class FileTransferSink(
    private val file: File,
) : TransferSink {
    private var output: FileOutputStream? = null

    override fun existingBytes(): Long = file.length()

    override fun reset() {
        output?.close()
        output = null
        FileOutputStream(file, false).close()
    }

    override fun append(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ) {
        output?.write(buffer, offset, length)
            ?: FileOutputStream(file, true)
                .also { stream -> output = stream }
                .write(buffer, offset, length)
    }

    override fun close() {
        output?.close()
        output = null
    }
}

/** 一次传输的进度与终态（docs/ARCHITECTURE.md §6.6 第 2 条）。 */
public sealed interface TransferEvent<out T : Any> {
    /** 已传输字节数；[totalBytes] 未知时为 -1。 */
    public data class Progress(
        public val bytesTransferred: Long,
        public val totalBytes: Long,
    ) : TransferEvent<Nothing>

    /** 终态：成功携带结果，失败携带错误。 */
    public data class Completed<T : Any>(
        public val result: ApiResult<T>,
    ) : TransferEvent<T>
}

/** 下载结果：写入的字节数、服务端给出的 ETag 与内容类型（docs/ARCHITECTURE.md §6.6 第 4 条）。 */
public data class TransferDownload(
    public val bytes: Long,
    public val etag: String?,
    public val contentType: String?,
)

/** 续传起点：上次下载记录的 ETag，用于确认服务端文件未变（§6.6 第 4 条）。 */
public data class TransferResume(
    public val etag: String?,
)

/**
 * 上传与下载通道（docs/ARCHITECTURE.md §6.6 第 2、3、4 条）。
 *
 * 执行 `TransferEndpoint` 声明：上传从 [TransferSource] 读取，下载向本机文件写入；进度以
 * [TransferEvent.Progress] 发布，结果以 [TransferEvent.Completed] 返回；收集协程被取消时请求
 * 随之取消，已写入的数据保留供续传使用。文件传输令牌端点的请求不携带 Cookie。
 */
public interface TransferChannel {
    /**
     * 执行上传。
     *
     * [parameters] 按路径模板的 `{name}` 段替换；[query] 追加查询参数；[fields] 只在 multipart 形态下
     * 作为文本表单项。[decode] 把成功响应的 JSON 文本解成 contract 类型。
     */
    public fun <Payload : Any> upload(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        file: TransferFile,
        query: List<Pair<String, String>> = emptyList(),
        fields: List<Pair<String, String>> = emptyList(),
        decode: (String) -> Payload,
    ): Flow<TransferEvent<Payload>>

    /**
     * 执行多文件 multipart 上传（docs/ARCHITECTURE.md §6.6 第 2 条）。
     *
     * 仅适用于 `TransferShape.MultipartUpload`，[files] 非空，服务端以同一个 `fileFieldName` 接收多份文件。
     */
    public fun <Payload : Any> uploadFiles(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        files: List<TransferFile>,
        query: List<Pair<String, String>> = emptyList(),
        fields: List<Pair<String, String>> = emptyList(),
        decode: (String) -> Payload,
    ): Flow<TransferEvent<Payload>>

    /**
     * 执行下载，写入 [sink]。
     *
     * 支持 Range 的端点从 [sink] 已有长度续传；[resume] 给出的 ETag 与服务端不一致时从头下载。
     * 不支持 Range 的端点忽略已写入的数据，从头下载。下载结束或被取消时关闭 [sink]。
     */
    public fun download(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        sink: TransferSink,
        resume: TransferResume? = null,
        query: List<Pair<String, String>> = emptyList(),
    ): Flow<TransferEvent<TransferDownload>>

    /** 探测令牌下载的元数据（HEAD）：文件大小、ETag 与内容类型。 */
    public suspend fun probe(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        query: List<Pair<String, String>> = emptyList(),
    ): ApiResult<TransferDownload>
}
