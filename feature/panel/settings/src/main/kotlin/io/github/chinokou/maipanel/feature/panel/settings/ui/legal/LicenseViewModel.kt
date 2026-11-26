package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.designsystem.legal.LegalCategory
import io.github.chinokou.maipanel.core.designsystem.legal.LegalNotice
import io.github.chinokou.maipanel.core.designsystem.legal.MaiLegalNotices
import io.github.chinokou.maipanel.feature.panel.settings.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * 许可页的 ViewModel（docs/ARCHITECTURE.md §11.5）。
 *
 * 运行时依赖清单由 `:app` 的构建任务生成并进入应用 assets，字体与图标的许可由 `core:designsystem`
 * 提供；页面把三类条目合并显示，授权全文在打开时读取。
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
                        try {
                            loadLicenseState(
                                context = context,
                                artifacts = readRuntimeArtifacts(context),
                            )
                        } catch (error: IOException) {
                            LicensePageUiState(loadFailed = true)
                        }
                    }
            }
        }
    }

/** 读取运行时依赖清单；清单缺失时抛出 [java.io.FileNotFoundException]。 */
internal fun readRuntimeArtifacts(context: Context): List<String> =
    context.assets
        .open(RUNTIME_LIBRARIES_ASSET)
        .bufferedReader()
        .useLines { lines -> lines.map { line -> line.trim() }.filter { line -> line.isNotEmpty() }.toList() }

/**
 * 把运行时构件列表与设计系统的许可条目合并为页面状态；纯函数。
 *
 * @param context 取字符串资源与许可文本路径的应用上下文。
 * @param artifacts `group:name` 形式的运行时构件。
 */
internal fun loadLicenseState(
    context: Context,
    artifacts: List<String>,
): LicensePageUiState {
    val runtime: List<LegalEntryUi> =
        LicenseCatalog.groupByLicense(artifacts).map { (license, group) ->
            LegalEntryUi(
                name = license?.licenseName ?: UNMAPPED_LICENSE_NAME,
                licenseName = context.getString(R.string.settings_license_runtime_count, group.size),
                textAsset = license?.textAsset.orEmpty(),
            )
        }
    val notices: List<LegalNotice> = MaiLegalNotices
    return LicensePageUiState(
        runtime = runtime,
        fonts = notices.filter { notice -> notice.category == LegalCategory.Font }.map { notice -> notice.toUi() },
        icons = notices.filter { notice -> notice.category == LegalCategory.IconSet }.map { notice -> notice.toUi() },
    )
}

private fun LegalNotice.toUi(): LegalEntryUi =
    LegalEntryUi(
        name = name,
        licenseName = licenseName,
        textAsset = textAsset,
    )

/** 运行时依赖清单在 assets 中的路径。 */
internal const val RUNTIME_LIBRARIES_ASSET: String = "licenses/runtime-libraries.txt"

/** 没有登记的运行时许可的显示名；许可测试保证映射完整。 */
private const val UNMAPPED_LICENSE_NAME: String = "Unknown license"
