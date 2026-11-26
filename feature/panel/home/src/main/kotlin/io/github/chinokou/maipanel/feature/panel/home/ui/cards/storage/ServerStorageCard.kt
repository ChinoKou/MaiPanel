package io.github.chinokou.maipanel.feature.panel.home.ui.cards.storage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterKeycap
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chart.MaiRankedBar
import io.github.chinokou.maipanel.core.ui.chart.MaiRankedBarChart
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.storage.DatabaseStorage
import io.github.chinokou.maipanel.feature.panel.home.domain.storage.ServerStorage
import io.github.chinokou.maipanel.feature.panel.home.domain.storage.StorageDirectory
import io.github.chinokou.maipanel.feature.panel.home.domain.storage.SystemStorageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

/** 服务端存储卡的度量：按字节数或按文件数量比较各项。 */
internal enum class StorageMetric {
    Size,
    Count,
}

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

        val state: StateFlow<ContentState<ServerStorage>> = mutableState.asStateFlow()
        val metric: StateFlow<StorageMetric> = mutableMetric.asStateFlow()

        fun selectMetric(value: StorageMetric) {
            mutableMetric.value = value
        }

        fun onRefreshSignal(token: Int) {
            if (token == handledRefreshToken) {
                return
            }
            handledRefreshToken = token
            loaded = false
            refresh()
        }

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
                empty = {
                    MaiText(
                        text = stringResource(R.string.system_empty),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                },
            ) { storage: ServerStorage ->
                StorageBody(storage = storage, metric = metric)
            }
        },
    )
}

@Composable
private fun MetricSelector(
    metric: StorageMetric,
    onSelect: (StorageMetric) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        StorageMetric.entries.forEach { option: StorageMetric ->
            MaiFilterKeycap(
                label = stringResource(option.labelRes()),
                selected = option == metric,
                onSelect = { onSelect(option) },
                compact = true,
            )
        }
    }
}

private fun StorageMetric.labelRes(): Int =
    when (this) {
        StorageMetric.Size -> R.string.system_metric_size
        StorageMetric.Count -> R.string.system_metric_count
    }

@Composable
internal fun StorageBody(
    storage: ServerStorage,
    metric: StorageMetric,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiCompactMetricStrip(
            items =
                listOf(
                    MaiCompactMetricItem(
                        label = stringResource(R.string.system_metric_total_size),
                        value = bytesText(storage.totalBytes),
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.system_metric_total_files),
                        value = numberText(storage.fileCount()),
                    ),
                ),
        )
        when (metric) {
            StorageMetric.Size -> SizeComposition(storage = storage)
            StorageMetric.Count -> CountDetails(storage = storage)
        }
    }
}

@Composable
private fun SizeComposition(storage: ServerStorage) {
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.field,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MaiSpacing.inline),
    ) {
        BoxWithConstraints {
            val columns: Int = if (maxWidth >= TwoColumnBarWidth) TWO_COLUMNS else ONE_COLUMN
            MaiRankedBarChart(items = storage.sizeItems(), columns = columns)
        }
    }
}

@Composable
private fun CountDetails(storage: ServerStorage) {
    Column {
        storage.directories.forEach { directory: StorageDirectory ->
            val name: String = directory.label.ifBlank { directory.key }
            val value: String =
                when {
                    !directory.exists -> {
                        stringResource(R.string.system_directory_missing_short)
                    }

                    directory.dbRecords > 0L -> {
                        stringResource(
                            R.string.system_directory_files_and_records,
                            numberText(directory.fileCount),
                            numberText(directory.dbRecords),
                        )
                    }

                    else -> {
                        fileCountText(directory.fileCount)
                    }
                }
            MaiKeyValueRow(
                label = name,
                value = value,
                monospaceValue = directory.exists,
            )
            MaiDivider()
        }
        MaiKeyValueRow(
            label = stringResource(R.string.system_database_title),
            value = fileCountText(storage.database.existingFileCount()),
            monospaceValue = true,
        )
        MaiDivider()
        MaiKeyValueRow(
            label = stringResource(R.string.system_metric_database_pages),
            value =
                stringResource(
                    R.string.system_label_database_pages,
                    numberText(storage.database.pageCount),
                    numberText(storage.database.freelistCount),
                    bytesText(storage.database.databaseFreePageBytes),
                ),
            monospaceValue = true,
        )
    }
}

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

private fun ServerStorage.fileCount(): Long =
    directories.sumOf { directory: StorageDirectory -> directory.fileCount } + database.existingFileCount()

private fun DatabaseStorage.existingFileCount(): Long = files.count { file -> file.exists }.toLong()

private fun shareOf(
    value: Long,
    total: Long,
): Double = if (total > 0L) value.toDouble() / total else 0.0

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

@Composable
private fun fileCountText(count: Long): String = stringResource(R.string.system_unit_files, numberText(count))

@Composable
internal fun numberText(value: Long): String {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return NumberFormat.getIntegerInstance(locale).format(value)
}

private val TwoColumnBarWidth: Dp = 420.dp
private const val ONE_COLUMN: Int = 1
private const val TWO_COLUMNS: Int = 2
private const val KIB: Long = 1_024L
private const val MIB: Long = 1_024L * 1_024L
private const val GIB: Long = 1_024L * 1_024L * 1_024L
