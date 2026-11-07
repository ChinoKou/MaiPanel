package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkWorkloadSource

public class FakeBenchmarkWorkloadSource(
    override val available: Boolean = true,
    override val contentId: String = "test-fixtures",
    public val resources: Map<String, String> = emptyMap(),
) : BenchmarkWorkloadSource {
    override fun read(path: String): String = resources.getValue(path)
}
