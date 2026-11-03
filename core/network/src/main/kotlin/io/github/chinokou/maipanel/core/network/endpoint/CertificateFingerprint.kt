package io.github.chinokou.maipanel.core.network.endpoint

/**
 * 证书指纹的显示文字：大写十六进制、冒号分隔（docs/ARCHITECTURE.md §6.7 第 3 条）。
 *
 * 指纹是叶证书 DER 的 SHA-256，[TrustPolicy.PinnedCertificate] 与证书探测共用同一口径。
 */
public fun certificateFingerprintText(sha256: ByteArray): String =
    sha256.joinToString(separator = ":") { byte -> "%02X".format(byte.toInt() and 0xFF) }
