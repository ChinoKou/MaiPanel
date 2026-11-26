package io.github.chinokou.maipanel.feature.panel.settings.ui.developer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException

/** 崩溃演练分组，用于清晰区分触发线程与崩溃机制。 */
internal enum class CrashScenarioGroup {
    MainThread,
    ConcurrencyAndRuntime,
    ComposeRendering,
}

/**
 * 真实崩溃演练场景清单。
 *
 * 每一项均会触发真实进程崩溃，用于验证未捕获异常落盘、异常链脱敏与冷启动崩溃通知归档。
 */
internal enum class CrashScenario(
    val id: String,
    val group: CrashScenarioGroup,
    val exceptionTag: String,
) {
    /** 主线程直接触发空指针异常。 */
    MainThreadNullPointer(
        id = "main-npe",
        group = CrashScenarioGroup.MainThread,
        exceptionTag = "NullPointerException",
    ),

    /** 主线程触发悬空状态不变量违约。 */
    MainThreadIllegalState(
        id = "main-illegal-state",
        group = CrashScenarioGroup.MainThread,
        exceptionTag = "IllegalStateException",
    ),

    /** 主线程命中悬空未实现调用路径。 */
    MainThreadUnsupportedOperation(
        id = "main-unsupported",
        group = CrashScenarioGroup.MainThread,
        exceptionTag = "UnsupportedOperationException",
    ),

    /** 主线程抛出三层嵌套原因链异常。 */
    NestedCauseChain(
        id = "main-nested-cause",
        group = CrashScenarioGroup.MainThread,
        exceptionTag = "3-Layer Cause Chain",
    ),

    /** 独立原生后台线程抛出未捕获异常。 */
    BackgroundThreadUncaught(
        id = "worker-thread",
        group = CrashScenarioGroup.ConcurrencyAndRuntime,
        exceptionTag = "Worker Thread",
    ),

    /** 无异常处理器协程抛出未捕获异常。 */
    UnsupervisedCoroutineUncaught(
        id = "unsupervised-coroutine",
        group = CrashScenarioGroup.ConcurrencyAndRuntime,
        exceptionTag = "CoroutineScope",
    ),

    /** 无限递归耗尽调用帧触发 JVM Error。 */
    InfiniteRecursionError(
        id = "stack-overflow",
        group = CrashScenarioGroup.ConcurrencyAndRuntime,
        exceptionTag = "StackOverflowError",
    ),

    /** 在 Compose 界面组合阶段直接抛出未捕获异常。 */
    ComposeCompositionCrash(
        id = "compose-composition",
        group = CrashScenarioGroup.ComposeRendering,
        exceptionTag = "Compose Phase",
    ),
}

/** 真实崩溃触发执行器；除组合阶段场景外均直接执行对应异常路径。 */
internal object CrashLabExecutor {
    fun execute(scenario: CrashScenario) {
        when (scenario) {
            CrashScenario.MainThreadNullPointer -> {
                throw NullPointerException("CrashLab: intentional NullPointerException on main thread")
            }

            CrashScenario.MainThreadIllegalState -> {
                error("CrashLab: intentional dangling state invariant violation on main thread")
            }

            CrashScenario.MainThreadUnsupportedOperation -> {
                throw UnsupportedOperationException("CrashLab: intentional unimplemented path invocation")
            }

            CrashScenario.NestedCauseChain -> {
                val rootCause = IOException("CrashLab: root I/O failure")
                val midCause = IllegalStateException("CrashLab: intermediate state corruption", rootCause)
                throw RuntimeException("CrashLab: top-level chained failure", midCause)
            }

            CrashScenario.BackgroundThreadUncaught -> {
                val worker =
                    Thread(
                        {
                            throw RuntimeException("CrashLab: intentional uncaught exception on worker thread")
                        },
                        "maipanel-crash-lab-worker",
                    )
                worker.start()
            }

            CrashScenario.UnsupervisedCoroutineUncaught -> {
                val scope = CoroutineScope(Job() + Dispatchers.Default)
                scope.launch {
                    error("CrashLab: intentional uncaught exception in unsupervised coroutine")
                }
            }

            CrashScenario.InfiniteRecursionError -> {
                recurseUnbounded(0)
            }

            CrashScenario.ComposeCompositionCrash -> {
                error("CrashLab: intentional uncaught exception during Compose composition")
            }
        }
    }

    private fun recurseUnbounded(depth: Int): Int {
        val next = recurseUnbounded(depth + 1)
        return next + 1
    }
}
