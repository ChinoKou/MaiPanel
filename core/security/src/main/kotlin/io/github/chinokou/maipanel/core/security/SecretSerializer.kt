package io.github.chinokou.maipanel.core.security

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * [Secret] 的 JSON 序列化器：写出与读回凭证原值（docs/ARCHITECTURE.md §5.4 第 3 条）。
 *
 * 序列化结果是凭证原值，只用于请求体，不得写入日志与持久化。
 */
public object SecretSerializer : KSerializer<Secret> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("io.github.chinokou.maipanel.core.security.Secret", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: Secret,
    ) {
        encoder.encodeString(value.reveal())
    }

    override fun deserialize(decoder: Decoder): Secret = Secret.of(decoder.decodeString())
}
