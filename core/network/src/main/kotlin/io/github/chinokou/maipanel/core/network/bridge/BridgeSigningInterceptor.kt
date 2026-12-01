package io.github.chinokou.maipanel.core.network.bridge

import io.github.chinokou.maipanel.core.common.time.Clock
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.Buffer
import okio.HashingSink
import okio.blackholeSink
import okio.buffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** 为远程接入桥会话请求附加设备认证信息。 */
internal class BridgeSigningInterceptor(
    private val deviceId: String,
    private val keystoreAlias: String,
    private val keyStore: BridgeKeyStore,
    private val clock: Clock,
    private val nonceGenerator: () -> String = ::randomNonceHex,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original: Request = chain.request()
        val (requestForSend: Request, bodyHashHex: String) = resolveBodyHash(original)
        val encodedPath: String = requestForSend.url.encodedPath
        val encodedQuery: String? = requestForSend.url.encodedQuery
        val pathAndQuery: String = if (encodedQuery == null) encodedPath else "$encodedPath?$encodedQuery"
        val timestamp: String = clock.now().epochSecond.toString()
        val nonce: String = nonceGenerator()

        val canonical: ByteArray =
            "${requestForSend.method}\n$pathAndQuery\n$timestamp\n$nonce\n$bodyHashHex".encodeToByteArray()
        val rawSig: ByteArray = keyStore.sign(alias = keystoreAlias, data = canonical)
        val encodedSig: String = Base64.getUrlEncoder().withoutPadding().encodeToString(rawSig)

        val signedRequest: Request =
            requestForSend
                .newBuilder()
                .header(HEADER_DEVICE_ID, deviceId)
                .header(HEADER_TIMESTAMP, timestamp)
                .header(HEADER_NONCE, nonce)
                .header(HEADER_SIGNATURE, encodedSig)
                .build()
        return chain.proceed(signedRequest)
    }

    private fun resolveBodyHash(request: Request): Pair<Request, String> {
        val body: RequestBody = request.body ?: return request to EMPTY_BODY_SHA256_HEX
        val contentLength: Long = body.contentLength()
        if (contentLength in 0L..MAX_IN_MEMORY_BODY_BYTES) {
            val buffer = Buffer()
            body.writeTo(buffer)
            val bytes: ByteArray = buffer.readByteArray()
            val hashHex: String = encodeHexLower(MessageDigest.getInstance("SHA-256").digest(bytes))
            val mediaType: MediaType? = body.contentType()
            val replayable: Request = request.newBuilder().method(request.method, bytes.toRequestBody(mediaType)).build()
            return replayable to hashHex
        }
        val hashingSink: HashingSink = HashingSink.sha256(blackholeSink())
        hashingSink.buffer().use { buffered ->
            body.writeTo(buffered)
            buffered.flush()
        }
        return request to hashingSink.hash.hex()
    }

    internal companion object {
        internal const val HEADER_DEVICE_ID: String = "X-MaiPanel-Device-Id"
        internal const val HEADER_TIMESTAMP: String = "X-MaiPanel-Timestamp"
        internal const val HEADER_NONCE: String = "X-MaiPanel-Nonce"
        internal const val HEADER_SIGNATURE: String = "X-MaiPanel-Signature"
        private const val EMPTY_BODY_SHA256_HEX: String =
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        private const val MAX_IN_MEMORY_BODY_BYTES: Long = 4L * 1024L * 1024L
        private val secureRandom: SecureRandom = SecureRandom()

        private fun randomNonceHex(): String {
            val bytes = ByteArray(16)
            secureRandom.nextBytes(bytes)
            return encodeHexLower(bytes)
        }
    }
}
