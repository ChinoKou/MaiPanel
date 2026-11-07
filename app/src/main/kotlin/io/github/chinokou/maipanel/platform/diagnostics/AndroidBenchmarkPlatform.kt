package io.github.chinokou.maipanel.platform.diagnostics

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Choreographer
import android.view.Display
import android.view.Window
import android.view.WindowManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.BuildConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapture
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEnvironment
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkMemorySample
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkObservation
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPlatform
import io.github.chinokou.maipanel.core.network.diagnostics.RequestDiagnostics
import io.github.chinokou.maipanel.core.network.diagnostics.RequestDiagnosticsCapture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Activity 只作为弱引用窗口入口；采集与线程仅在运行期间存在。 */
@Singleton
internal class AndroidBenchmarkPlatform
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val requests: RequestDiagnostics,
    ) : BenchmarkPlatform {
        private var activity: WeakReference<Activity> = WeakReference(null)
        private val windows: WeakHashMap<Window, String> = WeakHashMap()
        private var collector: WindowFrameCollector? = null
        private var capturing: Boolean = false
        private var enabled: Boolean = false
        private var keepScreenOn: Boolean = false
        private var originalKeepScreenOn: Boolean = false

        fun attach(activity: Activity) {
            requireMainThread()
            val previous: Activity? = this.activity.get()
            if (previous === activity) return
            if (previous != null && previous !== activity) {
                unregisterWindow(previous.window)
                if (keepScreenOn && !originalKeepScreenOn) previous.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            this.activity = WeakReference(activity)
            registerWindow(activity.window, "main")
            if (keepScreenOn) {
                originalKeepScreenOn = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        fun detach(activity: Activity) {
            requireMainThread()
            if (this.activity.get() === activity) {
                unregisterWindow(activity.window)
                if (keepScreenOn && !originalKeepScreenOn) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                this.activity.clear()
            }
        }

        /** DialogWindowProvider 等所有者在窗口存在期间登记同一个 Window。 */
        fun registerWindow(
            id: String,
            window: Window,
        ): AutoCloseable {
            registerWindow(window, id)
            return AutoCloseable { unregisterWindow(window) }
        }

        fun registerWindow(
            window: Window,
            id: String,
        ) {
            requireMainThread()
            require(id.matches(Regex("[a-z0-9.-]+"))) { "窗口标识只能包含稳定的非敏感名称" }
            val existing: String? = windows[window]
            check(existing == null || existing == id)
            if (existing == null) {
                windows[window] = id
                collector?.addWindow(window, id)
            }
        }

        fun unregisterWindow(window: Window) {
            requireMainThread()
            windows.remove(window)
            collector?.removeWindow(window)
        }

        override fun beginCapture(enabled: Boolean) {
            requireMainThread()
            check(!capturing) { "诊断采集已经开始" }
            check(activity.get() != null) { "诊断采集需要前台 Activity" }
            capturing = true
            this.enabled = enabled
            if (enabled) {
                requests.beginCapture()
                collector =
                    WindowFrameCollector().also { current ->
                        windows.entries.toList().forEach { (window, id) -> current.addWindow(window, id) }
                    }
            }
        }

        override suspend fun endCapture(): BenchmarkCapture {
            val current: WindowFrameCollector? =
                withContext(Dispatchers.Main.immediate) {
                    check(capturing) { "诊断采集尚未开始" }
                    capturing = false
                    collector.also { collector = null }
                }
            if (!enabled) {
                return BenchmarkCapture(limitations = listOf("Collection disabled for the overhead comparison round."))
            }
            enabled = false
            val network: RequestDiagnosticsCapture = requests.endCapture()
            val frames: BenchmarkCapture = requireNotNull(current).stop()
            return frames.copy(
                requests = network.requests,
                limitations =
                    frames.limitations +
                        buildList {
                            add("Typed Retrofit requests only; realtime, raw and file transfers are excluded.")
                            add("Completed requests from this capture are included; unfinished and earlier requests are excluded.")
                            add("Instance codes are locally generated session aliases and contain no server address.")
                            if (network.omittedRequests > 0) add("Request buffer full; omitted: ${network.omittedRequests}.")
                        },
            )
        }

        override fun setKeepScreenOn(enabled: Boolean) {
            requireMainThread()
            if (keepScreenOn == enabled) return
            keepScreenOn = enabled
            activity.get()?.window?.let { window ->
                if (enabled) {
                    originalKeepScreenOn = window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else if (!originalKeepScreenOn) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        override suspend fun environment(
            themeName: String,
            language: String,
        ): BenchmarkEnvironment =
            withContext(Dispatchers.Main.immediate) {
                val observations: MutableMap<String, BenchmarkObservation> = linkedMapOf()
                val resources = context.resources
                val metrics = resources.displayMetrics
                observations["systemRelease"] = observed(requireNotNull(Build.VERSION.RELEASE))
                val abis: List<String> = requireNotNull(Build.SUPPORTED_ABIS).map { abi -> requireNotNull(abi) }
                observations["abis"] = observed(abis.joinToString())
                observations["density"] = observed(metrics.density)
                observations["densityDpi"] = observed(metrics.densityDpi)
                observations["fontScale"] = observed(resources.configuration.fontScale)
                observations["screenWidthPx"] = observed(metrics.widthPixels)
                observations["screenHeightPx"] = observed(metrics.heightPixels)
                observations["orientation"] = observed(resources.configuration.orientation)
                val decor = activity.get()?.window?.decorView
                observations["windowWidthPx"] = decor?.let { observed(it.width) } ?: unavailable("No Activity window.")
                observations["windowHeightPx"] = decor?.let { observed(it.height) } ?: unavailable("No Activity window.")
                val display: Display? = currentDisplay()
                if (display == null) {
                    observations["displayMode"] = unavailable("No attached Activity display.")
                    observations["modeRefreshRateHz"] = unavailable("No attached Activity display.")
                } else {
                    val mode: Display.Mode = display.mode
                    observations["displayMode"] = observed("${mode.modeId}:${mode.physicalWidth}x${mode.physicalHeight}")
                    observations["modeRefreshRateHz"] = observed(mode.refreshRate)
                }
                val periods: List<Long>? = withTimeoutOrNull(REFRESH_SAMPLE_TIMEOUT_MILLIS) { refreshPeriods() }
                observations["observedRefreshPeriodNanos"] = periods
                    ?.takeIf { values -> values.isNotEmpty() }
                    ?.sorted()
                    ?.let { values -> observed(values[values.size / 2]) }
                    ?: unavailable("Choreographer did not supply enough positive frame intervals before timeout.")
                observations["refreshPeriodSource"] =
                    observed(
                        "Choreographer timestamp median; physical panel timing is unavailable.",
                    )
                observations["windowAnimationScale"] = animationScale(Settings.Global.WINDOW_ANIMATION_SCALE)
                observations["transitionAnimationScale"] = animationScale(Settings.Global.TRANSITION_ANIMATION_SCALE)
                observations["animatorDurationScale"] = animationScale(Settings.Global.ANIMATOR_DURATION_SCALE)
                val battery: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level: Int = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale: Int = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                observations["batteryPercent"] =
                    if (level >= 0 && scale > 0) {
                        observed(100.0 * level / scale)
                    } else {
                        unavailable("Battery level is unavailable.")
                    }
                val plugged: Int = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
                observations["charging"] =
                    if (plugged >= 0) {
                        observed(plugged != 0)
                    } else {
                        unavailable("Charging state unavailable.")
                    }
                val power: PowerManager? = context.getSystemService(PowerManager::class.java)
                val missingPower: BenchmarkObservation = unavailable("PowerManager unavailable.")
                observations["powerSaveMode"] = power?.let { observed(it.isPowerSaveMode) } ?: missingPower
                observations["thermalStatus"] = power?.let { observed(it.currentThermalStatus) } ?: missingPower
                BenchmarkEnvironment(
                    manufacturer = requireNotNull(Build.MANUFACTURER),
                    model = requireNotNull(Build.MODEL),
                    apiLevel = Build.VERSION.SDK_INT,
                    appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    codeId = BuildConfig.BENCHMARK_CODE_ID,
                    buildType = BuildConfig.BUILD_TYPE,
                    debuggable = BuildConfig.DEBUG,
                    r8Enabled = BuildConfig.BENCHMARK_R8_ENABLED,
                    theme = themeName,
                    language = language,
                    observations = observations,
                )
            }

        override fun memory(): BenchmarkMemorySample {
            val runtime: Runtime = Runtime.getRuntime()
            val info: Debug.MemoryInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(info)
            val unavailable: MutableMap<String, String> = linkedMapOf()
            val count: Long? = Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull()
            val time: Long? = Debug.getRuntimeStat("art.gc.gc-time")?.toLongOrNull()
            val power: PowerManager? = context.getSystemService(PowerManager::class.java)
            if (count == null) unavailable["gcCount"] = "ART did not provide art.gc.gc-count."
            if (time == null) unavailable["gcTimeMillis"] = "ART did not provide art.gc.gc-time."
            if (power == null) unavailable["thermalStatus"] = "PowerManager is unavailable."
            return BenchmarkMemorySample(
                timeNanos = System.nanoTime(),
                javaUsedBytes = runtime.totalMemory() - runtime.freeMemory(),
                nativeHeapBytes = Debug.getNativeHeapAllocatedSize(),
                pssBytes = info.totalPss.toLong() * 1024L,
                gcCount = count,
                gcTimeMillis = time,
                thermalStatus = power?.currentThermalStatus,
                unavailable = unavailable,
            )
        }

        private fun animationScale(key: String): BenchmarkObservation =
            try {
                observed(Settings.Global.getFloat(context.contentResolver, key))
            } catch (_: Settings.SettingNotFoundException) {
                unavailable("System animation scale is not defined.")
            } catch (_: SecurityException) {
                unavailable("System denied access to animation scale.")
            }

        private fun currentDisplay(): Display? {
            val current: Activity = activity.get() ?: return null
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                current.display
            } else {
                // API 29 没有 Activity.display，使用该版本的窗口显示接口。
                @Suppress("DEPRECATION")
                current.windowManager.defaultDisplay
            }
        }
    }

private fun requireMainThread() {
    check(Looper.myLooper() == Looper.getMainLooper()) { "Window 操作必须在主线程执行" }
}

private fun observed(value: String): BenchmarkObservation = BenchmarkObservation(value = value)

private fun observed(value: Number): BenchmarkObservation = observed(value.toString())

private fun observed(value: Boolean): BenchmarkObservation = observed(value.toString())

private fun unavailable(reason: String): BenchmarkObservation = BenchmarkObservation(unavailableReason = reason)

private suspend fun refreshPeriods(): List<Long> =
    suspendCancellableCoroutine { continuation ->
        val choreographer: Choreographer = Choreographer.getInstance()
        val timestamps: MutableList<Long> = mutableListOf()
        val callback: Choreographer.FrameCallback =
            object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    if (!continuation.isActive) return
                    timestamps += frameTimeNanos
                    if (timestamps.size >= REFRESH_SAMPLE_FRAMES) {
                        continuation.resume(timestamps.zipWithNext { start, end -> end - start }.filter { duration -> duration > 0L })
                    } else {
                        choreographer.postFrameCallback(this)
                    }
                }
            }
        continuation.invokeOnCancellation { choreographer.removeFrameCallback(callback) }
        choreographer.postFrameCallback(callback)
    }

private const val REFRESH_SAMPLE_FRAMES: Int = 13
private const val REFRESH_SAMPLE_TIMEOUT_MILLIS: Long = 2_000L
