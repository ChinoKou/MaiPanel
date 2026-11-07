package io.github.chinokou.maipanel.platform.diagnostics

import android.app.Activity
import android.content.Context
import android.view.FrameMetrics
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.network.diagnostics.RequestDiagnostics
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.FrameMetricsBuilder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class BenchmarkPlatformTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun repeatRunsReleaseWindowListenerAndKeepScreenFlag() =
        runTest {
            val activity = Robolectric.buildActivity(Activity::class.java).setup()
            val current: Activity = activity.get()
            val platform = AndroidBenchmarkPlatform(context, RequestDiagnostics())
            platform.attach(current)
            platform.setKeepScreenOn(true)
            assertTrue(shadowOf(current.window).getFlag(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON))
            platform.beginCapture(true)
            shadowOf(current.window).reportOnFrameMetricsAvailable(frame(), 3)
            val first = platform.endCapture()
            assertEquals(1, first.frames.size)
            assertEquals(3, first.droppedReports)
            shadowOf(current.window).reportOnFrameMetricsAvailable(frame(), 9)
            platform.beginCapture(true)
            shadowOf(current.window).reportOnFrameMetricsAvailable(frame(), 1)
            val second = platform.endCapture()
            assertEquals(1, second.frames.size)
            assertEquals(1, second.droppedReports)
            platform.setKeepScreenOn(false)
            assertFalse(shadowOf(current.window).getFlag(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON))
            platform.detach(current)
            activity.pause().stop().destroy()
        }

    @Test
    fun disabledCollectionHasNoFramesAndDialogRegistrationFollowsItsLifetime() =
        runTest {
            val owner = Robolectric.buildActivity(Activity::class.java).setup()
            val dialogOwner = Robolectric.buildActivity(Activity::class.java).setup()
            val platform = AndroidBenchmarkPlatform(context, RequestDiagnostics())
            platform.attach(owner.get())
            platform.beginCapture(false)
            shadowOf(owner.get().window).reportOnFrameMetricsAvailable(frame(), 4)
            assertTrue(platform.endCapture().frames.isEmpty())
            platform.beginCapture(true)
            val registration = platform.registerWindow("sheet.instance-switcher", dialogOwner.get().window)
            shadowOf(dialogOwner.get().window).reportOnFrameMetricsAvailable(frame())
            registration.close()
            shadowOf(dialogOwner.get().window).reportOnFrameMetricsAvailable(frame())
            val capture = platform.endCapture()
            assertEquals(listOf("sheet.instance-switcher"), capture.frames.map { sample -> sample.windowId })
            platform.detach(owner.get())
            owner.pause().stop().destroy()
            dialogOwner.pause().stop().destroy()
        }

    @Test
    @Config(sdk = [29])
    fun olderApiKeepsUnavailableGpuAndDeadlineSeparateFromValidDurations() {
        val sample = assertNotNull(copyFrame("main", frame()))
        assertEquals(2L, sample.animationNanos)
        assertTrue(sample.totalNanos > 0L)
        assertNull(sample.gpuNanos)
        assertNull(sample.deadlineNanos)
        assertNotNull(sample.unavailable["gpuNanos"])
        assertNotNull(sample.unavailable["deadlineNanos"])
    }

    @Test
    fun invalidRequiredMetricsCannotProduceZeroStatistics() {
        assertNull(copyFrame("main", FrameMetricsBuilder().build()))
    }
}

private fun frame(): FrameMetrics =
    FrameMetricsBuilder()
        .setMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP, 10_000L)
        .setMetric(FrameMetrics.VSYNC_TIMESTAMP, 10_000L)
        .setMetric(FrameMetrics.INPUT_HANDLING_DURATION, 1L)
        .setMetric(FrameMetrics.ANIMATION_DURATION, 2L)
        .setMetric(FrameMetrics.LAYOUT_MEASURE_DURATION, 3L)
        .setMetric(FrameMetrics.DRAW_DURATION, 4L)
        .setMetric(FrameMetrics.SYNC_DURATION, 5L)
        .setMetric(FrameMetrics.COMMAND_ISSUE_DURATION, 6L)
        .setMetric(FrameMetrics.SWAP_BUFFERS_DURATION, 7L)
        .setMetric(FrameMetrics.FIRST_DRAW_FRAME, 1L)
        .build()
