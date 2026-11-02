package io.github.chinokou.maipanel.core.network.endpoint

/**
 * 服务端证书的信任策略（docs/ARCHITECTURE.md §6.7 第 3 条）。
 */
public sealed interface TrustPolicy {
    /** 使用系统证书链。 */
    public data object System : TrustPolicy

    /**
     * 只信任指定证书。
     *
     * [sha256] 是服务端证书 DER（`X509Certificate.encoded`）的 SHA-256，32 字节。
     * `CertificatePinner` 计算的是公钥编码的摘要，与这里的指纹值不同，两者不可互换。
     * 面向用户显示时统一写成大写十六进制、冒号分隔。
     */
    public class PinnedCertificate(
        sha256: ByteArray,
    ) : TrustPolicy {
        private companion object {
            /** SHA-256 摘要的字节数。 */
            private const val SHA_256_BYTES: Int = 32
        }

        private val value: ByteArray = sha256.copyOf()

        init {
            require(sha256.size == SHA_256_BYTES) {
                "证书指纹必须是 SHA-256 摘要（$SHA_256_BYTES 字节）：实际 ${sha256.size} 字节"
            }
        }

        /** 指纹内容的副本。 */
        public val sha256: ByteArray
            get() = value.copyOf()

        override fun equals(other: Any?): Boolean = other is PinnedCertificate && value.contentEquals(other.value)

        override fun hashCode(): Int = value.contentHashCode()

        override fun toString(): String = "PinnedCertificate(${fingerprintText()})"

        private fun fingerprintText(): String = value.joinToString(separator = ":") { byte -> "%02X".format(byte.toInt() and 0xFF) }
    }
}
