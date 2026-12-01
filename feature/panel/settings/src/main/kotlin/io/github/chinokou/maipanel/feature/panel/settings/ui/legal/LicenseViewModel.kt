package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.feature.panel.settings.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * 开源许可清单页的 ViewModel（docs/ARCHITECTURE.md §11.5）。
 *
 * 依托 AboutLibraries 构建期生成的清单，将形象资源、字体图标、原生库与运行时第三方库分组呈现。
 */
@HiltViewModel
internal class LicenseViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<LicensePageUiState> = MutableStateFlow(LicensePageUiState())

        /** 页面状态。 */
        val state: StateFlow<LicensePageUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                mutableState.value =
                    withContext(dispatchers.io) {
                        val unknownLabel: String = context.getString(R.string.settings_license_unknown)
                        runCatching {
                            val libs = AboutLibrariesLoader.load(context)
                            AboutLibrariesLoader.toPageState(libs = libs, unknownLicenseLabel = unknownLabel)
                        }.getOrElse {
                            LicensePageUiState(loadFailed = true)
                        }
                    }
            }
        }
    }
