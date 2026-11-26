package io.github.chinokou.maipanel.feature.panel.settings.ui.developer

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.LocaleController
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.coreRangeText
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.versionText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 开发者工具页展示状态。 */
internal data class DeveloperToolsUiState(
    val versionText: String = "",
    val coreRangeText: String = "",
    val androidVersionText: String = "",
    val deviceModelText: String = "",
    val primaryAbi: String = "",
    val activeInstanceName: String? = null,
    val themeStyle: ThemeStyle = ThemeStyle.Original,
    val themeMode: ThemeMode = ThemeMode.System,
    val localeTags: List<String> = emptyList(),
    val databaseSizeBytes: Long = 0L,
    val totalStoredRecords: Int = 0,
    val totalLogCount: Int = 0,
    val crashLogCount: Int = 0,
)

/**
 * 开发者工具页的状态与诊断动作管理（docs/ARCHITECTURE.md §11.1、§12）。
 */
@HiltViewModel
internal class DeveloperToolsViewModel
    @Inject
    constructor(
        private val panelLogStore: PanelLogStore,
        private val storageDomainRegistry: StorageDomainRegistry,
        private val profileStore: ProfileStore,
        private val preferencesStore: PreferencesStore,
        private val localeController: LocaleController,
        private val appVersion: AppVersion,
        private val logger: Logger,
        private val alertNotifier: RealtimeAlertNotifier,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<DeveloperToolsUiState> =
            MutableStateFlow(
                DeveloperToolsUiState(
                    versionText = versionText(appVersion),
                    coreRangeText = coreRangeText(),
                    androidVersionText =
                        Build.VERSION.RELEASE
                            ?.takeIf { it.isNotBlank() }
                            ?.let { release -> "Android $release (API ${Build.VERSION.SDK_INT})" }
                            .orEmpty(),
                    deviceModelText =
                        listOfNotNull(Build.MANUFACTURER, Build.MODEL)
                            .filter { it.isNotBlank() }
                            .joinToString(" "),
                    primaryAbi = Build.SUPPORTED_ABIS?.firstOrNull().orEmpty(),
                    localeTags = localeController.current(),
                ),
            )

        val state: StateFlow<DeveloperToolsUiState> = mutableState.asStateFlow()

        init {
            refreshDiagnostics()
            viewModelScope.launch {
                panelLogStore.revision.collect {
                    refreshDiagnostics()
                }
            }
            viewModelScope.launch {
                preferencesStore.preferences.collect { prefs ->
                    mutableState.update { current ->
                        current.copy(
                            themeStyle = prefs.themeStyle,
                            themeMode = prefs.themeMode,
                        )
                    }
                }
            }
        }

        fun refreshDiagnostics() {
            viewModelScope.launch(dispatchers.io) {
                val total: Int = panelLogStore.countTotal()
                val crashes: Int =
                    panelLogStore.countStored(
                        StorageRecordFilter(stateFilter = StorageStateFilters.CRASH_ONLY),
                    )
                val profiles = profileStore.profiles.first()
                val currentId = profileStore.currentProfileId.first()
                val activeName: String? =
                    currentId?.let { id -> profiles.firstOrNull { profile -> profile.id == id }?.displayName }
                val summaries = storageDomainRegistry.listSummaries(profiles, currentId)
                val dbBytes: Long = storageDomainRegistry.databaseSizeBytes()
                val totalRecords: Int = summaries.sumOf { summary -> summary.recordCount }
                mutableState.update { current ->
                    current.copy(
                        activeInstanceName = activeName,
                        databaseSizeBytes = dbBytes,
                        totalStoredRecords = totalRecords,
                        totalLogCount = total,
                        crashLogCount = crashes,
                        localeTags = localeController.current(),
                    )
                }
            }
        }

        /** 向统一提醒路由投递一条真实测试通知，用于检验通知中心收件箱、横幅与系统状态栏通知。 */
        fun sendTestNotification(
            title: String,
            body: String,
            details: String,
        ) {
            val now: Long = System.currentTimeMillis()
            alertNotifier.notify(
                RealtimeAlert(
                    id = "dev-test-$now",
                    channelId = CoreAlertChannels.DEV_TEST,
                    title = title,
                    body = body,
                    timestampEpochMillis = now,
                    sourceModuleId = "developer-tools",
                    importance = AlertImportance.High,
                    systemRoute = SystemNotificationRoutes.PANEL_LOGS,
                    details = details,
                ),
            )
        }

        /** 记录一条带异常调用位置的常规错误日志到面板日志库。 */
        fun recordHandledErrorLog(message: String) {
            val syntheticFailure = IllegalStateException(message)
            logger.error(message, syntheticFailure)
        }
    }
