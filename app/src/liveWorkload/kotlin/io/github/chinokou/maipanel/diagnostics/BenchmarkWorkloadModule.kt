package io.github.chinokou.maipanel.diagnostics

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkWorkloadSource
import javax.inject.Singleton

/** 产品构建提供当前实例诊断，固定内容资源不进入产品包。 */
@Module
@InstallIn(SingletonComponent::class)
internal object BenchmarkWorkloadModule {
    @Provides
    @Singleton
    fun source(): BenchmarkWorkloadSource = LiveBenchmarkWorkloadSource()
}

internal class LiveBenchmarkWorkloadSource : BenchmarkWorkloadSource {
    override val available: Boolean = false
    override val contentId: String = "unavailable"

    override fun read(path: String): String = error("当前构建未提供固定内容负载")
}
