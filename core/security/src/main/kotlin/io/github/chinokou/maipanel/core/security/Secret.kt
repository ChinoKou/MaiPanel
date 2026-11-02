package io.github.chinokou.maipanel.core.security

import kotlinx.serialization.Serializable

/**
 * 凭证原值的唯一表示（docs/ARCHITECTURE.md R5、§5.4 第 3 条）。
 *
 * 原值只在本模块内部可读；`toString` 输出固定掩码，不输出长度与任何片段。
 * JSON 序列化由 [SecretSerializer] 写出原值，只用于请求体，不得写入日志与持久化。
 */
@Serializable(with = SecretSerializer::class)
public class Secret private constructor(
    private val value: String,
) {
    /** 读取原值；准入位置由架构测试检查（docs/ARCHITECTURE.md §5.4 第 3 条）。 */
    @ExposedSecretApi
    public fun reveal(): String = value

    override fun toString(): String = "Secret(***)"

    override fun equals(other: Any?): Boolean = other is Secret && value == other.value

    override fun hashCode(): Int = value.hashCode()

    public companion object {
        /** 以原值构造凭证；空串没有意义，按编程错误抛出。 */
        public fun of(value: String): Secret {
            require(value.isNotEmpty()) { "凭证原值不能为空串" }
            return Secret(value)
        }
    }
}
