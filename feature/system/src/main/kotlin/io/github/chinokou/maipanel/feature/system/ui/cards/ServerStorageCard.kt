package io.github.chinokou.maipanel.feature.system.ui.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chart.MaiRankedBar
import io.github.chinokou.maipanel.core.ui.chart.MaiRankedBarChart
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.system.R
import io.github.chinokou.maipanel.feature.system.domain.DatabaseStorage
import io.github.chinokou.maipanel.feature.system.domain.ServerStorage
import io.github.chinokou.maipanel.feature.system.domain.StorageDirectory
import io.github.chinokou.maipanel.feature.system.domain.SystemStorageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

/** 服务端存储卡的度量：按字节数或按文件数量比较各项。 */
internal enum class StorageMetric {
    /** 字节数。 */
    Size,

    /** 文件数量；数据库按存在的文件个数计。 */
    Count,
}

/** 服务端存储卡的 ViewModel；读取不快于两分钟，重复刷新由已加载状态拦住。 */
@HiltViewModel
internal class ServerStorageViewModel
    @Inject
    constructor(
        private val repository: SystemStorageRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<ContentState<ServerStorage>> = MutableStateFlow(ContentState.Loading)
        private val mutableMetric: MutableStateFlow<StorageMetric> = MutableStateFlow(StorageMetric.Size)
        private var loaded: Boolean = false
        private var handledRefreshToken: Int = 0

        /** 卡片状态。 */
        val state: StateFlow<ContentState<ServerStorage>> = mutableState.asStateFlow()

        /** 占用条的度量。 */
        val metric: StateFlow<StorageMetric> = mutableMetric.asStateFlow()

        /** 切换度量；只影响显示，不重新读取。 */
        fun selectMetric(value: StorageMetric) {
            mutableMetric.value = value
        }

        /** 下拉刷新：同一刷新计数只处理一次，忽略已加载状态。 */
        fun onRefreshSignal(token: Int) {
            if (token == handledRefreshToken) {
                return
            }
            handledRefreshToken = token
            loaded = false
            refresh()
        }

        /** 读取存储概览；已加载时直接返回当前内容。 */
        fun refresh() {
            if (loaded) {
                return
            }
            viewModelScope.launch {
                when (val result = repository.storage()) {
                    is ApiResult.Success -> {
                        loaded = true
                        mutableState.value = ContentState.Content(result.value)
                    }

                    is ApiResult.Failure -> {
                        val current: ContentState<ServerStorage> = mutableState.value
                        mutableState.value =
                            if (current is ContentState.Content) {
                                current.copy(partialErrors = listOf(result.error))
                            } else {
                                ContentState.Failed(result.error)
                            }
                    }
                }
            }
        }
    }

/** 服务端存储卡的一次准备（docs/ARCHITECTURE.md §11.2）。 */
@Composable
internal fun storagePresentation(
    scope: HomeCardScope,
    viewModel: ServerStorageViewModel = hiltViewModel(key = "server-storage"),
): HomeCardPresentation {
    val state: ContentState<ServerStorage> by viewModel.state.collectAsStateWithLifecycle()
    val metric: StorageMetric by viewModel.metric.collectAsStateWithLifecycle()
    LaunchedEffect(scope.refreshToken) {
        viewModel.onRefreshSignal(scope.refreshToken)
    }
    LaunchedEffect(scope.homeActive) {
        if (scope.homeActive) {
            viewModel.refresh()
        }
    }
    return HomeCardPresentation(
        visible = true,
        actions = { MetricSelector(metric = metric, onSelect = viewModel::selectMetric) },
        content = {
            MaiStateContainer(
                state = state,
                onRetry = viewModel::refresh,
                onViewRawData = null,
                empty = {
                    MaiText(
                        text = stringResource(R.string.system_empty),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                },
            ) { storage: ServerStorage ->
                StorageBody(storage = storage, metric = metric)
            }
        },
    )
}

/** 度量切换控件；放在卡片标题行右侧。 */
@Composable
private fun MetricSelector(
    metric: StorageMetric,
    onSelect: (StorageMetric) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        StorageMetric.entries.forEach { option: StorageMetric ->
            MaiButton(
                text = stringResource(option.labelRes()),
                onClick = { onSelect(option) },
                style = if (option == metric) MaiButtonStyle.Primary else MaiButtonStyle.Text,
            )
        }
    }
}

/** 度量对应的界面文字。 */
private fun StorageMetric.labelRes(): Int =
    when (this) {
        StorageMetric.Size -> R.string.system_metric_size
        StorageMetric.Count -> R.string.system_metric_count
    }

/**
 * 存储正文：合计与当前度量的视图。
 *
 * 大小视图只画占用条，按可用宽度分一列或两列；数量视图只列各目录与数据库的文件数、记录数。
 *
 * @param storage 存储概览。
 * @param metric 当前度量。
 */
@Composable
internal fun StorageBody(
    storage: ServerStorage,
    metric: StorageMetric,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        MaiText(
            text =
                when (metric) {
                    StorageMetric.Size -> {
                        stringResource(R.string.system_label_total, bytesText(storage.totalBytes))
                    }

                    StorageMetric.Count -> {
                        stringResource(R.string.system_label_total_files, numberText(storage.fileCount()))
                    }
                },
            role = MaiTextRole.Body,
        )
        when (metric) {
            StorageMetric.Size -> SizeComposition(storage = storage)
            StorageMetric.Count -> CountDetails(storage = storage)
        }
    }
}

/** 大小视图：各目录与数据库在已统计占用中的份额，宽度够时排两列。 */
@Composable
private fun SizeComposition(storage: ServerStorage) {
    BoxWithConstraints {
        val columns: Int = if (maxWidth >= TwoColumnBarWidth) TWO_COLUMNS else ONE_COLUMN
        MaiRankedBarChart(items = storage.sizeItems(), columns = columns)
    }
}

/** 数量视图：各目录的文件数与记录数、数据库文件数与页数。 */
@Composable
private fun CountDetails(storage: ServerStorage) {
    storage.directories.forEach { directory: StorageDirectory ->
        directoryDetail(directory = directory)?.let { detail: String ->
            MaiText(text = detail, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        }
    }
    MaiText(
        text =
            stringResource(
                R.string.system_label_database_files,
                fileCountText(storage.database.existingFileCount()),
            ),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
    MaiText(
        text =
            stringResource(
                R.string.system_label_database_pages,
                numberText(storage.database.pageCount),
                numberText(storage.database.freelistCount),
                bytesText(storage.database.databaseFreePageBytes),
            ),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
}

/** 大小视图的占用条：各项字节数在已统计占用中的份额。 */
@Composable
private fun ServerStorage.sizeItems(): List<MaiRankedBar> =
    buildList {
        directories.forEach { directory: StorageDirectory ->
            add(
                MaiRankedBar(
                    label = directory.label.ifBlank { directory.key },
                    fraction = shareOf(value = directory.totalBytes, total = totalBytes),
                    valueText = bytesText(directory.totalBytes),
                ),
            )
        }
        add(
            MaiRankedBar(
                label = stringResource(R.string.system_database_title),
                fraction = shareOf(value = database.totalBytes, total = totalBytes),
                valueText = bytesText(database.totalBytes),
            ),
        )
    }

/** 全部目录与数据库现存的文件数。 */
private fun ServerStorage.fileCount(): Long =
    directories.sumOf { directory: StorageDirectory -> directory.fileCount } + database.existingFileCount()

/** 数据库目录下现存的文件个数。 */
private fun DatabaseStorage.existingFileCount(): Long = files.count { file -> file.exists }.toLong()

/** 一项在合计中的份额；合计为 0 时是 0。 */
private fun shareOf(
    value: Long,
    total: Long,
): Double = if (total > 0L) value.toDouble() / total else 0.0

/** 数量视图里一个目录的明细；目录不存在时给出提示。 */
@Composable
private fun directoryDetail(directory: StorageDirectory): String? {
    val name: String = directory.label.ifBlank { directory.key }
    if (!directory.exists) {
        return stringResource(R.string.system_label_directory_missing, name)
    }
    return if (directory.dbRecords > 0L) {
        stringResource(
            R.string.system_label_directory_detail,
            name,
            numberText(directory.fileCount),
            numberText(directory.dbRecords),
        )
    } else {
        stringResource(R.string.system_label_directory_files, name, numberText(directory.fileCount))
    }
}

/** 字节按 KiB、MiB、GiB 显示，保留一位小数。 */
@Composable
internal fun bytesText(bytes: Long): String {
    if (bytes < KIB) {
        return stringResource(R.string.system_unit_bytes, numberText(bytes))
    }
    val format: NumberFormat = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0])
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = 1
    return when {
        bytes < MIB -> stringResource(R.string.system_unit_kib, format.format(bytes.toDouble() / KIB))
        bytes < GIB -> stringResource(R.string.system_unit_mib, format.format(bytes.toDouble() / MIB))
        else -> stringResource(R.string.system_unit_gib, format.format(bytes.toDouble() / GIB))
    }
}

/** 文件数量文字。 */
@Composable
private fun fileCountText(count: Long): String = stringResource(R.string.system_unit_files, numberText(count))

/** 数量按当前界面语言分组。 */
@Composable
internal fun numberText(value: Long): String {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return NumberFormat.getIntegerInstance(locale).format(value)
}

/** 双列横条所需的最小可用宽度。 */
private val TwoColumnBarWidth: Dp = 420.dp

/** 单列横条的列数。 */
private const val ONE_COLUMN: Int = 1

/** 双列横条的列数。 */
private const val TWO_COLUMNS: Int = 2

private const val KIB: Long = 1_024L

private const val MIB: Long = 1_024L * 1_024L

private const val GIB: Long = 1_024L * 1_024L * 1_024L
