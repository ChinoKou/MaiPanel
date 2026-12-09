package io.github.chinokou.maipanel.feature.panel.settings.ui.about

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.update.AppUpdateCoordinator
import io.github.chinokou.maipanel.core.common.update.AppUpdateUiSnapshot
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** 关于页检查更新的轻量 ViewModel，直接桥接应用级 [AppUpdateCoordinator]。 */
@HiltViewModel
internal class AboutUpdateViewModel
    @Inject
    constructor(
        private val coordinator: AppUpdateCoordinator,
    ) : ViewModel() {
        val updateSnapshot: StateFlow<AppUpdateUiSnapshot> = coordinator.snapshot

        fun checkForUpdates() {
            coordinator.checkManually()
        }
    }
