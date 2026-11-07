package io.github.chinokou.maipanel.core.network.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkRequestEvent

/** 只在用户运行诊断时记录类型化请求，轮次结束后的迟到结果不会进入下一轮。 */
public class RequestDiagnostics {
    private val lock: Any = Any()
    private var generation: Long = 0L
    private var activeGeneration: Long? = null
    private val requests: MutableList<BenchmarkRequestEvent> = mutableListOf()
    private var omitted: Int = 0

    public fun beginCapture() {
        synchronized(lock) {
            check(activeGeneration == null) { "请求采集已经开始" }
            generation += 1L
            activeGeneration = generation
            requests.clear()
            omitted = 0
        }
    }

    public fun endCapture(): RequestDiagnosticsCapture =
        synchronized(lock) {
            check(activeGeneration != null) { "请求采集尚未开始" }
            activeGeneration = null
            RequestDiagnosticsCapture(requests.toList(), omitted).also {
                requests.clear()
                omitted = 0
            }
        }

    internal fun token(): Long? = synchronized(lock) { activeGeneration }

    internal fun record(
        token: Long?,
        event: BenchmarkRequestEvent,
    ) {
        if (token == null) return
        synchronized(lock) {
            if (activeGeneration != token) return
            if (requests.size < MAX_REQUESTS) {
                requests += event
            } else {
                omitted += 1
            }
        }
    }
}

public data class RequestDiagnosticsCapture(
    public val requests: List<BenchmarkRequestEvent>,
    public val omittedRequests: Int,
)

private const val MAX_REQUESTS: Int = 10_000
