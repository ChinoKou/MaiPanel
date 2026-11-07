package io.github.chinokou.maipanel.core.ui.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEvent
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEventKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStep
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/** 当前动作的确认请求；每次执行取得独立 generation，确认只接受动作被实际接受后的事件。 */
public data class BenchmarkInvocationState(
    public val generation: Long,
    public val targetId: String,
    public val acceptedAtNanos: Long,
    public val actionFinished: Boolean = false,
)

/** 页面动作的本次调用。accept 中执行与手动操作相同的同步回调。 */
public class BenchmarkInvocation internal constructor(
    public val generation: Long,
    private val registry: BenchmarkActionRegistry,
) {
    public fun accept(action: () -> Unit = {}) {
        action()
        registry.accept(generation)
    }

    /** 滚动、面板等运动所有者可以在请求完成后提供自己的完成确认。 */
    public fun signal(kind: BenchmarkSignalKind) {
        registry.signal(generation, kind)
    }

    /** 运动所有者记录实际起终点与消费距离。 */
    public fun metadata(values: Map<String, String>) {
        registry.recordMetadata(generation, values)
    }
}

/** 登记项退出组合后关闭，释放的旧句柄不会删除后续新登记。 */
public fun interface BenchmarkRegistration : AutoCloseable {
    override fun close()
}

/** 页面只提供计数、范围和数据状态，不包含业务正文或连接信息。 */
public data class BenchmarkDataSnapshot(
    public val ready: Boolean,
    public val metadata: Map<String, String> = emptyMap(),
    public val failureReason: String? = null,
)

public interface BenchmarkDataRegistration : AutoCloseable {
    public fun update(snapshot: BenchmarkDataSnapshot)

    override fun close()
}

/**
 * 由实际页面登记动作与确认。所有访问在界面调度器上串行，外层 Mutex 保证完整步骤不会交叉。
 *
 * ReadySignal 保留实际发出时间；布尔缓存不能给新动作提供确认。
 */
public class BenchmarkActionRegistry(
    public val nanoTime: () -> Long = System::nanoTime,
) {
    private data class Action(
        val token: Long,
        val handler: suspend (BenchmarkActionParameter, BenchmarkInvocation) -> Unit,
    )

    private val actions: MutableMap<String, MutableList<Action>> = mutableMapOf()
    private var nextToken: Long = 0L
    private var generation: Long = 0L
    private var currentStep: BenchmarkStep? = null
    private val mutex: Mutex = Mutex()
    private val restorations: MutableMap<String, suspend () -> Unit> = linkedMapOf()
    private val stepMetadata: MutableMap<String, String> = mutableMapOf()
    private val mutableInvocation: MutableStateFlow<BenchmarkInvocationState?> = MutableStateFlow(null)
    private val mutableEvents: MutableStateFlow<List<BenchmarkEvent>> = MutableStateFlow(emptyList())
    private val availableActions: MutableStateFlow<Set<String>> = MutableStateFlow(emptySet())
    private val mutableData: MutableStateFlow<Map<String, Map<String, BenchmarkDataSnapshot>>> = MutableStateFlow(emptyMap())
    private val dataTokens: MutableMap<Pair<String, String>, Long> = mutableMapOf()
    public val data: StateFlow<Map<String, Map<String, BenchmarkDataSnapshot>>> = mutableData.asStateFlow()

    public val invocation: StateFlow<BenchmarkInvocationState?> = mutableInvocation.asStateFlow()
    public var lastFailedStep: BenchmarkStepResult? = null
        private set

    public fun register(
        actionId: String,
        handler: suspend (BenchmarkActionParameter, BenchmarkInvocation) -> Unit,
    ): BenchmarkRegistration {
        require(actionId.isNotBlank())
        val token: Long = ++nextToken
        actions.getOrPut(actionId) { mutableListOf() }.add(Action(token, handler))
        availableActions.value = actions.keys.toSet()
        return BenchmarkRegistration {
            actions[actionId]?.let { registered ->
                registered.removeAll { action -> action.token == token }
                if (registered.isEmpty()) actions.remove(actionId)
                availableActions.value = actions.keys.toSet()
            }
        }
    }

    public fun hasAction(actionId: String): Boolean = actions[actionId]?.isNotEmpty() == true

    /** 每次运行保存第一次修改前的位置，后续页面重组保持同一恢复依据。 */
    public fun rememberRestoration(
        id: String,
        restore: suspend () -> Unit,
    ): Boolean = restorations.putIfAbsent(id, restore) == null

    public suspend fun restoreChanges() {
        val saved: List<suspend () -> Unit> = restorations.values.toList().reversed()
        try {
            saved.forEach { restore -> restore() }
        } finally {
            restorations.clear()
        }
    }

    internal fun recordMetadata(
        generation: Long,
        values: Map<String, String>,
    ) {
        if (mutableInvocation.value?.generation == generation) stepMetadata.putAll(values)
    }

    /** 等待场景装配的实际登记，超时由调用方的准备阶段处理。 */
    public suspend fun awaitAction(actionId: String) {
        availableActions.first { actions -> actionId in actions }
    }

    public fun updateData(
        targetId: String,
        producerId: String,
        snapshot: BenchmarkDataSnapshot?,
    ) {
        mutableData.update { targets ->
            val producers: Map<String, BenchmarkDataSnapshot> =
                targets[targetId].orEmpty().toMutableMap().apply {
                    if (snapshot == null) remove(producerId) else put(producerId, snapshot)
                }
            if (producers.isEmpty()) targets - targetId else targets + (targetId to producers)
        }
    }

    public fun dataRegistration(
        targetId: String,
        producerId: String,
    ): BenchmarkDataRegistration {
        val token: Long = ++nextToken
        val key: Pair<String, String> = targetId to producerId
        return object : BenchmarkDataRegistration {
            override fun update(snapshot: BenchmarkDataSnapshot) {
                if ((dataTokens[key] ?: 0L) > token) return
                dataTokens[key] = token
                updateData(targetId, producerId, snapshot)
            }

            override fun close() {
                if (dataTokens[key] == token) {
                    dataTokens.remove(key)
                    updateData(targetId, producerId, null)
                }
            }
        }
    }

    public fun contentMetadata(targetId: String): Map<String, String> =
        mutableData.value[targetId]
            .orEmpty()
            .flatMap { (producer, snapshot) ->
                snapshot.metadata.map { (key, value) -> "$producer.$key" to value }
            }.toMap()

    public suspend fun execute(step: BenchmarkStep): BenchmarkStepResult =
        mutex.withLock {
            val action: Action? = actions[step.actionId]?.lastOrNull()
            val start: Long = nanoTime()
            val currentGeneration: Long = ++generation
            if (action == null) {
                return@withLock BenchmarkStepResult(
                    step.id,
                    step.actionId,
                    step.completion.targetId,
                    currentGeneration,
                    BenchmarkStatus.Unavailable,
                    start,
                    nanoTime(),
                    reason = "动作尚未登记：${step.actionId}",
                )
            }
            currentStep = step
            lastFailedStep = null
            stepMetadata.clear()
            mutableEvents.value = listOf(event(BenchmarkEventKind.ActionStarted, currentGeneration))
            var status: BenchmarkStatus = BenchmarkStatus.Completed
            var reason: String? = null
            try {
                withTimeout(step.timeoutMillis) {
                    action.handler(step.parameter, BenchmarkInvocation(currentGeneration, this@BenchmarkActionRegistry))
                    val accepted: BenchmarkInvocationState = checkNotNull(mutableInvocation.value) { "动作没有确认接受：${step.actionId}" }
                    check(accepted.generation == currentGeneration)
                    mutableInvocation.value = accepted.copy(actionFinished = true)
                    mutableEvents.first { events ->
                        step.completion.signals.all { expected ->
                            events.any { signal ->
                                signal.generation == currentGeneration && signal.kind == BenchmarkEventKind.ReadySignal &&
                                    signal.signal == expected && signal.timeNanos >= accepted.acceptedAtNanos
                            }
                        }
                    }
                    append(event(BenchmarkEventKind.ActionCompleted, currentGeneration))
                    val failure: String? =
                        mutableData.value[step.completion.targetId]?.values?.firstNotNullOfOrNull { snapshot ->
                            snapshot.failureReason
                        }
                    if (failure != null) {
                        status = BenchmarkStatus.Failed
                        reason = failure
                    }
                }
            } catch (timeout: TimeoutCancellationException) {
                status = BenchmarkStatus.Failed
                reason = "等待动作或目标就绪超时：${step.actionId}"
            } catch (cancelled: CancellationException) {
                status = BenchmarkStatus.Cancelled
                reason = "动作已取消"
            } catch (failure: RuntimeException) {
                lastFailedStep =
                    BenchmarkStepResult(
                        stepId = step.id,
                        actionId = step.actionId,
                        targetId = step.completion.targetId,
                        generation = currentGeneration,
                        status = BenchmarkStatus.Failed,
                        startNanos = start,
                        endNanos = nanoTime(),
                        events = mutableEvents.value,
                        reason = "动作发生内部错误：${failure.javaClass.simpleName}",
                        metadata = stepMetadata.toMap(),
                    )
                throw failure
            } finally {
                mutableInvocation.value = null
                currentStep = null
            }
            BenchmarkStepResult(
                step.id,
                step.actionId,
                step.completion.targetId,
                currentGeneration,
                status,
                start,
                nanoTime(),
                mutableEvents.value,
                reason = reason,
                metadata = stepMetadata.toMap(),
            )
        }

    internal fun accept(generation: Long) {
        check(currentStep != null && this.generation == generation)
        check(mutableInvocation.value == null) { "同一动作只能确认接受一次" }
        val acceptedAt: Long = nanoTime()
        val target: String = checkNotNull(currentStep).completion.targetId
        mutableInvocation.value = BenchmarkInvocationState(generation, target, acceptedAt)
        append(event(BenchmarkEventKind.ActionAccepted, generation, acceptedAt))
    }

    public fun signal(
        generation: Long,
        kind: BenchmarkSignalKind,
    ) {
        val invocation: BenchmarkInvocationState = mutableInvocation.value ?: return
        if (invocation.generation != generation) return
        if (mutableEvents.value.any { event -> event.signal == kind && event.generation == generation }) return
        append(event(BenchmarkEventKind.ReadySignal, generation, signal = kind))
    }

    private fun event(
        kind: BenchmarkEventKind,
        generation: Long,
        timeNanos: Long = nanoTime(),
        signal: BenchmarkSignalKind? = null,
    ): BenchmarkEvent =
        BenchmarkEvent(
            stepId = checkNotNull(currentStep).id,
            targetId = checkNotNull(currentStep).completion.targetId,
            generation = generation,
            timeNanos = timeNanos,
            kind = kind,
            signal = signal,
        )

    private fun append(event: BenchmarkEvent) {
        mutableEvents.update { events -> (events + event).takeLast(64) }
    }
}
