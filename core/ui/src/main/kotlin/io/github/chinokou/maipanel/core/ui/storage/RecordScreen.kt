package io.github.chinokou.maipanel.core.ui.storage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.platform.TextExportResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.ui.R
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
public fun RecordScreen(
    title: String,
    query: String,
    setQuery: (String) -> Unit,
    total: Int,
    records: List<String>,
    onBack: () -> Unit,
    clear: suspend () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val exporter = LocalTextDocumentExporter.current
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    var feedback by rememberSaveable { mutableStateOf<Int?>(null) }
    MaiCollectionTemplate(title, onBack = onBack) {
        item {
            MaiTextField(query, setQuery, stringResource(R.string.storage_search))
            MaiListRow(stringResource(R.string.storage_count, total, records.size))
            MaiListRow(stringResource(R.string.storage_export), onClick = {
                scope.launch {
                    feedback =
                        when (exporter.exportText("maipanel-${System.currentTimeMillis()}.txt", "text/plain", records.asSequence())) {
                            TextExportResult.Exported -> R.string.storage_exported
                            TextExportResult.Failed -> R.string.storage_failed
                            TextExportResult.Cancelled -> null
                        }
                }
            })
            MaiListRow(stringResource(R.string.storage_clear), onClick = { confirm = true })
            extra()
            feedback?.let { MaiListRow(stringResource(it)) }
        }
        items(records.size) { index -> MaiListRow(records[index]) }
    }
    if (confirm) {
        MaiDialog(
            title = stringResource(R.string.storage_clear),
            text = stringResource(R.string.storage_confirm, title, total),
            confirmLabel = stringResource(R.string.storage_clear),
            onConfirm = {
                confirm = false
                scope.launch {
                    try {
                        clear()
                    } catch (_: IOException) {
                        feedback = R.string.storage_failed
                    }
                }
            },
            onDismiss = { confirm = false },
        )
    }
}
