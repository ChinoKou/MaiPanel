package io.github.chinokou.maipanel.core.common.security

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** [Secret] 的 JSON 序列化器：写出与读回凭证原值，用于服务端请求与响应。 */
public object SecretSerializer : KSerializer<Secret> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("io.github.chinokou.maipanel.core.common.security.Secret", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: Secret,
    ) {
        encoder.encodeString(value.reveal())
    }

    override fun deserialize(decoder: Decoder): Secret = Secret.of(decoder.decodeString())
}
