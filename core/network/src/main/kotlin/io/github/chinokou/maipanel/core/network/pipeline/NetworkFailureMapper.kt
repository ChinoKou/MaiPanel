package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/**
 * 把 [IOException] 映射为 [NetworkFailure]（docs/ARCHITECTURE.md §6.4）。
 *
 * 映射沿原因链与压制异常（`suppressed`）查看全部失败节点：多地址主机在一条路由上 TLS 失败、
 * 在另一条路由上连接失败时，最终异常可能只是连接失败，证书结论记录在被压制的异常里。
 * 证书类失败优先于普通连接失败；其余分支保持计划表格的分类。
 */
internal fun mapNetworkFailure(error: IOException): NetworkFailure {
    val failures: List<Throwable> = error.exceptionTree()
    if (failures.any { failure -> failure is SSLPeerUnverifiedException }) {
        return NetworkFailure.UntrustedCertificate
    }
    val certificateFailure: Boolean = failures.any { failure -> failure is CertificateException }
    val sslFailure: Boolean = failures.any { failure -> failure is SSLException }
    if (certificateFailure && sslFailure) {
        return NetworkFailure.UntrustedCertificate
    }
    if (failures.any { failure -> failure is SocketTimeoutException || failure is InterruptedIOException }) {
        return NetworkFailure.Timeout
    }
    if (failures.any { failure -> failure is UnknownHostException }) {
        return NetworkFailure.Dns
    }
    if (failures.any { failure -> failure is SSLException }) {
        return NetworkFailure.TlsHandshake
    }
    return NetworkFailure.Unreachable
}

private const val MAX_EXCEPTION_NODES: Int = 64

/** 按原因与压制异常展开异常树，同一个异常只记录一次，节点数量有上限。 */
private fun Throwable.exceptionTree(): List<Throwable> {
    val failures: MutableList<Throwable> = mutableListOf()
    val pending: ArrayDeque<Throwable> = ArrayDeque()
    val seen: MutableSet<Throwable> = mutableSetOf()
    pending.addLast(this)
    while (pending.isNotEmpty() && failures.size < MAX_EXCEPTION_NODES) {
        val current: Throwable = pending.removeFirst()
        if (!seen.add(current)) {
            continue
        }
        failures += current
        current.cause?.let(pending::addLast)
        current.suppressed.forEach(pending::addLast)
    }
    return failures
}
