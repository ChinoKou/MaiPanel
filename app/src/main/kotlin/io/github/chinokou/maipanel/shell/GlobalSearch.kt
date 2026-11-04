package io.github.chinokou.maipanel.shell

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.designsystem.component.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.Destination

/** 全局搜索的一条候选：标题、关键词与目的地。 */
internal data class GlobalSearchCandidate(
    val title: String,
    val keywords: List<String>,
    val destination: Destination,
)

/**
 * 由能力区域描述构造搜索候选（docs/ARCHITECTURE.md §10.2）。
 *
 * 标题与关键词取区域描述的资源；专家模式的端点目录由后续计划加入候选。
 */
internal fun areaSearchCandidates(
    areas: List<AreaDescriptor>,
    resources: Resources,
): List<GlobalSearchCandidate> =
    areas.map { area ->
        GlobalSearchCandidate(
            title = resources.getString(area.title),
            keywords = resources.getStringArray(area.keywords).toList(),
            destination = area.entry,
        )
    }

/** 按标题与关键词过滤候选；空查询返回全部候选。 */
internal fun filterSearchCandidates(
    candidates: List<GlobalSearchCandidate>,
    query: String,
): List<GlobalSearchCandidate> {
    val trimmed: String = query.trim()
    if (trimmed.isEmpty()) {
        return candidates
    }
    return candidates.filter { candidate ->
        candidate.title.contains(trimmed, ignoreCase = true) ||
            candidate.keywords.any { keyword -> keyword.contains(trimmed, ignoreCase = true) }
    }
}

/**
 * 全局搜索的覆盖层（docs/ARCHITECTURE.md §10.2）。
 *
 * 搜索覆盖功能目录的区域标题与关键词；选中后经回调打开对应区域。
 *
 * @param areas 能力区域描述。
 * @param onDismiss 关闭搜索。
 * @param onSelect 选中候选的目的地。
 * @param modifier 修饰符。
 */
@Composable
internal fun GlobalSearchOverlay(
    areas: List<AreaDescriptor>,
    onDismiss: () -> Unit,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources: Resources = LocalResources.current
    val candidates: List<GlobalSearchCandidate> =
        areaSearchCandidates(areas = areas, resources = resources)
    var query: String by rememberSaveable { mutableStateOf("") }
    val results: List<GlobalSearchCandidate> = filterSearchCandidates(candidates = candidates, query = query)
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaiColor.background,
        contentColor = MaiColor.content,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(MaiSpacing.page),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiTextField(
                    value = query,
                    onValueChange = { value -> query = value },
                    label = stringResource(R.string.shell_search_hint),
                    modifier = Modifier.weight(1f),
                )
                MaiIconButton(
                    icon = MaiIcons.Navigation.close,
                    contentDescription = stringResource(R.string.shell_search_close),
                    onClick = onDismiss,
                )
            }
            if (results.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    MaiText(
                        text = stringResource(R.string.shell_search_empty),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items = results, key = { candidate -> candidate.title }) { candidate ->
                        MaiListRow(
                            title = candidate.title,
                            leading = { MaiIcon(imageVector = MaiIcons.Action.search, contentDescription = null) },
                            onClick = { onSelect(candidate.destination) },
                        )
                    }
                }
            }
        }
    }
}
