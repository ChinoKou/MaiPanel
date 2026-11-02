package io.github.chinokou.maipanel.core.contract.envelope

/**
 * 带 `success` 标志的响应信封（docs/ARCHITECTURE.md §6.4 第 3 条）。
 *
 * 请求管线按接口取值判定，不按字段名反射；标注为 `EnvelopeKind.Success` 的方法，
 * 响应 DTO 必须实现本接口。
 */
public interface SuccessEnvelope {
    /** 业务是否成功；`false` 时按业务失败处理。 */
    public val success: Boolean

    /** 服务端给出的说明，可为空。 */
    public val message: String?
}

/**
 * 带 `valid` 标志的响应信封（docs/ARCHITECTURE.md §6.4 第 3 条）。
 *
 * 请求管线按接口取值判定，不按字段名反射；标注为 `EnvelopeKind.Valid` 的方法，
 * 响应 DTO 必须实现本接口。
 */
public interface ValidEnvelope {
    /** 结果是否有效；`false` 时按业务失败处理。 */
    public val valid: Boolean

    /** 服务端给出的说明，可为空。 */
    public val message: String?
}
