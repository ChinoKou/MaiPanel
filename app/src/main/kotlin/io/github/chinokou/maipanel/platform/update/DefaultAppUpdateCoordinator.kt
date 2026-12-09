package io.github.chinokou.maipanel.platform.update

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.update.AppUpdateCandidate
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateChecker
import io.github.chinokou.maipanel.core.common.update.AppUpdateCoordinator
import io.github.chinokou.maipanel.core.common.update.AppUpdateInstaller
import io.github.chinokou.maipanel.core.common.update.AppUpdateUiSnapshot
import io.github.chinokou.maipanel.core.common.update.InstallLaunchResult
import io.github.chinokou.maipanel.core.common.update.UpdateDownloadState
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.UpdateMirrorStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.file.Path
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 应用级更新协调实现：统一承接手动检查、启动冷却静默检查、Core 版本联动检查与应用内下载安装。
 */
@Singleton
internal class DefaultAppUpdateCoordinator
    @Inject
    constructor(
        private val checker: AppUpdateChecker,
        private val installer: AppUpdateInstaller,
        private val preferencesStore: PreferencesStore,
        private val mirrorStore: UpdateMirrorStore,
        private val appVersion: AppVersion,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
        private val logger: Logger,
    ) : AppUpdateCoordinator {
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)
        private val mutableSnapshot: MutableStateFlow<AppUpdateUiSnapshot> = MutableStateFlow(AppUpdateUiSnapshot())
        override val snapshot: StateFlow<AppUpdateUiSnapshot> = mutableSnapshot.asStateFlow()

        private var checkJob: Job? = null
        private var downloadJob: Job? = null
        private var lastResultClearJob: Job? = null

        override fun checkManually() {
            if (checkJob?.isActive == true) {
                return
            }
            lastResultClearJob?.cancel()
            lastResultClearJob = null
            checkJob =
                scope.launch {
                    mutableSnapshot.update { it.copy(checking = true, lastResult = null) }
                    val preferences: AppPreferences = preferencesStore.preferences.first()
                    val mirrors: List<UpdateMirror> = mirrorStore.list()
                    val result: AppUpdateCheckResult =
                        checker.check(
                            channel = preferences.updateChannel,
                            currentVersion = appVersion,
                            supportedAbis = installer.supportedAbis,
                            mirrors = mirrors,
                        )
                    recordLastCheckTime()
                    when (result) {
                        is AppUpdateCheckResult.UpdateAvailable -> {
                            mutableSnapshot.update {
                                it.copy(
                                    checking = false,
                                    lastResult = result,
                                    activeCandidate = result.candidate,
                                    showUpdateDialog = true,
                                )
                            }
                        }

                        is AppUpdateCheckResult.UpToDate,
                        is AppUpdateCheckResult.Failed,
                        -> {
                            scheduleLastResultAutoClear()
                            mutableSnapshot.update {
                                it.copy(
                                    checking = false,
                                    lastResult = result,
                                )
                            }
                        }
                    }
                }
        }

        override fun checkSilentlyIfDue() {
            if (checkJob?.isActive == true) {
                return
            }
            checkJob =
                scope.launch {
                    val preferences: AppPreferences = preferencesStore.preferences.first()
                    if (!preferences.autoCheckUpdatesEnabled) {
                        return@launch
                    }
                    val nowMillis: Long = clock.now().toEpochMilli()
                    if (nowMillis - preferences.lastUpdateCheckEpochMillis < AUTO_CHECK_COOLDOWN_MS) {
                        return@launch
                    }
                    val mirrors: List<UpdateMirror> = mirrorStore.list()
                    val result: AppUpdateCheckResult =
                        checker.check(
                            channel = preferences.updateChannel,
                            currentVersion = appVersion,
                            supportedAbis = installer.supportedAbis,
                            mirrors = mirrors,
                        )
                    recordLastCheckTime()
                    if (result is AppUpdateCheckResult.UpdateAvailable) {
                        val candidate: AppUpdateCandidate = result.candidate
                        if (preferences.ignoredUpdateVersion == candidate.versionName) {
                            return@launch
                        }
                        mutableSnapshot.update {
                            it.copy(
                                activeCandidate = candidate,
                                showUpdateDialog = true,
                                lastResult = result,
                            )
                        }
                    } else if (result is AppUpdateCheckResult.Failed) {
                        logger.debug("静默检查更新未获取清单：${result.message}")
                    }
                }
        }

        override suspend fun checkForServerCore(serverCoreVersion: String): AppUpdateCheckResult {
            val preferences: AppPreferences = preferencesStore.preferences.first()
            val mirrors: List<UpdateMirror> = mirrorStore.list()
            return checker.check(
                channel = preferences.updateChannel,
                currentVersion = appVersion,
                supportedAbis = installer.supportedAbis,
                mirrors = mirrors,
                serverCoreVersion = serverCoreVersion,
            )
        }

        override fun presentCandidate(candidate: AppUpdateCandidate) {
            mutableSnapshot.update {
                it.copy(
                    activeCandidate = candidate,
                    showUpdateDialog = true,
                    downloadState = UpdateDownloadState.Idle,
                )
            }
        }

        override fun startDownloadAndInstall(candidate: AppUpdateCandidate) {
            if (downloadJob?.isActive == true) {
                return
            }
            downloadJob =
                scope.launch {
                    val mirrors: List<UpdateMirror> = mirrorStore.list()
                    val destination: Path = installer.updateCacheFile(candidate.selectedAsset.fileName)
                    mutableSnapshot.update {
                        it.copy(
                            activeCandidate = candidate,
                            showUpdateDialog = true,
                            downloadState =
                                UpdateDownloadState.Downloading(
                                    versionName = candidate.versionName,
                                    downloadedBytes = 0L,
                                    totalBytes = candidate.selectedAsset.sizeBytes,
                                ),
                        )
                    }
                    val outcome: ApiResult<Path> =
                        checker.downloadApk(
                            candidate = candidate,
                            mirrors = mirrors,
                            destinationFile = destination,
                            onProgress = { downloaded, total ->
                                mutableSnapshot.update { current ->
                                    current.copy(
                                        downloadState =
                                            UpdateDownloadState.Downloading(
                                                versionName = candidate.versionName,
                                                downloadedBytes = downloaded,
                                                totalBytes = total,
                                            ),
                                    )
                                }
                            },
                        )
                    when (outcome) {
                        is ApiResult.Success -> {
                            mutableSnapshot.update {
                                it.copy(downloadState = UpdateDownloadState.Verifying(candidate.versionName))
                            }
                            launchInstaller(versionName = candidate.versionName, apkPath = outcome.value)
                        }

                        is ApiResult.Failure -> {
                            mutableSnapshot.update {
                                it.copy(
                                    downloadState =
                                        UpdateDownloadState.Failed(
                                            versionName = candidate.versionName,
                                            message = outcome.error.toString(),
                                        ),
                                )
                            }
                        }
                    }
                }
        }

        override fun retryInstallAfterPermission() {
            val waiting: UpdateDownloadState.PermissionRequired =
                mutableSnapshot.value.downloadState as? UpdateDownloadState.PermissionRequired ?: return
            launchInstaller(versionName = waiting.versionName, apkPath = waiting.apkPath)
        }

        override fun openInstallPermissionSettings(): Boolean = installer.openInstallPermissionSettings()

        override fun ignoreVersion(versionName: String) {
            mutableSnapshot.update { it.copy(showUpdateDialog = false) }
            scope.launch {
                preferencesStore.update { current -> current.copy(ignoredUpdateVersion = versionName) }
            }
        }

        override fun dismissDialog() {
            mutableSnapshot.update { it.copy(showUpdateDialog = false) }
        }

        override fun clearLastResult() {
            lastResultClearJob?.cancel()
            lastResultClearJob = null
            mutableSnapshot.update { it.copy(lastResult = null) }
        }

        private fun scheduleLastResultAutoClear() {
            lastResultClearJob?.cancel()
            var scheduled: Job? = null
            scheduled =
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    delay(TRANSIENT_RESULT_TIMEOUT_MS)
                    if (lastResultClearJob === scheduled) {
                        lastResultClearJob = null
                    }
                    mutableSnapshot.update { current ->
                        if (current.lastResult is AppUpdateCheckResult.UpToDate ||
                            current.lastResult is AppUpdateCheckResult.Failed
                        ) {
                            current.copy(lastResult = null)
                        } else {
                            current
                        }
                    }
                }
            lastResultClearJob = scheduled
        }

        private fun launchInstaller(
            versionName: String,
            apkPath: Path,
        ) {
            when (installer.installApk(apkPath)) {
                InstallLaunchResult.Launched -> {
                    mutableSnapshot.update {
                        it.copy(downloadState = UpdateDownloadState.InstallerLaunched(versionName))
                    }
                }

                InstallLaunchResult.PermissionRequired -> {
                    mutableSnapshot.update {
                        it.copy(
                            downloadState =
                                UpdateDownloadState.PermissionRequired(
                                    versionName = versionName,
                                    apkPath = apkPath,
                                ),
                        )
                    }
                }

                InstallLaunchResult.FileMissing -> {
                    mutableSnapshot.update {
                        it.copy(
                            downloadState =
                                UpdateDownloadState.Failed(
                                    versionName = versionName,
                                    message = "安装包文件已被系统清理，请重新下载",
                                ),
                        )
                    }
                }

                InstallLaunchResult.Failed -> {
                    mutableSnapshot.update {
                        it.copy(
                            downloadState =
                                UpdateDownloadState.Failed(
                                    versionName = versionName,
                                    message = "无法调起系统包安装器",
                                ),
                        )
                    }
                }
            }
        }

        private suspend fun recordLastCheckTime() {
            val nowMillis: Long = clock.now().toEpochMilli()
            runCatching {
                preferencesStore.update { current -> current.copy(lastUpdateCheckEpochMillis = nowMillis) }
            }
        }

        private companion object {
            const val AUTO_CHECK_COOLDOWN_MS: Long = 12L * 60L * 60L * 1_000L
            const val TRANSIENT_RESULT_TIMEOUT_MS: Long = 15_000L
        }
    }
