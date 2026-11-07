package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapture
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEnvironment
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkMemorySample
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPlatform

public class FakeBenchmarkPlatform : BenchmarkPlatform {
    public var capture: BenchmarkCapture = BenchmarkCapture()
    public var environmentValue: BenchmarkEnvironment = BenchmarkTestData.environment()
    public var memoryValue: BenchmarkMemorySample = BenchmarkTestData.memory()
    public val captureStarts: MutableList<Boolean> = mutableListOf()
    public var captureEnds: Int = 0
        private set
    public var keepScreenOnEnabled: Boolean = false
        private set
    public var captureActive: Boolean = false
        private set

    override suspend fun environment(
        themeName: String,
        language: String,
    ): BenchmarkEnvironment = environmentValue.copy(theme = themeName, language = language)

    override fun memory(): BenchmarkMemorySample = memoryValue

    override fun beginCapture(enabled: Boolean) {
        check(!captureActive)
        captureStarts += enabled
        captureActive = true
    }

    override suspend fun endCapture(): BenchmarkCapture {
        check(captureActive)
        captureActive = false
        captureEnds += 1
        return capture
    }

    override fun setKeepScreenOn(enabled: Boolean) {
        keepScreenOnEnabled = enabled
    }
}
