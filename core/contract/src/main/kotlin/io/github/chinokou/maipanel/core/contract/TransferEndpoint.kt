package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 上传与下载端点的类型化声明（docs/ARCHITECTURE.md §2、§6.6 第 2、3 条）。
 *
 * 执行方是 `core:network` 的 `TransferChannel`。实现必须是 Kotlin `object`；方法与路径模板与
 * `Endpoints.kt` 逐字相同。文件传输令牌端点（`/api/files/transfers/{token}`）也在这里声明，
 * 它们的请求不携带 Cookie，只能由 `TransferChannel` 发出。
 */
public interface TransferEndpoint : EndpointDeclaration {
    /** 端点方法，与 `Endpoints.kt` 相同。 */
    public override val method: EndpointMethod

    /** 端点索引中的路径模板。 */
    public override val pathTemplate: String

    /** 传输形态，决定请求体编码与令牌用法。 */
    public val shape: TransferShape

    /**
     * 上传响应自身的信封形态（docs/ARCHITECTURE.md §6.4 第 3 条）。
     *
     * 下载不解析响应体，保持 [EnvelopeKind.None]；上传端点若返回 `success:false` 表示业务失败，
     * 声明为 [EnvelopeKind.Success]（或 `Valid`）后由 `TransferChannel` 转成业务失败。
     */
    public val responseEnvelope: EnvelopeKind
        get() = EnvelopeKind.None
}

/** 传输形态：上传的请求体编码与下载的续传能力（docs/ARCHITECTURE.md §6.6 第 2、3、4 条）。 */
public sealed interface TransferShape {
    /** multipart 表单上传；[fileFieldName] 是文件字段名。 */
    public data class MultipartUpload(
        public val fileFieldName: String,
    ) : TransferShape

    /** 原始字节请求体上传，不是 multipart 编码。 */
    public data object RawUpload : TransferShape

    /**
     * 下载。
     *
     * [rangeSupported] 为 false 时中断后从头下载（例如导出包）；[etagSupported] 为 false 时不以
     * ETag 确认服务端文件未变。
     */
    public data class Download(
        public val rangeSupported: Boolean,
        public val etagSupported: Boolean,
    ) : TransferShape

    /** 文件传输令牌：短时有效、处于 Cookie 鉴权之外，只由 `TransferChannel` 访问。 */
    public data class Token(
        public val usage: TokenUsage,
    ) : TransferShape
}

/** 文件传输令牌的用法（docs/ARCHITECTURE.md §6.6 第 3 条）。 */
public enum class TokenUsage {
    /** 下载令牌：有效期内可重复使用，支持单段 Range。 */
    Download,

    /** 上传令牌：只能使用一次。 */
    Upload,

    /** 元数据探测（HEAD）：返回与下载相同的响应头，不返回字节。 */
    Metadata,
}
