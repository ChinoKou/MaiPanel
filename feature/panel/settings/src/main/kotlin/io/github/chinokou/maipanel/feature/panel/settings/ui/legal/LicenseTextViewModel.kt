package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * 许可全文的 ViewModel（docs/ARCHITECTURE.md §11.5）。
 *
 * 打开时读取一次 assets；读取失败表示本机文件缺失，状态是 [LicenseTextUiState.Missing]，可以重试。
 * 文本按等宽字体显示。
 */
@HiltViewModel
internal class LicenseTextViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<LicenseTextUiState> = MutableStateFlow(LicenseTextUiState.Loading)

        /** 许可全文。 */
        val state: StateFlow<LicenseTextUiState> = mutableState.asStateFlow()

        /** 读取一份授权文本；相同路径只读取一次。 */
        fun load(textAsset: String) {
            if (textAsset == currentAsset) {
                return
            }
            lastAsset = textAsset
            currentAsset = textAsset
            mutableState.value = LicenseTextUiState.Loading
            read(textAsset)
        }

        /** 读取失败后重试。 */
        fun retry() {
            val asset: String = lastAsset ?: return
            currentAsset = asset
            mutableState.value = LicenseTextUiState.Loading
            read(asset)
        }

        private fun read(textAsset: String) {
            viewModelScope.launch {
                mutableState.value =
                    withContext(dispatchers.io) {
                        try {
                            LicenseTextUiState.Content(
                                context.assets
                                    .open(textAsset)
                                    .bufferedReader()
                                    .use { reader -> reader.readText() },
                            )
                        } catch (error: IOException) {
                            LicenseTextUiState.Missing(textAsset = textAsset)
                        }
                    }
            }
        }

        private var currentAsset: String? = null

        private var lastAsset: String? = null
    }
