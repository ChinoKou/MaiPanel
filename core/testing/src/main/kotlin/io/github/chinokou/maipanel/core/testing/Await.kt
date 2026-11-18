package io.github.chinokou.maipanel.core.testing

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

public fun <T : Any> await(
    description: String,
    timeoutMillis: Long = 5_000,
    condition: () -> T?,
): T {
    val deadline = TimeSource.Monotonic.markNow() + timeoutMillis.milliseconds
    while (deadline.hasNotPassedNow()) {
        condition()?.let { value -> return value }
        Thread.sleep(10)
    }
    error("等待超时：$description")
}
