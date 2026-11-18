package io.github.chinokou.maipanel.tools.contractextract

import org.junit.runner.JUnitCore
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val runner = JUnitCore()
    var assumptions = 0
    runner.addListener(
        object : RunListener() {
            override fun testAssumptionFailure(failure: Failure) {
                assumptions++
                println("前置条件未满足 · ${failure.testHeader}")
            }
        },
    )
    val result = runner.run(Class.forName(args.single()))
    result.failures.forEach { println("${it.testHeader} · ${it.message}") }
    println("执行 ${result.runCount} 条，失败 ${result.failureCount} 条，跳过 ${result.ignoreCount + assumptions} 条")
    when {
        result.failures.any {
            it.exception is AssertionError || it.exception is kotlinx.serialization.SerializationException
        } -> {
            exitProcess(
                3,
            )
        }

        !result.wasSuccessful() || result.runCount == 0 || result.ignoreCount + assumptions > 0 -> {
            exitProcess(2)
        }
    }
}
