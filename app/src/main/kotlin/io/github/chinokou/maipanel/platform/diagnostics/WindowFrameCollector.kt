package io.github.chinokou.maipanel.platform.diagnostics

import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapture
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkFrameSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Window 回调只复制指标，排序、分位数与文件编码由工作线程完成。 */
internal class WindowFrameCollector {
    private val thread: HandlerThread = HandlerThread("MaiPanel-FrameMetrics").apply { start() }
    private val handler: Handler = Handler(thread.looper)
    private val lock: Any = Any()
    private val frames: MutableList<BenchmarkFrameSample> = mutableListOf()
    private val listeners: MutableMap<Window, Window.OnFrameMetricsAvailableListener> = linkedMapOf()
    private val observedWindows: MutableSet<String> = linkedSetOf()
    private var droppedReports: Int = 0
    private var omittedSamples: Int = 0
    private var invalidSamples: Int = 0
    private var stopped: Boolean = false

    /** 由主线程登记；Dialog 等新窗口可以在采集期间加入。 */
    fun addWindow(
        window: Window,
        id: String,
    ) {
        check(!stopped)
        check(window !in listeners) { "Window 已登记" }
        val listener =
            Window.OnFrameMetricsAvailableListener { _, frameMetrics, dropped ->
                val metrics: FrameMetrics = requireNotNull(frameMetrics)
                synchronized(lock) {
                    droppedReports += dropped.coerceAtLeast(0)
                    if (frames.size >= MAX_FRAMES) {
                        omittedSamples += 1
                    } else {
                        val sample: BenchmarkFrameSample? = copyFrame(id, metrics)
                        if (sample == null) {
                            invalidSamples += 1
                        } else {
                            frames += sample
                        }
                    }
                }
            }
        listeners[window] = listener
        observedWindows += id
        window.addOnFrameMetricsAvailableListener(listener, handler)
    }

    fun removeWindow(window: Window) {
        listeners.remove(window)?.let(window::removeOnFrameMetricsAvailableListener)
    }

    /** 先注销窗口，再等待专用 Handler 已经排队的回调，最后释放线程。 */
    suspend fun stop(): BenchmarkCapture {
        withContext(Dispatchers.Main.immediate) {
            check(!stopped) { "帧采集已经结束" }
            stopped = true
            listeners.keys.toList().forEach(::removeWindow)
        }
        try {
            suspendCancellableCoroutine { continuation ->
                check(handler.post { if (continuation.isActive) continuation.resume(Unit) })
            }
            return withContext(Dispatchers.Default) {
                synchronized(lock) {
                    BenchmarkCapture(
                        frames = frames.sortedBy { frame -> frame.intendedVsyncNanos },
                        droppedReports = droppedReports,
                        limitations =
                            buildList {
                                add("Windows: ${observedWindows.joinToString()}; Popups without Window handles are excluded.")
                                add("FrameMetrics phases overlap; totalNanos is the platform total.")
                                if (omittedSamples > 0) add("Frame buffer full; omitted samples: $omittedSamples.")
                                if (invalidSamples > 0) add("Invalid required metrics; excluded frames: $invalidSamples.")
                            },
                    )
                }
            }
        } finally {
            thread.quitSafely()
        }
    }
}

/** 无效的必需阶段使该帧不可统计，可选阶段保留明确的缺失原因。 */
internal fun copyFrame(
    windowId: String,
    metrics: FrameMetrics,
): BenchmarkFrameSample? {
    val intended: Long = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
    val input: Long = metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION)
    val animation: Long = metrics.getMetric(FrameMetrics.ANIMATION_DURATION)
    val layout: Long = metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION)
    val draw: Long = metrics.getMetric(FrameMetrics.DRAW_DURATION)
    val sync: Long = metrics.getMetric(FrameMetrics.SYNC_DURATION)
    val command: Long = metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION)
    val total: Long = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
    if (intended <= 0L || total <= 0L || listOf(input, animation, layout, draw, sync, command).any { it < 0L }) {
        return null
    }
    val unavailable: MutableMap<String, String> = linkedMapOf()
    val gpu: Long?
    val deadline: Long?
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        gpu = metrics.getMetric(FrameMetrics.GPU_DURATION).takeIf { duration -> duration >= 0L }
        deadline = metrics.getMetric(FrameMetrics.DEADLINE).takeIf { duration -> duration > 0L }
        if (gpu == null) unavailable["gpuNanos"] = "FrameMetrics did not provide a valid GPU duration."
        if (deadline == null) unavailable["deadlineNanos"] = "FrameMetrics did not provide a valid deadline."
    } else {
        gpu = null
        deadline = null
        unavailable["gpuNanos"] = "GPU_DURATION requires Android API 31."
        unavailable["deadlineNanos"] = "DEADLINE requires Android API 31."
    }
    return BenchmarkFrameSample(
        windowId = windowId,
        intendedVsyncNanos = intended,
        firstDraw = metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L,
        inputNanos = input,
        animationNanos = animation,
        layoutMeasureNanos = layout,
        drawNanos = draw,
        syncNanos = sync,
        commandNanos = command,
        totalNanos = total,
        gpuNanos = gpu,
        deadlineNanos = deadline,
        unavailable = unavailable,
    )
}

private const val MAX_FRAMES: Int = 12_000
