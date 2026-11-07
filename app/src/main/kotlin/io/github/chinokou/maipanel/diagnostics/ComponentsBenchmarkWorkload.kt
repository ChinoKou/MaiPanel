package io.github.chinokou.maipanel.diagnostics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkLazyListAction
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate

/** 固定数量的生产字段、开关、面板与文本，布局与真实页面共用集合模板。 */
internal class ComponentsBenchmarkWorkload : BenchmarkWorkload {
    override val id: String = "components"
    override val contentMetadata: Map<String, String> =
        mapOf(
            "itemCount" to "40",
            "textLength" to COMPONENT_TEXT.length.toString(),
            "input" to "fixed-component-list-v1",
        )

    @Composable
    override fun Content(
        onBack: () -> Unit,
        onNavigate: (String) -> Unit,
    ) {
        val state = rememberLazyListState()
        BenchmarkLazyListAction("components.scroll", id, state)
        MaiCollectionTemplate(
            title = stringResource(R.string.benchmark_components_title),
            onBack = onBack,
            listState = state,
            items = {
                items(40, key = { index -> index }) { index ->
                    var checked: Boolean by rememberSaveable(index) { mutableStateOf(index % 2 == 0) }
                    var text: String by rememberSaveable(index) { mutableStateOf(COMPONENT_TEXT) }
                    MaiCard(modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page)) {
                        Column {
                            MaiText(text = stringResource(R.string.benchmark_components_item, index + 1))
                            MaiTextField(
                                value = text,
                                onValueChange = { text = it },
                                label = stringResource(R.string.benchmark_components_field),
                            )
                            MaiSwitch(
                                checked = checked,
                                onCheckedChange = { checked = it },
                                label = stringResource(R.string.benchmark_components_switch),
                            )
                        }
                    }
                }
            },
        )
    }
}

private const val COMPONENT_TEXT: String = "MaiPanel 0123456789 abcdefghijklmnopqrstuvwxyz UI"
