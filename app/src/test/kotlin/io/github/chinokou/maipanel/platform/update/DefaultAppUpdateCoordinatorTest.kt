package io.github.chinokou.maipanel.platform.update

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateCandidate
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.CoreCompatibilitySummary
import io.github.chinokou.maipanel.core.common.update.UpdateApkAsset
import io.github.chinokou.maipanel.core.common.update.UpdateDownloadState
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeAppUpdateChecker
import io.github.chinokou.maipanel.core.testing.FakeAppUpdateInstaller
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.InMemoryUpdateMirrorStore
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.nio.file.Path
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** [DefaultAppUpdateCoordinator] 手动检查、冷却静默检查与权限引导安装测试。 */
@OptIn(ExperimentalCoroutinesApi::class)
class DefaultAppUpdateCoordinatorTest {
    @Test
    fun manualCheckShowsDialogAndHandlesPermissionThenInstalls() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val candidate =
                AppUpdateCandidate(
                    channel = AppUpdateChannel.Stable,
                    versionName = "0.2.0",
                    versionCode = 203002L,
                    tagName = "v0.2.0",
                    commitSha = "0c9d4b7",
                    publishedAt = "2026-12-09T00:00:00Z",
                    releaseUrl = "https://github.com/ChinoKou/MaiPanel/releases/tag/v0.2.0",
                    releaseNotes = "更新说明",
                    coreCompatibility = CoreCompatibilitySummary(minSupported = "1.3.19", maxSupported = "1.4.5"),
                    selectedAsset =
                        UpdateApkAsset(
                            abi = "arm64-v8a",
                            fileName = "MaiPanel-v0.2.0-arm64-v8a.apk",
                            sha256 = "a".repeat(64),
                            sizeBytes = 1024L,
                            versionCode = 203002L,
                        ),
                    downloadUrl = "https://github.com/ChinoKou/MaiPanel/releases/download/v0.2.0/MaiPanel-v0.2.0-arm64-v8a.apk",
                    officialDownloadUrl = "https://github.com/ChinoKou/MaiPanel/releases/download/v0.2.0/MaiPanel-v0.2.0-arm64-v8a.apk",
                    sourceMirrorId = "official",
                    sourceMirrorName = "GitHub 官方直连",
                )
            val savedPath: Path = Path.of("build/tmp/fake-update-cache/MaiPanel-v0.2.0-arm64-v8a.apk")
            val checker =
                FakeAppUpdateChecker(
                    nextCheckResult = AppUpdateCheckResult.UpdateAvailable(candidate),
                    nextDownloadResult = ApiResult.Success(savedPath),
                )
            val installer = FakeAppUpdateInstaller(canInstall = false)
            val prefs = InMemoryPreferencesStore()
            val coordinator =
                DefaultAppUpdateCoordinator(
                    checker = checker,
                    installer = installer,
                    preferencesStore = prefs,
                    mirrorStore = InMemoryUpdateMirrorStore(),
                    appVersion = AppVersion(name = "0.0.1", code = 1992L),
                    clock = FakeClock(Instant.ofEpochMilli(100_000_000L)),
                    dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher),
                    logger = RecordingLogger(),
                )

            coordinator.checkManually()
            advanceUntilIdle()
            assertTrue(coordinator.snapshot.value.showUpdateDialog)
            assertEquals(
                "0.2.0",
                coordinator.snapshot.value.activeCandidate
                    ?.versionName,
            )

            coordinator.startDownloadAndInstall(candidate)
            advanceUntilIdle()
            assertIs<UpdateDownloadState.PermissionRequired>(coordinator.snapshot.value.downloadState)

            installer.canInstall = true
            coordinator.retryInstallAfterPermission()
            assertIs<UpdateDownloadState.InstallerLaunched>(coordinator.snapshot.value.downloadState)

            coordinator.ignoreVersion("0.2.0")
            advanceUntilIdle()
            assertFalse(coordinator.snapshot.value.showUpdateDialog)
        }
}
