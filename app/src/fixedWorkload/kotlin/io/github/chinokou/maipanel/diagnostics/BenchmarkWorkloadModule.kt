package io.github.chinokou.maipanel.diagnostics

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.BuildConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkWorkloadSource
import io.github.chinokou.maipanel.core.testing.Fixtures
import javax.inject.Singleton

/** 固定内容只在测量构建与调试构建装配。 */
@Module
@InstallIn(SingletonComponent::class)
internal object BenchmarkWorkloadModule {
    @Provides
    @Singleton
    fun source(): BenchmarkWorkloadSource = PackagedBenchmarkWorkloadSource()
}

internal class PackagedBenchmarkWorkloadSource : BenchmarkWorkloadSource {
    override val available: Boolean = true
    override val contentId: String = BuildConfig.BENCHMARK_FIXTURE_ID

    override fun read(path: String): String {
        val components: List<String> = path.removeSuffix(".json").split('/')
        require(components.size == 2 && components.all { component -> component.matches(Regex("[a-z0-9-]+")) }) {
            "固定内容路径必须是 domain/name"
        }
        return Fixtures.read(components[0], components[1])
    }
}
