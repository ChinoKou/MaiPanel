package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.update.AppUpdateCandidate
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateChecker
import io.github.chinokou.maipanel.core.common.update.AppUpdateCoordinator
import io.github.chinokou.maipanel.core.common.update.AppUpdateInstaller
import io.github.chinokou.maipanel.core.common.update.AppUpdateUiSnapshot
import io.github.chinokou.maipanel.core.common.update.InstallLaunchResult
import io.github.chinokou.maipanel.core.common.update.MirrorProbeResult
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.data.panel.settings.DefaultUpdateMirrors
import io.github.chinokou.maipanel.core.data.panel.settings.UpdateMirrorStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.file.Path

/** 内存版 [UpdateMirrorStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryUpdateMirrorStore(
    initial: List<UpdateMirror> = DefaultUpdateMirrors.BUILT_IN,
) : UpdateMirrorStore {
    private val state: MutableStateFlow<List<UpdateMirror>> =
        MutableStateFlow(initial.sortedBy { mirror -> mirror.sortOrder })

    override val mirrors: Flow<List<UpdateMirror>> = state.asStateFlow()

    override suspend fun list(): List<UpdateMirror> = state.value

    override suspend fun upsert(mirror: UpdateMirror) {
        state.update { current ->
            (current.filterNot { it.id == mirror.id } + mirror).sortedBy { it.sortOrder }
        }
    }

    override suspend fun setEnabled(
        id: String,
        enabled: Boolean,
    ) {
        state.update { current ->
            current.map { mirror -> if (mirror.id == id) mirror.copy(enabled = enabled) else mirror }
        }
    }

    override suspend fun delete(id: String) {
        require(id != UpdateMirror.OFFICIAL_ID) { "不允许删除 GitHub 官方直连源" }
        state.update { current -> current.filterNot { it.id == id } }
    }

    override suspend fun moveOrder(orderedIds: List<String>) {
        state.update { current ->
            val indexMap: Map<String, Int> = orderedIds.withIndex().associate { (index, id) -> id to index }
            current
                .map { mirror -> mirror.copy(sortOrder = indexMap[mirror.id] ?: mirror.sortOrder) }
                .sortedBy { it.sortOrder }
        }
    }

    override suspend fun resetToDefaults() {
        state.value = DefaultUpdateMirrors.BUILT_IN
    }
}

/** 内存版 [AppUpdateChecker] 测试替身。 */
public class FakeAppUpdateChecker(
    public var nextCheckResult: AppUpdateCheckResult =
        AppUpdateCheckResult.UpToDate(
            channel = AppUpdateChannel.Stable,
            latestVersionName = "0.0.1",
            sourceMirrorName = "GitHub 官方直连",
        ),
    public var nextDownloadResult: ApiResult<Path> =
        ApiResult.Failure(
            ApiError.Network(
                request = RequestSummary(method = "GET", pathTemplate = "test.apk"),
                failure = NetworkFailure.Unreachable,
            ),
        ),
    public var probeResponder: (UpdateMirror, AppUpdateChannel) -> MirrorProbeResult = { mirror, _ ->
        MirrorProbeResult(mirrorId = mirror.id, reachable = true, latencyMillis = 42L)
    },
) : AppUpdateChecker {
    public var checkCallCount: Int = 0
        private set

    override suspend fun check(
        channel: AppUpdateChannel,
        currentVersion: AppVersion,
        supportedAbis: List<String>,
        mirrors: List<UpdateMirror>,
        serverCoreVersion: String?,
    ): AppUpdateCheckResult {
        checkCallCount += 1
        return nextCheckResult
    }

    override suspend fun downloadApk(
        candidate: AppUpdateCandidate,
        mirrors: List<UpdateMirror>,
        destinationFile: Path,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): ApiResult<Path> = nextDownloadResult

    override suspend fun probeMirror(
        mirror: UpdateMirror,
        channel: AppUpdateChannel,
    ): MirrorProbeResult = probeResponder(mirror, channel)
}

/** 内存版 [AppUpdateInstaller] 测试替身。 */
public class FakeAppUpdateInstaller(
    override val supportedAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a"),
    public var canInstall: Boolean = true,
    public var nextInstallResult: InstallLaunchResult = InstallLaunchResult.Launched,
    private val cacheDir: Path = Path.of("build/tmp/fake-update-cache"),
) : AppUpdateInstaller {
    override fun updateCacheFile(fileName: String): Path = cacheDir.resolve(fileName)

    override fun canInstallPackages(): Boolean = canInstall

    override fun openInstallPermissionSettings(): Boolean = true

    override fun installApk(apkPath: Path): InstallLaunchResult =
        if (canInstall) nextInstallResult else InstallLaunchResult.PermissionRequired
}

/** 内存版 [AppUpdateCoordinator] 测试替身。 */
public class FakeAppUpdateCoordinator(
    initial: AppUpdateUiSnapshot = AppUpdateUiSnapshot(),
    public var serverCoreCheckResult: AppUpdateCheckResult =
        AppUpdateCheckResult.UpToDate(
            channel = AppUpdateChannel.Stable,
            latestVersionName = "0.0.1",
            sourceMirrorName = "GitHub 官方直连",
        ),
) : AppUpdateCoordinator {
    public val mutableSnapshot: MutableStateFlow<AppUpdateUiSnapshot> = MutableStateFlow(initial)
    override val snapshot: StateFlow<AppUpdateUiSnapshot> = mutableSnapshot.asStateFlow()

    public var manualCheckCount: Int = 0
        private set

    override fun checkManually() {
        manualCheckCount += 1
    }

    override fun checkSilentlyIfDue(): Unit = Unit

    override suspend fun checkForServerCore(serverCoreVersion: String): AppUpdateCheckResult = serverCoreCheckResult

    override fun presentCandidate(candidate: AppUpdateCandidate) {
        mutableSnapshot.update { it.copy(activeCandidate = candidate, showUpdateDialog = true) }
    }

    override fun startDownloadAndInstall(candidate: AppUpdateCandidate): Unit = Unit

    override fun retryInstallAfterPermission(): Unit = Unit

    override fun openInstallPermissionSettings(): Boolean = true

    override fun ignoreVersion(versionName: String) {
        mutableSnapshot.update { it.copy(showUpdateDialog = false) }
    }

    override fun dismissDialog() {
        mutableSnapshot.update { it.copy(showUpdateDialog = false) }
    }

    override fun clearLastResult() {
        mutableSnapshot.update { it.copy(lastResult = null) }
    }
}
