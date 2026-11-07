package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenarioProvider

public class FixedBenchmarkScenarioProvider(
    override val scenarios: List<BenchmarkScenario>,
) : BenchmarkScenarioProvider
