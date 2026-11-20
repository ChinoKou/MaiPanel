package io.github.chinokou.maipanel

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.chinokou.maipanel.core.common.lock.AppLockState
import io.github.chinokou.maipanel.core.common.lock.LockState
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.diagnostics.BenchmarkApplicationHost
import io.github.chinokou.maipanel.diagnostics.BenchmarkRunner
import io.github.chinokou.maipanel.platform.background.AndroidBackgroundKeepAliveController
import io.github.chinokou.maipanel.platform.background.NotificationChannels
import io.github.chinokou.maipanel.platform.diagnostics.AndroidBenchmarkPlatform
import io.github.chinokou.maipanel.platform.lock.BiometricUnlockGate
import io.github.chinokou.maipanel.shell.AppViewModel
import io.github.chinokou.maipanel.shell.MaiPanelApp
import io.github.chinokou.maipanel.shell.ShellViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 唯一的 Activity（docs/ARCHITECTURE.md §12）。
 *
 * 继承 [AppCompatActivity]：Android 12 及以下的按应用语言需要它，生物识别需要 `FragmentActivity`。
 * 外壳的 [ShellViewModel] 与 [AppViewModel] 是 Activity 级 ViewModel，`by viewModels()` 在 Activity
 * 重建后复用同一实例，冷启动握手不会重复，按会话的 ViewModel 存储也随之保留。
 */
@AndroidEntryPoint
public class MainActivity : AppCompatActivity() {
    @Inject
    public lateinit var appLockState: AppLockState

    @Inject
    public lateinit var lockAvailabilityProbe: LockAvailabilityProbe

    @Inject
    internal lateinit var benchmarkRunner: BenchmarkRunner

    @Inject
    internal lateinit var benchmarkPlatform: AndroidBenchmarkPlatform

    @Inject
    internal lateinit var benchmarkWorkloads: Set<@JvmSuppressWildcards BenchmarkWorkload>

    @Inject
    public lateinit var backgroundKeepAliveController: BackgroundKeepAliveController

    @Inject
    internal lateinit var androidBackgroundKeepAliveController: AndroidBackgroundKeepAliveController

    private val shellViewModel: ShellViewModel by viewModels()

    private val appViewModel: AppViewModel by viewModels()

    private var credentialResult: CompletableDeferred<Boolean>? = null

    private var pendingNotificationTarget by mutableStateOf<String?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            androidBackgroundKeepAliveController.refreshReadiness()
        }

    private val credentialLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            credentialResult?.complete(result.resultCode == Activity.RESULT_OK)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        benchmarkPlatform.attach(this)
        androidBackgroundKeepAliveController.attachNotificationPermissionRequester {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        pendingNotificationTarget = intent?.getStringExtra(NotificationChannels.EXTRA_NAV_DESTINATION)
        lifecycleScope.launch {
            appLockState.state.collect { state ->
                if (state == LockState.Locked) benchmarkRunner.cancel("应用已锁定")
            }
        }
        setContent {
            val unlockGate =
                remember {
                    BiometricUnlockGate(
                        activity = this@MainActivity,
                        appLockState = appLockState,
                        availabilityProbe = lockAvailabilityProbe,
                        requestDeviceCredential = ::requestDeviceCredential,
                    )
                }
            BenchmarkApplicationHost(benchmarkRunner, benchmarkPlatform, benchmarkWorkloads, shellViewModel.modules, unlockGate) {
                MaiPanelApp(
                    shellViewModel = shellViewModel,
                    appViewModel = appViewModel,
                    unlockGate = unlockGate,
                    backgroundKeepAliveController = backgroundKeepAliveController,
                    pendingNotificationTarget = pendingNotificationTarget,
                    onNotificationNavHandled = { pendingNotificationTarget = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(NotificationChannels.EXTRA_NAV_DESTINATION)?.let { target ->
            pendingNotificationTarget = target
        }
    }

    override fun onStop() {
        benchmarkRunner.cancel(if (isChangingConfigurations) "窗口配置变化" else "应用进入后台")
        super.onStop()
    }

    override fun onDestroy() {
        benchmarkRunner.cancel(if (isChangingConfigurations) "窗口配置变化" else "界面已关闭")
        benchmarkPlatform.detach(this)
        androidBackgroundKeepAliveController.detachNotificationPermissionRequester()
        super.onDestroy()
    }

    /**
     * 启动系统的设备凭据确认页并等待结果。
     *
     * 设备没有锁屏时 `createConfirmDeviceCredentialIntent` 返回 null，按失败处理。
     */
    @Suppress("DEPRECATION") // API 30 以下的设备凭据备选只有这个入口（docs/ARCHITECTURE.md §12 第 3 条）。
    private suspend fun requestDeviceCredential(): Boolean {
        val keyguardManager: KeyguardManager = getSystemService(KeyguardManager::class.java) ?: return false
        val intent =
            keyguardManager.createConfirmDeviceCredentialIntent(
                getString(R.string.shell_lock_title),
                getString(R.string.shell_lock_message),
            ) ?: return false
        val result: CompletableDeferred<Boolean> = CompletableDeferred()
        credentialResult = result
        return try {
            credentialLauncher.launch(intent)
            result.await()
        } finally {
            credentialResult = null
        }
    }
}
