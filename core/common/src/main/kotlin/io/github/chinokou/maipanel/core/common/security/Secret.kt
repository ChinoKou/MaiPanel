package io.github.chinokou.maipanel.core.common.security

import kotlinx.serialization.Serializable

/**
 * 凭证原值的脱敏包装（docs/ARCHITECTURE.md R5）。
 *
 * `toString` 固定输出掩码，避免凭证误拼接进日志或异常消息；JSON 序列化由 [SecretSerializer]
 * 写出原值，仅用于服务端请求体。
 */
@Serializable(with = SecretSerializer::class)
public class Secret private constructor(
    private val value: String,
) {
    /** 读取凭证原值。 */
    public fun reveal(): String = value

    override fun toString(): String = "Secret(***)"

    override fun equals(other: Any?): Boolean = other is Secret && value == other.value

    override fun hashCode(): Int = value.hashCode()

    public companion object {
        /** 以原值构造凭证；空串按编程错误抛出。 */
        public fun of(value: String): Secret {
            require(value.isNotEmpty()) { "凭证原值不能为空串" }
            return Secret(value)
        }
    }
}
