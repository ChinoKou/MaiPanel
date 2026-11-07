package io.github.chinokou.maipanel.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPlatform
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportExporter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportStore
import io.github.chinokou.maipanel.core.network.diagnostics.RequestDiagnostics
import io.github.chinokou.maipanel.platform.diagnostics.AndroidBenchmarkPlatform
import io.github.chinokou.maipanel.platform.diagnostics.AndroidBenchmarkReportExporter
import io.github.chinokou.maipanel.platform.diagnostics.AndroidBenchmarkReportStore
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DiagnosticsPlatformModule {
    @Binds
    abstract fun platform(implementation: AndroidBenchmarkPlatform): BenchmarkPlatform

    @Binds
    abstract fun reports(implementation: AndroidBenchmarkReportStore): BenchmarkReportStore

    @Binds
    abstract fun exporter(implementation: AndroidBenchmarkReportExporter): BenchmarkReportExporter

    companion object {
        @Provides
        @Singleton
        fun requests(): RequestDiagnostics = RequestDiagnostics()
    }
}
