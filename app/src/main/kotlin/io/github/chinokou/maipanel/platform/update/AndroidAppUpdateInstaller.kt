package io.github.chinokou.maipanel.platform.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.update.AppUpdateInstaller
import io.github.chinokou.maipanel.core.common.update.InstallLaunchResult
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android 平台 APK 更新安装桥接（docs/ARCHITECTURE.md §12）。
 *
 * 仅向 `FileProvider` 暴露 `cacheDir/updates` 私有子目录，拉起系统安装器前核对
 * `REQUEST_INSTALL_PACKAGES` 授权状态。
 */
@Singleton
internal class AndroidAppUpdateInstaller
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val logger: Logger,
    ) : AppUpdateInstaller {
        override val supportedAbis: List<String>
            get() = Build.SUPPORTED_ABIS.toList()

        override fun updateCacheFile(fileName: String): Path {
            val safeName: String = File(fileName).name
            val dir: Path = context.cacheDir.toPath().resolve(UPDATES_CACHE_DIR)
            Files.createDirectories(dir)
            return dir.resolve(safeName)
        }

        override fun canInstallPackages(): Boolean = context.packageManager.canRequestPackageInstalls()

        override fun openInstallPermissionSettings(): Boolean {
            val intent =
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(intent)
                true
            } catch (error: ActivityNotFoundException) {
                logger.warn("无法打开安装未知应用授权页面", error)
                false
            }
        }

        override fun installApk(apkPath: Path): InstallLaunchResult {
            val file: File = apkPath.toFile()
            if (!file.isFile) {
                return InstallLaunchResult.FileMissing
            }
            if (!canInstallPackages()) {
                return InstallLaunchResult.PermissionRequired
            }
            return try {
                val authority = "${context.packageName}$FILE_PROVIDER_SUFFIX"
                val contentUri: Uri = FileProvider.getUriForFile(context, authority, file)
                val installIntent =
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(contentUri, APK_MIME_TYPE)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                context.startActivity(installIntent)
                InstallLaunchResult.Launched
            } catch (error: ActivityNotFoundException) {
                logger.warn("未找到可处理 APK 安装的系统界面", error)
                InstallLaunchResult.Failed
            } catch (error: IllegalArgumentException) {
                logger.warn("生成 APK FileProvider URI 失败", error)
                InstallLaunchResult.Failed
            }
        }

        private companion object {
            const val UPDATES_CACHE_DIR: String = "updates"
            const val FILE_PROVIDER_SUFFIX: String = ".update.fileprovider"
            const val APK_MIME_TYPE: String = "application/vnd.android.package-archive"
        }
    }
