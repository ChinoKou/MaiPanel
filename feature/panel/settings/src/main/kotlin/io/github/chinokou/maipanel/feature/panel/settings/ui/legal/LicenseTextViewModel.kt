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
import javax.inject.Inject

/**
 * 开源许可详情与全文页的 ViewModel（docs/ARCHITECTURE.md §11.5）。
 */
@HiltViewModel
internal class LicenseTextViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<LicenseTextUiState> = MutableStateFlow(LicenseTextUiState.Loading)

        /** 当前条目详情与许可全文。 */
        val state: StateFlow<LicenseTextUiState> = mutableState.asStateFlow()

        /** 读取指定条目的元信息与许可全文；同一条目只读取一次。 */
        fun load(libraryId: String) {
            if (libraryId == currentLibraryId) {
                return
            }
            lastLibraryId = libraryId
            currentLibraryId = libraryId
            mutableState.value = LicenseTextUiState.Loading
            read(libraryId)
        }

        /** 读取失败后重试。 */
        fun retry() {
            val targetId: String = lastLibraryId ?: return
            currentLibraryId = targetId
            mutableState.value = LicenseTextUiState.Loading
            read(targetId)
        }

        private fun read(libraryId: String) {
            viewModelScope.launch {
                mutableState.value =
                    withContext(dispatchers.io) {
                        runCatching {
                            val libs = AboutLibrariesLoader.load(context)
                            AboutLibrariesLoader.toDetailState(libs = libs, libraryId = libraryId)
                        }.getOrElse {
                            LicenseTextUiState.Missing(libraryId = libraryId)
                        }
                    }
            }
        }

        private var currentLibraryId: String? = null

        private var lastLibraryId: String? = null
    }
