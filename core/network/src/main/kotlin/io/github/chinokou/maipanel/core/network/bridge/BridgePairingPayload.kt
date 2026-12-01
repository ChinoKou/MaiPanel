package io.github.chinokou.maipanel.core.network.bridge

import io.github.chinokou.maipanel.core.common.security.Secret
import java.io.ByteArrayOutputStream
import java.util.Base64

/** 配对码解码结果。 */
public data class BridgePairingPayload(
    public val networkName: String,
    public val networkSecret: Secret,
    public val certFingerprintSha256: String,
    public val pairToken: Secret,
    public val peers: List<String>,
    public val remoteOverlayHost: String = BridgeConfig.DEFAULT_OVERLAY_HOST,
    public val remotePort: Int = BridgeConfig.DEFAULT_REMOTE_PORT,
    public val sniHost: String = BridgeConfig.DEFAULT_SNI_HOST,
    public val tunnelFlags: BridgeTunnelFlags = BridgeTunnelFlags.DEFAULT,
) {
    /** 将解码后的配对载荷与已绑定的设备信息组合为持久化配置。 */
    public fun toBridgeConfig(
        deviceId: String,
        keystoreAlias: String,
        peersOverride: List<String> = emptyList(),
        tunnelFlagsOverride: BridgeTunnelFlags? = null,
    ): BridgeConfig =
        BridgeConfig(
            networkName = networkName,
            networkSecret = networkSecret,
            peers =
                peersOverride
                    .map(::normalizeBridgePeerUri)
                    .filter(String::isNotEmpty)
                    .distinct()
                    .ifEmpty { peers },
            remoteOverlayHost = remoteOverlayHost,
            remotePort = remotePort,
            sniHost = sniHost,
            pinnedCertSha256 = certFingerprintSha256,
            deviceId = deviceId,
            keystoreAlias = keystoreAlias,
            tunnelFlags = tunnelFlagsOverride ?: tunnelFlags,
        )
}

/** 配对码编解码器。 */
public object BridgePairingCodec {
    private const val PREFIX: String = "MPB1:"
    private const val FLAG_CUSTOM_HOST: Int = 0x01
    private const val FLAG_CUSTOM_PORT: Int = 0x02
    private const val FLAG_CUSTOM_SNI: Int = 0x04
    private const val FLAG_CUSTOM_TUNNEL_FLAGS: Int = 0x08
    private const val ALLOWED_FLAGS: Int =
        FLAG_CUSTOM_HOST or FLAG_CUSTOM_PORT or FLAG_CUSTOM_SNI or FLAG_CUSTOM_TUNNEL_FLAGS

    private val schemeByCode: Map<Int, String> =
        mapOf(
            0x01 to "tcp://",
            0x02 to "wss://",
            0x03 to "https://",
            0x04 to "txt://",
            0x05 to "udp://",
            0x06 to "ws://",
            0x07 to "wg://",
        )
    private val codeByScheme: Map<String, Int> = schemeByCode.entries.associate { (k, v) -> v to k }

    /** 解码配对码文本；格式错误时抛出 [IllegalArgumentException]。 */
    public fun decode(raw: String): BridgePairingPayload {
        val trimmed: String = raw.trim()
        require(trimmed.startsWith(PREFIX)) { "配对码前缀不受支持" }
        val bytes: ByteArray = BridgeBase45.decode(trimmed.removePrefix(PREFIX))
        val reader = ByteReader(bytes)
        val header: Int = reader.readU8()
        val subVersion: Int = (header ushr 4) and 0x0F
        require(subVersion == 0) { "配对码版本不受支持：$subVersion" }
        val flags: Int = header and 0x0F
        require((flags and ALLOWED_FLAGS.inv()) == 0) { "配对码包含未定义标志位" }

        val netIdBytes: ByteArray = reader.readBytes(16)
        val netSecretBytes: ByteArray = reader.readBytes(32)
        val certFpBytes: ByteArray = reader.readBytes(32)
        val pairTokenBytes: ByteArray = reader.readBytes(16)

        val peerCount: Int = reader.readU8()
        require(peerCount in 1..16) { "节点数量不合法：$peerCount" }
        val peers: MutableList<String> = ArrayList(peerCount)
        repeat(peerCount) {
            val schemeCode: Int = reader.readU8()
            val addrLen: Int = reader.readU8()
            require(addrLen > 0) { "节点地址不能为空" }
            val addr: String = reader.readBytes(addrLen).decodeToString()
            val full: String =
                if (schemeCode == 0x00) {
                    addr
                } else {
                    val prefix: String = requireNotNull(schemeByCode[schemeCode]) { "未知节点协议编号：$schemeCode" }
                    "$prefix$addr"
                }
            peers += normalizeBridgePeerUri(full)
        }

        val host: String =
            if ((flags and FLAG_CUSTOM_HOST) != 0) {
                val ipv4: ByteArray = reader.readBytes(4)
                ipv4.joinToString(".") { b -> (b.toInt() and 0xFF).toString() }
            } else {
                BridgeConfig.DEFAULT_OVERLAY_HOST
            }
        val port: Int =
            if ((flags and FLAG_CUSTOM_PORT) != 0) {
                val value: Int = reader.readU16()
                require(value in 1..65535) { "自定义端口超出范围：$value" }
                value
            } else {
                BridgeConfig.DEFAULT_REMOTE_PORT
            }
        val sni: String =
            if ((flags and FLAG_CUSTOM_SNI) != 0) {
                val sniLen: Int = reader.readU8()
                require(sniLen > 0) { "自定义主机名不能为空" }
                reader.readBytes(sniLen).decodeToString()
            } else {
                BridgeConfig.DEFAULT_SNI_HOST
            }
        val tunnelFlags: BridgeTunnelFlags =
            if ((flags and FLAG_CUSTOM_TUNNEL_FLAGS) != 0) {
                BridgeTunnelFlags.fromBinaryBytes(reader.readBytes(BridgeTunnelFlags.BINARY_SIZE_BYTES))
            } else {
                BridgeTunnelFlags.DEFAULT
            }
        require(reader.remaining() == 0) { "配对码包含多余字节" }

        val b64 = Base64.getUrlEncoder().withoutPadding()
        return BridgePairingPayload(
            networkName = "maipanel-${encodeHexLower(netIdBytes)}",
            networkSecret = Secret.of(b64.encodeToString(netSecretBytes)),
            certFingerprintSha256 = encodeHexLower(certFpBytes),
            pairToken = Secret.of(encodeHexLower(pairTokenBytes)),
            peers = peers,
            remoteOverlayHost = host,
            remotePort = port,
            sniHost = sni,
            tunnelFlags = tunnelFlags,
        )
    }

    /** 编码原始参数为配对码文本。 */
    public fun encode(
        netIdBytes: ByteArray,
        netSecretBytes: ByteArray,
        certFpBytes: ByteArray,
        pairTokenBytes: ByteArray,
        peers: List<String>,
        remoteOverlayHost: String = BridgeConfig.DEFAULT_OVERLAY_HOST,
        remotePort: Int = BridgeConfig.DEFAULT_REMOTE_PORT,
        sniHost: String = BridgeConfig.DEFAULT_SNI_HOST,
        tunnelFlags: BridgeTunnelFlags = BridgeTunnelFlags.DEFAULT,
    ): String {
        val normalizedPeers: List<String> = peers.map(::normalizeBridgePeerUri).filter(String::isNotEmpty).distinct()
        require(netIdBytes.size == 16)
        require(netSecretBytes.size == 32)
        require(certFpBytes.size == 32)
        require(pairTokenBytes.size == 16)
        require(normalizedPeers.size in 1..16)
        require(remotePort in 1..65535)

        var flags = 0
        if (remoteOverlayHost != BridgeConfig.DEFAULT_OVERLAY_HOST) flags = flags or FLAG_CUSTOM_HOST
        if (remotePort != BridgeConfig.DEFAULT_REMOTE_PORT) flags = flags or FLAG_CUSTOM_PORT
        if (sniHost != BridgeConfig.DEFAULT_SNI_HOST) flags = flags or FLAG_CUSTOM_SNI
        if (!tunnelFlags.isDefault()) flags = flags or FLAG_CUSTOM_TUNNEL_FLAGS

        val out = ByteArrayOutputStream()
        out.write(flags)
        out.write(netIdBytes)
        out.write(netSecretBytes)
        out.write(certFpBytes)
        out.write(pairTokenBytes)
        out.write(normalizedPeers.size)
        normalizedPeers.forEach { peer ->
            val matched: Map.Entry<String, Int>? = codeByScheme.entries.firstOrNull { (prefix, _) -> peer.startsWith(prefix) }
            if (matched != null) {
                val body: ByteArray = peer.removePrefix(matched.key).encodeToByteArray()
                require(body.size in 1..255)
                out.write(matched.value)
                out.write(body.size)
                out.write(body)
            } else {
                val body: ByteArray = peer.encodeToByteArray()
                require(body.size in 1..255)
                out.write(0x00)
                out.write(body.size)
                out.write(body)
            }
        }
        if ((flags and FLAG_CUSTOM_HOST) != 0) {
            val parts: List<String> = remoteOverlayHost.split('.')
            require(parts.size == 4) { "自定义地址必须为 IPv4" }
            parts.forEach { part ->
                val octet: Int = part.toInt()
                require(octet in 0..255)
                out.write(octet)
            }
        }
        if ((flags and FLAG_CUSTOM_PORT) != 0) {
            out.write((remotePort ushr 8) and 0xFF)
            out.write(remotePort and 0xFF)
        }
        if ((flags and FLAG_CUSTOM_SNI) != 0) {
            val sniBytes: ByteArray = sniHost.encodeToByteArray()
            require(sniBytes.size in 1..255)
            out.write(sniBytes.size)
            out.write(sniBytes)
        }
        if ((flags and FLAG_CUSTOM_TUNNEL_FLAGS) != 0) {
            out.write(tunnelFlags.toBinaryBytes())
        }
        return PREFIX + BridgeBase45.encode(out.toByteArray())
    }

    private class ByteReader(
        private val bytes: ByteArray,
    ) {
        private var pos: Int = 0

        fun remaining(): Int = bytes.size - pos

        fun readU8(): Int {
            require(pos < bytes.size) { "配对码数据不完整" }
            return bytes[pos++].toInt() and 0xFF
        }

        fun readU16(): Int {
            val hi: Int = readU8()
            val lo: Int = readU8()
            return (hi shl 8) or lo
        }

        fun readBytes(length: Int): ByteArray {
            require(length >= 0 && pos + length <= bytes.size) { "配对码数据不完整" }
            val slice: ByteArray = bytes.copyOfRange(pos, pos + length)
            pos += length
            return slice
        }
    }
}
