package io.github.chinokou.maipanel.core.common.update

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.result.ApiResult
import kotlinx.coroutines.flow.StateFlow
import java.nio.file.Path

/** 应用更新订阅通道。 */
public enum class AppUpdateChannel {
    /** 正式发布通道。 */
    Stable,

    /** 每日预发布通道。 */
    Nightly,
}

/**
 * GitHub Release 下载与检查源配置。
 *
 * [urlPrefix] 为空串表示官方直连（`https://github.com/...`），非空时为 HTTPS 代理前缀
 * （例如 `https://gh-proxy.com/`），请求目标 URL 会直接拼接在其后。
 */
public data class UpdateMirror(
    public val id: String,
    public val name: String,
    public val urlPrefix: String,
    public val enabled: Boolean = true,
    public val sortOrder: Int = 0,
    public val builtIn: Boolean = false,
) {
    /** 是否为 GitHub 官方直连源。 */
    public val isOfficial: Boolean
        get() = urlPrefix.isBlank()

    /** 将原始 GitHub HTTPS 地址改写为当前源的实际请求地址。 */
    public fun rewriteUrl(githubUrl: String): String {
        val trimmedPrefix: String = urlPrefix.trim()
        if (trimmedPrefix.isEmpty()) {
            return githubUrl
        }
        val normalizedPrefix: String = if (trimmedPrefix.endsWith("/")) trimmedPrefix else "$trimmedPrefix/"
        return normalizedPrefix + githubUrl
    }

    public companion object {
        public const val OFFICIAL_ID: String = "official"
    }
}

/** 面向展示层的 Core 兼容规则摘要，避免界面层引用 contract 类型。 */
public data class CoreCompatibilitySummary(
    public val minSupported: String,
    public val maxSupported: String,
    public val excludedVersions: List<String> = emptyList(),
) {
    /** 格式化范围文本（不含排除项后缀）。 */
    public fun rangeText(): String =
        if (minSupported == maxSupported) {
            minSupported
        } else {
            "$minSupported – $maxSupported"
        }
}

/** 单个可下载 APK 产物描述。 */
public data class UpdateApkAsset(
    public val abi: String,
    public val fileName: String,
    public val sha256: String,
    public val sizeBytes: Long,
    public val versionCode: Long = 0L,
)

/** 检查到的可用新版本信息。 */
public data class AppUpdateCandidate(
    public val channel: AppUpdateChannel,
    public val versionName: String,
    public val versionCode: Long,
    public val tagName: String,
    public val commitSha: String,
    public val publishedAt: String,
    public val releaseUrl: String,
    public val releaseNotes: String,
    public val coreCompatibility: CoreCompatibilitySummary,
    public val selectedAsset: UpdateApkAsset,
    public val downloadUrl: String,
    public val officialDownloadUrl: String,
    public val sourceMirrorId: String,
    public val sourceMirrorName: String,
    /** 若本次检查携带了当前实例 Core 版本，标明该新版本是否覆盖该 Core 版本。 */
    public val coversServerCoreVersion: Boolean? = null,
)

/** 更新检查结果。 */
public sealed interface AppUpdateCheckResult {
    /** 当前已是最新可用版本。 */
    public data class UpToDate(
        public val channel: AppUpdateChannel,
        public val latestVersionName: String,
        public val sourceMirrorName: String,
    ) : AppUpdateCheckResult

    /** 发现更新版本。 */
    public data class UpdateAvailable(
        public val candidate: AppUpdateCandidate,
    ) : AppUpdateCheckResult

    /** 检查失败（网络不可达、全部源超时或清单无效）。 */
    public data class Failed(
        public val message: String,
        public val detail: String? = null,
    ) : AppUpdateCheckResult
}

/** 应用内下载与安装流程状态。 */
public sealed interface UpdateDownloadState {
    /** 空闲。 */
    public data object Idle : UpdateDownloadState

    /** 正在流式下载 APK。 */
    public data class Downloading(
        public val versionName: String,
        public val downloadedBytes: Long,
        public val totalBytes: Long,
    ) : UpdateDownloadState

    /** 正在核对 SHA-256 校验值。 */
    public data class Verifying(
        public val versionName: String,
    ) : UpdateDownloadState

    /** 已完成校验并等待用户授予安装未知应用权限。 */
    public data class PermissionRequired(
        public val versionName: String,
        public val apkPath: Path,
    ) : UpdateDownloadState

    /** 已成功拉起系统安装器。 */
    public data class InstallerLaunched(
        public val versionName: String,
    ) : UpdateDownloadState

    /** 下载、校验或拉起安装失败。 */
    public data class Failed(
        public val versionName: String,
        public val message: String,
    ) : UpdateDownloadState
}

/** 镜像源可用性探测结果（用于设置页批量测速）。 */
public data class MirrorProbeResult(
    public val mirrorId: String,
    public val reachable: Boolean,
    public val latencyMillis: Long? = null,
    public val errorMessage: String? = null,
)

/** 拉起系统 APK 安装器的结果。 */
public enum class InstallLaunchResult {
    /** 已成功调起系统包安装器。 */
    Launched,

    /** 系统尚未授予本应用“安装未知应用”权限。 */
    PermissionRequired,

    /** 待安装的 APK 文件不存在。 */
    FileMissing,

    /** 调起安装器失败。 */
    Failed,
}

/** 独立于实例会话的 GitHub Release 检查与下载客户端接口。 */
public interface AppUpdateChecker {
    /** 检查指定通道是否有新版本；支持多源短超时竞速与自动切换。 */
    public suspend fun check(
        channel: AppUpdateChannel,
        currentVersion: AppVersion,
        supportedAbis: List<String>,
        mirrors: List<UpdateMirror>,
        serverCoreVersion: String? = null,
    ): AppUpdateCheckResult

    /** 下载目标 APK 至本地路径，并在落盘完成后强制校验 SHA-256。 */
    public suspend fun downloadApk(
        candidate: AppUpdateCandidate,
        mirrors: List<UpdateMirror>,
        destinationFile: Path,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): ApiResult<Path>

    /** 对单个镜像源探测指定通道 manifest 的可达性与响应耗时。 */
    public suspend fun probeMirror(
        mirror: UpdateMirror,
        channel: AppUpdateChannel,
    ): MirrorProbeResult
}

/** Android 平台 APK 缓存目录、安装权限与系统安装器桥接接口。 */
public interface AppUpdateInstaller {
    /** 当前设备按优先顺序排列的 ABI 列表（如 `arm64-v8a`、`armeabi-v7a`）。 */
    public val supportedAbis: List<String>

    /** 返回应用专属更新缓存目录下对应文件名的本地路径。 */
    public fun updateCacheFile(fileName: String): Path

    /** 当前是否已获系统“安装未知应用”授权。 */
    public fun canInstallPackages(): Boolean

    /** 打开本应用的系统“安装未知应用”授权设置页。 */
    public fun openInstallPermissionSettings(): Boolean

    /** 调起系统包安装器安装指定本地 APK。 */
    public fun installApk(apkPath: Path): InstallLaunchResult
}

/** 应用级更新协调状态，供外壳、关于页与设置页共享。 */
public data class AppUpdateUiSnapshot(
    public val checking: Boolean = false,
    public val lastResult: AppUpdateCheckResult? = null,
    public val activeCandidate: AppUpdateCandidate? = null,
    public val showUpdateDialog: Boolean = false,
    public val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
)

/** 应用级更新协调器：统筹手动检查、冷启动静默检查与应用内下载安装。 */
public interface AppUpdateCoordinator {
    public val snapshot: StateFlow<AppUpdateUiSnapshot>

    /** 用户手动触发检查更新，完成后展示结果弹窗或最新状态。 */
    public fun checkManually()

    /** 冷启动或条件满足时按冷却间隔静默检查更新。 */
    public fun checkSilentlyIfDue()

    /** 直接检查新版本是否覆盖指定服务端 Core 版本（供未验证 Core 弹窗使用）。 */
    public suspend fun checkForServerCore(serverCoreVersion: String): AppUpdateCheckResult

    /** 展示指定候选版本的更新弹窗。 */
    public fun presentCandidate(candidate: AppUpdateCandidate)

    /** 开始在应用内下载、校验并安装目标候选版本。 */
    public fun startDownloadAndInstall(candidate: AppUpdateCandidate)

    /** 用户从系统安装授权页返回后继续安装已校验的 APK。 */
    public fun retryInstallAfterPermission()

    /** 打开系统“安装未知应用”授权页面。 */
    public fun openInstallPermissionSettings(): Boolean

    /** 忽略当前候选版本，不再在自动检查时重复弹出。 */
    public fun ignoreVersion(versionName: String)

    /** 关闭当前更新弹窗（不中断后台下载）。 */
    public fun dismissDialog()

    /** 清除最近一次检查反馈文案。 */
    public fun clearLastResult()
}
