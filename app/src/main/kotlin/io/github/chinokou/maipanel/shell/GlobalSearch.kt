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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import io.github.chinokou.maipanel.core.contract.isWebSocket
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.expert.rawDataPrefill
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 全局搜索的一条候选：标题、关键词与目的地。 */
internal data class GlobalSearchCandidate(
    val id: String,
    val title: String,
    val keywords: List<String>,
    val destination: Destination,
)

/**
 * 由模块描述构造搜索候选（docs/ARCHITECTURE.md §10.2）。
 *
 * 标题与关键词取模块的资源。
 */
internal fun moduleSearchCandidates(
    modules: List<ModuleDescriptor>,
    resources: Resources,
): List<GlobalSearchCandidate> =
    modules.map { module ->
        GlobalSearchCandidate(
            id = "module:${module.id}",
            title = resources.getString(module.title),
            keywords = resources.getStringArray(module.keywords).toList(),
            destination = module.entry,
        )
    }

/**
 * 由端点索引构造搜索候选（docs/ARCHITECTURE.md §7.4 第 2 条、§10.2）。
 *
 * 每个端点一行“方法 路径”，选中后打开预填的请求编辑器；Websocket 端点由实时通道执行，不进入候选。
 */
internal fun endpointSearchCandidates(): List<GlobalSearchCandidate> =
    Endpoints.all
        .filter { endpoint -> !endpoint.method.isWebSocket() }
        .map { endpoint ->
            GlobalSearchCandidate(
                id = "endpoint:${endpoint.method.name} ${endpoint.pathTemplate}",
                title = "${endpoint.method.name} ${endpoint.pathTemplate}",
                keywords = listOf(endpoint.method.name, endpoint.pathTemplate),
                destination = rawDataPrefill(method = endpoint.method.name, pathTemplate = endpoint.pathTemplate),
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
 * 搜索覆盖功能目录的模块标题与关键词、端点索引的方法与路径；输入停顿 [SEARCH_DEBOUNCE_MILLIS]
 * 毫秒后在计算调度器上计算，选中后经回调打开对应模块或预填的请求编辑器。
 *
 * @param modules 模块描述。
 * @param dispatchers 协程调度器。
 * @param onDismiss 关闭搜索。
 * @param onSelect 选中候选的目的地。
 * @param modifier 修饰符。
 */
@Composable
internal fun GlobalSearchOverlay(
    modules: List<ModuleDescriptor>,
    dispatchers: AppDispatchers,
    onDismiss: () -> Unit,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources: Resources = LocalResources.current
    val candidates: List<GlobalSearchCandidate> =
        remember(modules, resources) {
            moduleSearchCandidates(modules = modules, resources = resources) + endpointSearchCandidates()
        }
    var query: String by rememberSaveable { mutableStateOf("") }
    var results: List<GlobalSearchCandidate> by remember(candidates) { mutableStateOf(candidates) }
    LaunchedEffect(query, candidates) {
        if (query.isBlank()) {
            results = candidates
            return@LaunchedEffect
        }
        // 停顿在计算调度器上等待，输入变化时这一次计算随之取消。
        results =
            withContext(dispatchers.default) {
                delay(SEARCH_DEBOUNCE_MILLIS)
                filterSearchCandidates(candidates = candidates, query = query)
            }
    }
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
                    size = MaiButtonSize.Medium,
                    style = MaiButtonStyle.Text,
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
                    items(items = results, key = { candidate -> candidate.id }) { candidate ->
                        MaiListRow(
                            title = candidate.title,
                            leading = { MaiIcon(ref = MaiIcons.Action.search, contentDescription = null) },
                            onClick = { onSelect(candidate.destination) },
                        )
                    }
                }
            }
        }
    }
}

/** 输入停顿多久后才计算搜索结果。 */
private const val SEARCH_DEBOUNCE_MILLIS: Long = 200L
