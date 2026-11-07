package io.github.chinokou.maipanel.core.common.diagnostics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 场景输入的来源。 */
@Serializable
public enum class BenchmarkScope(
    public val reportId: String,
) {
    @SerialName("ui-workload")
    UiWorkload("ui-workload"),

    @SerialName("live-session")
    LiveSession("live-session"),
}

/** 就绪事件由实际页面、数据与运动所有者分别提供。 */
@Serializable
public enum class BenchmarkSignalKind {
    TargetLaidOut,
    DataReady,
    SceneSettled,
}

/** 动作参数始终携带目标身份，避免将另一个页面的状态用于当前步骤。 */
@Serializable
public sealed interface BenchmarkActionParameter {
    public val targetId: String

    @Serializable
    public data class Click(
        override val targetId: String,
    ) : BenchmarkActionParameter

    @Serializable
    public data class Navigate(
        override val targetId: String,
    ) : BenchmarkActionParameter

    @Serializable
    public data class Scroll(
        override val targetId: String,
        public val distancePx: Float,
        public val durationMillis: Int,
    ) : BenchmarkActionParameter {
        init {
            require(distancePx.isFinite())
            require(durationMillis > 0)
        }
    }

    @Serializable
    public data class RestoreScroll(
        override val targetId: String,
    ) : BenchmarkActionParameter

    @Serializable
    public data class Window(
        override val targetId: String,
        public val open: Boolean,
    ) : BenchmarkActionParameter

    @Serializable
    public data class Wait(
        override val targetId: String,
    ) : BenchmarkActionParameter
}

/** 每一步明确需要的信号；generation 由运行器为实际执行分配。 */
@Serializable
public data class BenchmarkCompletion(
    public val targetId: String,
    public val signals: Set<BenchmarkSignalKind> = BenchmarkSignalKind.entries.toSet(),
)

@Serializable
public data class BenchmarkStep(
    public val id: String,
    public val actionId: String,
    public val parameter: BenchmarkActionParameter,
    public val completion: BenchmarkCompletion,
    public val timeoutMillis: Long = 10_000L,
) {
    init {
        require(id.isNotBlank() && actionId.isNotBlank())
        require(timeoutMillis > 0L)
        require(parameter.targetId == completion.targetId)
    }
}

/** 登记项由各功能提供，运行器只依赖本协议。 */
@Serializable
public data class BenchmarkScenario(
    public val id: String,
    public val version: Int,
    public val workloadId: String,
    public val scope: BenchmarkScope,
    public val preconditions: List<String> = emptyList(),
    public val prepareSteps: List<BenchmarkStep> = emptyList(),
    public val measureSteps: List<BenchmarkStep>,
    public val restoreSteps: List<BenchmarkStep> = emptyList(),
    public val defaultRounds: Int = 5,
    public val title: String = id,
    public val collectionEnabled: Boolean = true,
    public val externalDriverRequired: Boolean = false,
) {
    init {
        require(id.isNotBlank() && workloadId.isNotBlank())
        require(version > 0 && defaultRounds > 0)
        require(measureSteps.isNotEmpty())
        val allSteps: List<BenchmarkStep> = prepareSteps + measureSteps + restoreSteps
        require(allSteps.map { step -> step.id }.distinct().size == allSteps.size)
    }
}

@Serializable
public data class BenchmarkConfig(
    public val scope: BenchmarkScope = BenchmarkScope.UiWorkload,
    public val scenarioIds: Set<String> = emptySet(),
    public val rounds: Int = 5,
    public val warmupRounds: Int = 1,
    public val themeName: String? = null,
    public val darkTheme: Boolean? = null,
) {
    init {
        require(rounds in 1..20)
        require(warmupRounds in 0..5)
        require(themeName == null || themeName in setOf("Original", "Millennium"))
    }
}

/** 固定内容的读取接口由构建变体提供，不依赖测试运行库。 */
public interface BenchmarkWorkloadSource {
    public val available: Boolean
    public val contentId: String

    public fun read(path: String): String
}

/** 功能模块登记自己的场景，执行器只取得汇总后的协议数据。 */
public interface BenchmarkScenarioProvider {
    public val scenarios: List<BenchmarkScenario>
}
