package io.github.chinokou.maipanel

import android.Manifest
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
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.platform.background.AndroidBackgroundKeepAliveController
import io.github.chinokou.maipanel.platform.background.NotificationNavigation
import io.github.chinokou.maipanel.platform.background.NotificationTapAction
import io.github.chinokou.maipanel.shell.AppViewModel
import io.github.chinokou.maipanel.shell.MaiPanelApp
import io.github.chinokou.maipanel.shell.ShellViewModel
import javax.inject.Inject

/**
 * 唯一的 Activity（docs/ARCHITECTURE.md §12）。
 *
 * 继承 [AppCompatActivity]：Android 12 及以下的按应用语言需要它。
 * 外壳的 [ShellViewModel] 与 [AppViewModel] 是 Activity 级 ViewModel，`by viewModels()` 在 Activity
 * 重建后复用同一实例，冷启动握手不会重复，按会话的 ViewModel 存储也随之保留。
 */
@AndroidEntryPoint
public class MainActivity : AppCompatActivity() {
    @Inject
    public lateinit var backgroundKeepAliveController: BackgroundKeepAliveController

    @Inject
    internal lateinit var androidBackgroundKeepAliveController: AndroidBackgroundKeepAliveController

    private val shellViewModel: ShellViewModel by viewModels()

    private val appViewModel: AppViewModel by viewModels()

    private var pendingNotificationTap by mutableStateOf<NotificationTapAction?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            androidBackgroundKeepAliveController.refreshReadiness()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        androidBackgroundKeepAliveController.attachNotificationPermissionRequester {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        pendingNotificationTap = NotificationNavigation.read(intent)
        setContent {
            MaiPanelApp(
                shellViewModel = shellViewModel,
                appViewModel = appViewModel,
                backgroundKeepAliveController = backgroundKeepAliveController,
                pendingNotificationTap = pendingNotificationTap,
                onNotificationNavHandled = {
                    pendingNotificationTap = null
                    NotificationNavigation.clear(intent)
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotificationTap = NotificationNavigation.read(intent)
    }

    override fun onDestroy() {
        androidBackgroundKeepAliveController.detachNotificationPermissionRequester()
        super.onDestroy()
    }
}
