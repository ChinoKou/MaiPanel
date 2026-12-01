package io.github.chinokou.maipanel.core.network.bridge

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.bridge.BridgeTunnelFlagsDto
import kotlinx.serialization.Serializable

/** EasyTier 隧道传输与穿透调优参数（随宿主机配对及连接同步下发）。 */
@Serializable
public data class BridgeTunnelFlags(
    public val defaultProtocol: String = DEFAULT_PROTOCOL,
    public val mtu: Int = DEFAULT_MTU,
    public val latencyFirst: Boolean = false,
    public val enableIpv6: Boolean = true,
    public val multiThread: Boolean = true,
    public val enableKcpProxy: Boolean = false,
    public val enableQuicProxy: Boolean = false,
    public val enableUdpFec: Boolean = false,
    public val enableUdpFecKcp: Boolean = false,
    public val enableUdpFecQuic: Boolean = false,
    public val dataCompressAlgo: String = DEFAULT_COMPRESS_ALGO,
    public val encryptionAlgorithm: String = DEFAULT_ENCRYPTION_ALGO,
    public val disableP2p: Boolean = false,
    public val disableUdpHolePunching: Boolean = false,
    public val disableTcpHolePunching: Boolean = false,
    public val disableSymHolePunching: Boolean = false,
) {
    init {
        require(defaultProtocol in ALLOWED_PROTOCOLS) { "不受支持的默认传输协议：$defaultProtocol" }
        require(mtu in MIN_MTU..MAX_MTU) { "隧道 MTU 超出范围：$mtu" }
        require(!(enableUdpFec || enableUdpFecKcp || enableUdpFecQuic) || mtu >= MIN_FEC_MTU) {
            "启用 UDP FEC 前向纠错时 MTU 不能低于 $MIN_FEC_MTU"
        }
        require(dataCompressAlgo in ALLOWED_COMPRESS_ALGOS) { "不受支持的压缩算法：$dataCompressAlgo" }
        require(encryptionAlgorithm in ALLOWED_ENCRYPTION_ALGOS) { "不受支持的加密算法：$encryptionAlgorithm" }
    }

    /** 是否与默认传输参数完全一致。 */
    public fun isDefault(): Boolean = this == DEFAULT

    /** 编码为 5 字节紧凑结构，与宿主机插件配对载荷格式一致。 */
    public fun toBinaryBytes(): ByteArray {
        var bits = 0
        if (latencyFirst) bits = bits or (1 shl 0)
        if (enableIpv6) bits = bits or (1 shl 1)
        if (multiThread) bits = bits or (1 shl 2)
        if (enableKcpProxy) bits = bits or (1 shl 3)
        if (enableQuicProxy) bits = bits or (1 shl 4)
        if (enableUdpFec) bits = bits or (1 shl 5)
        if (enableUdpFecKcp) bits = bits or (1 shl 6)
        if (enableUdpFecQuic) bits = bits or (1 shl 7)
        if (disableP2p) bits = bits or (1 shl 8)
        if (disableUdpHolePunching) bits = bits or (1 shl 9)
        if (disableTcpHolePunching) bits = bits or (1 shl 10)
        if (disableSymHolePunching) bits = bits or (1 shl 11)

        val protoIdx: Int = ALLOWED_PROTOCOLS.indexOf(defaultProtocol)
        val compressIdx: Int = ALLOWED_COMPRESS_ALGOS.indexOf(dataCompressAlgo)
        val encryptIdx: Int = ALLOWED_ENCRYPTION_ALGOS.indexOf(encryptionAlgorithm)
        val packedEnums: Int = (protoIdx and 0x0F) or ((compressIdx and 0x03) shl 4) or ((encryptIdx and 0x03) shl 6)
        return byteArrayOf(
            ((bits ushr 8) and 0xFF).toByte(),
            (bits and 0xFF).toByte(),
            (packedEnums and 0xFF).toByte(),
            ((mtu ushr 8) and 0xFF).toByte(),
            (mtu and 0xFF).toByte(),
        )
    }

    public companion object {
        public const val BINARY_SIZE_BYTES: Int = 5
        public const val DEFAULT_PROTOCOL: String = "tcp"
        public const val DEFAULT_MTU: Int = 1380
        public const val MIN_MTU: Int = 576
        public const val MIN_FEC_MTU: Int = 640
        public const val MAX_MTU: Int = 65535
        public const val DEFAULT_COMPRESS_ALGO: String = "None"
        public const val DEFAULT_ENCRYPTION_ALGO: String = "aes-gcm"

        private val ALLOWED_PROTOCOLS: List<String> = listOf("tcp", "udp", "wg", "ws", "wss")
        private val ALLOWED_COMPRESS_ALGOS: List<String> = listOf("None", "Zstd", "Lzo")
        private val ALLOWED_ENCRYPTION_ALGOS: List<String> = listOf("aes-gcm", "aes-256-gcm", "chacha20")

        public val DEFAULT: BridgeTunnelFlags = BridgeTunnelFlags()

        /** 从 5 字节紧凑结构解码传输参数。 */
        public fun fromBinaryBytes(bytes: ByteArray): BridgeTunnelFlags {
            require(bytes.size == BINARY_SIZE_BYTES) { "传输参数字节长度无效：${bytes.size}" }
            val bits: Int = ((bytes[0].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)
            val packedEnums: Int = bytes[2].toInt() and 0xFF
            val mtu: Int = ((bytes[3].toInt() and 0xFF) shl 8) or (bytes[4].toInt() and 0xFF)

            val protoIdx: Int = packedEnums and 0x0F
            val compressIdx: Int = (packedEnums ushr 4) and 0x03
            val encryptIdx: Int = (packedEnums ushr 6) and 0x03
            require(protoIdx in ALLOWED_PROTOCOLS.indices) { "未知默认协议编号：$protoIdx" }
            require(compressIdx in ALLOWED_COMPRESS_ALGOS.indices) { "未知压缩算法编号：$compressIdx" }
            require(encryptIdx in ALLOWED_ENCRYPTION_ALGOS.indices) { "未知加密算法编号：$encryptIdx" }

            return BridgeTunnelFlags(
                defaultProtocol = ALLOWED_PROTOCOLS[protoIdx],
                mtu = mtu,
                latencyFirst = (bits and (1 shl 0)) != 0,
                enableIpv6 = (bits and (1 shl 1)) != 0,
                multiThread = (bits and (1 shl 2)) != 0,
                enableKcpProxy = (bits and (1 shl 3)) != 0,
                enableQuicProxy = (bits and (1 shl 4)) != 0,
                enableUdpFec = (bits and (1 shl 5)) != 0,
                enableUdpFecKcp = (bits and (1 shl 6)) != 0,
                enableUdpFecQuic = (bits and (1 shl 7)) != 0,
                disableP2p = (bits and (1 shl 8)) != 0,
                disableUdpHolePunching = (bits and (1 shl 9)) != 0,
                disableTcpHolePunching = (bits and (1 shl 10)) != 0,
                disableSymHolePunching = (bits and (1 shl 11)) != 0,
                dataCompressAlgo = ALLOWED_COMPRESS_ALGOS[compressIdx],
                encryptionAlgorithm = ALLOWED_ENCRYPTION_ALGOS[encryptIdx],
            )
        }

        /** 将网关下发的 DTO 归一化并校验为领域传输参数。 */
        public fun fromDto(dto: BridgeTunnelFlagsDto): BridgeTunnelFlags {
            val proto: String =
                dto.defaultProtocol
                    .trim()
                    .lowercase()
                    .takeIf { it in ALLOWED_PROTOCOLS } ?: DEFAULT_PROTOCOL
            val compress: String =
                when (dto.dataCompressAlgo.trim().lowercase()) {
                    "zstd" -> "Zstd"
                    "lzo" -> "Lzo"
                    else -> "None"
                }
            val encrypt: String =
                when (dto.encryptionAlgorithm.trim().lowercase()) {
                    "aes-256-gcm", "openssl-aes-256-gcm" -> "aes-256-gcm"
                    "chacha20", "chacha20-poly1305", "openssl-chacha20" -> "chacha20"
                    else -> "aes-gcm"
                }
            val anyFec: Boolean = dto.enableUdpFec || dto.enableUdpFecKcp || dto.enableUdpFecQuic
            val clampedMtu: Int = dto.mtu.coerceIn(if (anyFec) MIN_FEC_MTU else MIN_MTU, MAX_MTU)
            return BridgeTunnelFlags(
                defaultProtocol = proto,
                mtu = clampedMtu,
                latencyFirst = dto.latencyFirst,
                enableIpv6 = dto.enableIpv6,
                multiThread = dto.multiThread,
                enableKcpProxy = dto.enableKcpProxy,
                enableQuicProxy = dto.enableQuicProxy,
                enableUdpFec = dto.enableUdpFec,
                enableUdpFecKcp = dto.enableUdpFecKcp,
                enableUdpFecQuic = dto.enableUdpFecQuic,
                dataCompressAlgo = compress,
                encryptionAlgorithm = encrypt,
                disableP2p = dto.disableP2p,
                disableUdpHolePunching = dto.disableUdpHolePunching,
                disableTcpHolePunching = dto.disableTcpHolePunching,
                disableSymHolePunching = dto.disableSymHolePunching,
            )
        }
    }
}

/** 远程接入桥连接配置。 */
public data class BridgeConfig(
    public val networkName: String,
    public val networkSecret: Secret,
    public val peers: List<String>,
    public val remoteOverlayHost: String,
    public val remotePort: Int,
    public val sniHost: String,
    public val pinnedCertSha256: String,
    public val deviceId: String,
    public val keystoreAlias: String,
    public val tunnelFlags: BridgeTunnelFlags = BridgeTunnelFlags.DEFAULT,
) {
    init {
        require(networkName.isNotBlank()) { "网络标识不能为空" }
        require(peers.isNotEmpty()) { "至少需要一个对等节点" }
        require(remoteOverlayHost.isNotBlank()) { "远端地址不能为空" }
        require(remotePort in 1..65535) { "远端端口超出范围：$remotePort" }
        require(sniHost.isNotBlank()) { "主机名不能为空" }
        require(pinnedCertSha256.length == 64 && pinnedCertSha256.all(::isHexDigit)) {
            "证书指纹必须为 64 位十六进制"
        }
        require(deviceId.isNotBlank()) { "设备标识不能为空" }
        require(keystoreAlias.isNotBlank()) { "密钥别名不能为空" }
    }

    /** 将十六进制指纹转为 32 字节数组。 */
    public fun pinnedFingerprintBytes(): ByteArray = decodeHexBytes(pinnedCertSha256)

    public companion object {
        public const val DEFAULT_OVERLAY_HOST: String = "10.168.126.1"
        public const val DEFAULT_REMOTE_PORT: Int = 18443
        public const val DEFAULT_SNI_HOST: String = "bridge.maipanel.internal"
    }
}

/** 对节点 URI 做空白裁剪、协议小写与尾随斜杠归一化。 */
public fun normalizeBridgePeerUri(raw: String): String {
    val trimmed: String = raw.trim()
    if (trimmed.isEmpty()) return ""
    val sepIdx: Int = trimmed.indexOf("://")
    if (sepIdx <= 0) return trimmed.trimEnd('/')
    val scheme: String = trimmed.substring(0, sepIdx).lowercase()
    val rest: String = trimmed.substring(sepIdx + 3).trimEnd('/')
    return "$scheme://$rest"
}

internal fun isHexDigit(ch: Char): Boolean = ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'

internal fun decodeHexBytes(hex: String): ByteArray {
    require(hex.length % 2 == 0) { "十六进制长度必须为偶数" }
    val out = ByteArray(hex.length / 2)
    for (i in out.indices) {
        val hi: Int = Character.digit(hex[i * 2], 16)
        val lo: Int = Character.digit(hex[i * 2 + 1], 16)
        require(hi >= 0 && lo >= 0) { "包含非法十六进制字符" }
        out[i] = ((hi shl 4) or lo).toByte()
    }
    return out
}

internal fun encodeHexLower(bytes: ByteArray): String {
    val chars = CharArray(bytes.size * 2)
    val digits = "0123456789abcdef"
    for (i in bytes.indices) {
        val v: Int = bytes[i].toInt() and 0xFF
        chars[i * 2] = digits[v ushr 4]
        chars[i * 2 + 1] = digits[v and 0x0F]
    }
    return String(chars)
}
