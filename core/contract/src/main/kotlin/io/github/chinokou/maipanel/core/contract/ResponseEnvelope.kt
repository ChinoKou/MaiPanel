package io.github.chinokou.maipanel.core.contract

/**
 * 响应信封声明（docs/ARCHITECTURE.md §6.4 第 3 条）。
 *
 * 标注在 Api 方法上，契约覆盖测试用反射读取，保留级别必须是 `RUNTIME`。
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
public annotation class ResponseEnvelope(
    /** 响应的信封形态。 */
    val kind: EnvelopeKind,
)

/** 响应信封的形态（docs/ARCHITECTURE.md §6.4 第 3 条）。 */
public enum class EnvelopeKind {
    /** 响应体带 `success` 标志，`false` 为业务失败。 */
    Success,

    /** 响应体带 `valid` 标志，`false` 为业务失败。 */
    Valid,

    /** 没有标志，2xx 即成功。 */
    None,
}
