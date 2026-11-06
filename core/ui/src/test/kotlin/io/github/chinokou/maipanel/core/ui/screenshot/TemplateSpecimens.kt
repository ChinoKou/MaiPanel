package io.github.chinokou.maipanel.core.ui.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.core.ui.template.MaiOverviewTemplate

/** 概览模板的截图样本。 */
@Composable
internal fun OverviewSpecimen() {
    MaiTheme(dynamicColor = false) {
        MaiOverviewTemplate(
            title = "概览",
            summary = {
                MaiCard(title = "实例状态") {
                    MaiText(text = "已连接，版本在支持范围内。")
                }
            },
            actions = {
                MaiButton(text = "刷新", onClick = {})
                MaiButton(text = "切换实例", onClick = {}, style = MaiButtonStyle.Secondary)
            },
            cards = {
                items(6) { index ->
                    MaiCard(title = "卡片 ${index + 1}") {
                        MaiText(text = "卡片摘要内容，用于检查多列排布。")
                    }
                }
            },
        )
    }
}

/** 集合模板的截图样本。 */
@Composable
internal fun CollectionSpecimen() {
    val options: List<MaiFilterOption> =
        listOf(
            MaiFilterOption(id = "all", label = "全部"),
            MaiFilterOption(id = "person", label = "人物"),
            MaiFilterOption(id = "jargon", label = "黑话"),
        )
    MaiTheme(dynamicColor = false) {
        MaiCollectionTemplate(
            title = "记录",
            filterBar = { MaiFilterBar(options = options, selectedId = "person", onSelect = {}) },
            primaryAction = { MaiButton(text = "新建记录", onClick = {}) },
            items = {
                items(8) { index ->
                    MaiListRow(title = "记录 ${index + 1}", subtitle = "说明文字", onClick = {})
                }
            },
        )
    }
}

/** 详情模板的截图样本。 */
@Composable
internal fun DetailSpecimen() {
    MaiTheme(dynamicColor = false) {
        MaiDetailTemplate(
            title = "记录详情",
            onBack = {},
            summary = { MaiText(text = "创建于今天，来源为本地。") },
            primaryAction = { MaiButton(text = "删除记录", onClick = {}) },
            sections = {
                item {
                    MaiSection(title = "基本属性") {
                        MaiListRow(title = "标识", subtitle = "record-1")
                        MaiListRow(title = "状态", subtitle = "可用")
                    }
                }
                item {
                    MaiSection(title = "关联内容") {
                        MaiListRow(title = "来源", subtitle = "本地聊天")
                        MaiListRow(title = "时间", subtitle = "今天 09:30")
                    }
                }
            },
        )
    }
}

/** 状态容器错误状态的截图样本。 */
@Composable
internal fun StateErrorSpecimen() {
    StateSpecimen(
        state =
            ContentState.Failed(
                error =
                    ApiError.Http(
                        request = RequestSummary(method = "GET", pathTemplate = "/api/webui/health"),
                        status = 503,
                        message = "服务不可用",
                    ),
            ),
    )
}

/** 状态容器部分可用状态的截图样本。 */
@Composable
internal fun StatePartialSpecimen() {
    StateSpecimen(
        state =
            ContentState.Content(
                value = "内容",
                partialErrors =
                    listOf(
                        ApiError.Network(
                            request = RequestSummary(method = "GET", pathTemplate = "/api/webui/health"),
                            failure = NetworkFailure.Timeout,
                        ),
                    ),
            ),
    )
}

@Composable
private fun StateSpecimen(state: ContentState<String>) {
    MaiTheme(dynamicColor = false) {
        MaiSurface(
            kind = MaiSurfaceKind.Shell,
            modifier = Modifier.fillMaxSize(),
        ) {
            MaiStateContainer(
                state = state,
                onRetry = {},
                onViewRawData = {},
                empty = { MaiText(text = "空状态") },
                content = { value ->
                    MaiCard(title = "内容") {
                        MaiText(text = value)
                    }
                },
            )
        }
    }
}
