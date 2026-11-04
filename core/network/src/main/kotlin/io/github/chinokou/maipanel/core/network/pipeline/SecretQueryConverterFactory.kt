package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.security.ExposedSecretApi
import io.github.chinokou.maipanel.core.security.Secret
import retrofit2.Converter
import retrofit2.Retrofit
import java.lang.reflect.Type

/**
 * 把 `Secret` 类型的查询参数写出原值（docs/ARCHITECTURE.md §6.4、R5）。
 *
 * Retrofit 的查询参数按字符串写出；`Secret` 的 `toString` 是掩码，因此需要这个转换器，
 * 否则服务端收到的会是掩码。读取原值的准入只在本模块（R5 的允许位置）。
 */
internal class SecretQueryConverterFactory : Converter.Factory() {
    @ExposedSecretApi
    override fun stringConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): Converter<*, String>? {
        if (type != Secret::class.java) {
            return null
        }
        return Converter<Secret, String> { value -> value.reveal() }
    }
}
