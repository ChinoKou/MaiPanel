package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.AppUpdateChecker
import io.github.chinokou.maipanel.core.common.update.MirrorProbeResult
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.DefaultUpdateMirrors
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.UpdateMirrorStore
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** 自动更新设置页状态。 */
internal data class UpdateSettingsUiState(
    val autoCheckEnabled: Boolean = true,
    val channel: AppUpdateChannel = AppUpdateChannel.Stable,
    val mirrors: List<UpdateMirror> = emptyList(),
    val probingMirrorIds: Set<String> = emptySet(),
    val probeResults: Map<String, MirrorProbeResult> = emptyMap(),
    val formError: String? = null,
) {
    val probingAny: Boolean
        get() = probingMirrorIds.isNotEmpty()

    val canResetMirrors: Boolean
        get() = mirrors.isNotEmpty() && !matchesBuiltInDefaults(mirrors)
}

/**
 * 自动更新与 GitHub 镜像源管理页面的 ViewModel（docs/ARCHITECTURE.md §8、§11.1）。
 */
@HiltViewModel
internal class UpdateSettingsViewModel
    @Inject
    constructor(
        private val preferencesStore: PreferencesStore,
        private val mirrorStore: UpdateMirrorStore,
        private val checker: AppUpdateChecker,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val probingMirrorIds: MutableStateFlow<Set<String>> = MutableStateFlow(emptySet())
        private val probeResults: MutableStateFlow<Map<String, MirrorProbeResult>> = MutableStateFlow(emptyMap())
        private val formError: MutableStateFlow<String?> = MutableStateFlow(null)
        private val probeClearJobs: ConcurrentHashMap<String, Job> = ConcurrentHashMap()

        private val probeState: StateFlow<Pair<Set<String>, Map<String, MirrorProbeResult>>> =
            combine(probingMirrorIds, probeResults) { probing, results -> probing to results }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.Eagerly,
                    initialValue = emptySet<String>() to emptyMap(),
                )

        val state: StateFlow<UpdateSettingsUiState> =
            combine(
                preferencesStore.preferences,
                mirrorStore.mirrors,
                probeState,
                formError,
            ) {
                prefs: AppPreferences,
                mirrors: List<UpdateMirror>,
                probes: Pair<Set<String>, Map<String, MirrorProbeResult>>,
                error: String?,
                ->
                UpdateSettingsUiState(
                    autoCheckEnabled = prefs.autoCheckUpdatesEnabled,
                    channel = prefs.updateChannel,
                    mirrors = mirrors,
                    probingMirrorIds = probes.first,
                    probeResults = probes.second,
                    formError = error,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UpdateSettingsUiState(),
            )

        fun setAutoCheckEnabled(enabled: Boolean) {
            viewModelScope.launch {
                preferencesStore.update { current -> current.copy(autoCheckUpdatesEnabled = enabled) }
            }
        }

        fun setChannel(channel: AppUpdateChannel) {
            viewModelScope.launch {
                preferencesStore.update { current -> current.copy(updateChannel = channel) }
            }
        }

        fun saveMirror(
            existingId: String?,
            name: String,
            urlPrefix: String,
        ): Boolean {
            val trimmedName: String = name.trim()
            val trimmedPrefix: String = urlPrefix.trim()
            if (trimmedName.isEmpty()) {
                formError.value = "名称不能为空"
                return false
            }
            val isOfficial: Boolean = existingId == UpdateMirror.OFFICIAL_ID
            if (!isOfficial && !trimmedPrefix.startsWith("https://", ignoreCase = true)) {
                formError.value = "镜像地址必须以 https:// 开头"
                return false
            }
            formError.value = null
            viewModelScope.launch {
                val existing: UpdateMirror? = state.value.mirrors.firstOrNull { it.id == existingId }
                val targetId: String = existingId ?: "custom-${UUID.randomUUID().toString().take(8)}"
                val nextSortOrder: Int =
                    existing?.sortOrder ?: ((state.value.mirrors.maxOfOrNull { it.sortOrder } ?: -1) + 1)
                mirrorStore.upsert(
                    UpdateMirror(
                        id = targetId,
                        name = trimmedName,
                        urlPrefix = if (isOfficial) "" else trimmedPrefix,
                        enabled = true,
                        sortOrder = nextSortOrder,
                        builtIn = existing?.builtIn ?: false,
                    ),
                )
                probeClearJobs.remove(targetId)?.cancel()
                probeResults.update { current -> current - targetId }
            }
            return true
        }

        fun deleteMirror(id: String) {
            if (id == UpdateMirror.OFFICIAL_ID) {
                return
            }
            viewModelScope.launch {
                mirrorStore.delete(id)
                probeClearJobs.remove(id)?.cancel()
                probeResults.update { current -> current - id }
                probingMirrorIds.update { current -> current - id }
            }
        }

        fun reorderMirrors(orderedIds: List<String>) {
            if (orderedIds.isEmpty()) {
                return
            }
            viewModelScope.launch {
                mirrorStore.moveOrder(orderedIds)
            }
        }

        fun moveMirrorUp(id: String) {
            moveMirror(id = id, delta = -1)
        }

        fun moveMirrorDown(id: String) {
            moveMirror(id = id, delta = 1)
        }

        fun resetMirrorsToDefaults() {
            viewModelScope.launch {
                mirrorStore.resetToDefaults()
                clearAllProbeTimers()
                probeResults.value = emptyMap()
                probingMirrorIds.value = emptySet()
            }
        }

        /** 并行探测全部镜像源并按返回先后逐条刷新状态与延迟，终态 15 秒后自动消隐。 */
        fun probeAllMirrors() {
            val mirrors: List<UpdateMirror> = state.value.mirrors
            if (mirrors.isEmpty() || probingMirrorIds.value.isNotEmpty()) {
                return
            }
            val channel: AppUpdateChannel = state.value.channel
            clearAllProbeTimers()
            probeResults.value = emptyMap()
            probingMirrorIds.value = mirrors.map(UpdateMirror::id).toSet()
            mirrors.forEach { mirror ->
                launchSingleProbe(mirror = mirror, channel = channel)
            }
        }

        /** 单独探测指定镜像源，终态 15 秒后自动消隐。 */
        fun probeMirror(id: String) {
            if (id in probingMirrorIds.value) {
                return
            }
            val mirror: UpdateMirror = state.value.mirrors.firstOrNull { it.id == id } ?: return
            val channel: AppUpdateChannel = state.value.channel
            probeClearJobs.remove(id)?.cancel()
            probeResults.update { current -> current - id }
            probingMirrorIds.update { current -> current + id }
            launchSingleProbe(mirror = mirror, channel = channel)
        }

        fun clearFormError() {
            formError.value = null
        }

        private fun launchSingleProbe(
            mirror: UpdateMirror,
            channel: AppUpdateChannel,
        ) {
            viewModelScope.launch(dispatchers.io) {
                try {
                    val result: MirrorProbeResult = checker.probeMirror(mirror = mirror, channel = channel)
                    scheduleProbeResultAutoClear(mirror.id)
                    probeResults.update { current -> current + (mirror.id to result) }
                } finally {
                    probingMirrorIds.update { current -> current - mirror.id }
                }
            }
        }

        private fun scheduleProbeResultAutoClear(mirrorId: String) {
            probeClearJobs.remove(mirrorId)?.cancel()
            var scheduledJob: Job? = null
            scheduledJob =
                viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    delay(PROBE_RESULT_TIMEOUT_MS)
                    scheduledJob?.let { job -> probeClearJobs.remove(mirrorId, job) }
                    if (mirrorId !in probingMirrorIds.value) {
                        probeResults.update { current -> current - mirrorId }
                    }
                }
            probeClearJobs[mirrorId] = scheduledJob
        }

        private fun clearAllProbeTimers() {
            val activeJobs: List<Job> = probeClearJobs.values.toList()
            probeClearJobs.clear()
            activeJobs.forEach(Job::cancel)
        }

        private fun moveMirror(
            id: String,
            delta: Int,
        ) {
            val current: List<UpdateMirror> = state.value.mirrors
            val index: Int = current.indexOfFirst { it.id == id }
            val targetIndex: Int = index + delta
            if (index < 0 || targetIndex !in current.indices) {
                return
            }
            val reordered: MutableList<UpdateMirror> = current.toMutableList()
            val moved: UpdateMirror = reordered.removeAt(index)
            reordered.add(targetIndex, moved)
            viewModelScope.launch {
                mirrorStore.moveOrder(reordered.map(UpdateMirror::id))
            }
        }

        internal companion object {
            const val PROBE_RESULT_TIMEOUT_MS: Long = 15_000L
        }
    }

private fun matchesBuiltInDefaults(mirrors: List<UpdateMirror>): Boolean {
    val builtIn: List<UpdateMirror> = DefaultUpdateMirrors.BUILT_IN
    if (mirrors.size != builtIn.size) {
        return false
    }
    return mirrors.indices.all { index ->
        val actual: UpdateMirror = mirrors[index]
        val expected: UpdateMirror = builtIn[index]
        actual.id == expected.id &&
            actual.name == expected.name &&
            actual.urlPrefix == expected.urlPrefix
    }
}
