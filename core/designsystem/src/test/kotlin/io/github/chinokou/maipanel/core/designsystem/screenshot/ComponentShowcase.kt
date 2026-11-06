package io.github.chinokou.maipanel.core.designsystem.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBottomSheet
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationSuite
import io.github.chinokou.maipanel.core.designsystem.component.MaiNumberField
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagsField
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/** 组件陈列：全部可直接布局的 Mai* 组件以默认状态排列。 */
@Composable
internal fun ComponentShowcase(style: MaiThemeStyle = MaiThemeStyle.Original) {
    MaiTheme(style = style, dynamicColor = false) {
        MaiSurface(
            kind = MaiSurfaceKind.Shell,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(MaiSpacing.page),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
            ) {
                MaiText(text = "组件陈列", role = MaiTextRole.Title)

                MaiSection(title = "文字与图标") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiText(text = "正文", role = MaiTextRole.Body)
                        MaiText(text = "辅助说明", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                        MaiText(text = "1,234,567", role = MaiTextRole.Number)
                        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            MaiIcon(ref = MaiIcons.Status.success, contentDescription = null)
                            MaiIcon(ref = MaiIcons.Status.warning, contentDescription = null)
                            MaiIcon(ref = MaiIcons.Status.error, contentDescription = null)
                            MaiIcon(ref = MaiIcons.Status.info, contentDescription = null)
                        }
                    }
                }

                MaiSection(title = "页面框架与顶部栏") {
                    Box(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                        MaiScaffold(
                            topBar = { MaiTopBar(title = "实例概览", onBack = {}) },
                        ) { padding ->
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .padding(padding)
                                        .padding(MaiSpacing.page),
                                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                            ) {
                                MaiText(text = "页面内容", role = MaiTextRole.Body)
                                MaiButton(text = "主要操作", onClick = {})
                            }
                        }
                    }
                }

                MaiSection(title = "导航") {
                    MaiNavigationSuite(
                        items =
                            listOf(
                                MaiNavigationItem(id = "overview", label = "概览", icon = MaiIcons.Domain.statistics),
                                MaiNavigationItem(id = "connection", label = "连接", icon = MaiIcons.Domain.connection),
                                MaiNavigationItem(id = "chat", label = "聊天", icon = MaiIcons.Domain.chat),
                            ),
                        selectedId = "connection",
                        onSelect = {},
                    )
                }

                MaiSection(title = "按钮") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            MaiButton(text = "主要", onClick = {})
                            MaiButton(text = "次要", onClick = {}, style = MaiButtonStyle.Secondary)
                            MaiButton(text = "文字", onClick = {}, style = MaiButtonStyle.Text)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            MaiButton(text = "加载中", onClick = {}, loading = true)
                            MaiButton(text = "不可用", onClick = {}, enabled = false)
                            MaiIconButton(icon = MaiIcons.Action.add, contentDescription = "添加", onClick = {})
                            MaiIconButton(icon = MaiIcons.Action.delete, contentDescription = "删除", onClick = {})
                        }
                    }
                }

                MaiSection(title = "容器") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiCard(title = "卡片标题") {
                            MaiText(text = "卡片内容，使用设计系统的卡片间距。", role = MaiTextRole.Body)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            MaiStatusPill(text = "运行中", status = MaiStatus.Success)
                            MaiStatusPill(text = "已断开", status = MaiStatus.Danger)
                            MaiStatusPill(text = "未知")
                        }
                    }
                }

                MaiSection(title = "列表与筛选") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiListRow(
                            title = "实例地址",
                            subtitle = "http://192.168.1.2:8000",
                            onClick = {},
                        )
                        MaiListRow(
                            title = "只读行",
                            subtitle = "不可点击",
                        )
                        MaiFilterBar(
                            options =
                                listOf(
                                    MaiFilterOption(id = "all", label = "全部"),
                                    MaiFilterOption(id = "person", label = "人物"),
                                    MaiFilterOption(id = "jargon", label = "黑话"),
                                ),
                            selectedId = "all",
                            onSelect = {},
                        )
                    }
                }

                MaiSection(title = "状态") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiEmptyState(
                            title = "还没有记录",
                            description = "创建第一条记录后会显示在这里。",
                            actionLabel = "新建",
                            onAction = {},
                        )
                        MaiErrorState(
                            title = "无法连接实例",
                            description = "检查网络与实例地址后重试。",
                            onRetry = {},
                        )
                        MaiLoadingState(description = "正在加载实例列表")
                        MaiProgress(progress = 0.42f)
                        MaiProgress(progress = null)
                    }
                }

                MaiSection(title = "输入") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiTextField(value = "默认内容", onValueChange = {}, label = "名称")
                        MaiNumberField(value = "-42", onValueChange = {}, label = "偏移量")
                        MaiSecretField(state = rememberTextFieldState(initialText = "hunter2"), label = "访问令牌")
                    }
                }

                MaiSection(title = "选择与开关") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiSwitch(checked = true, onCheckedChange = {}, label = "启用自动保存")
                        MaiSwitch(checked = false, onCheckedChange = {}, label = "启用通知")
                        MaiSwitch(checked = true, onCheckedChange = {}, label = "不可用开关", enabled = false)
                        MaiSelectField(
                            options =
                                listOf(
                                    MaiSelectOption(id = "openai", label = "OpenAI", description = "兼容 OpenAI 接口"),
                                    MaiSelectOption(id = "gemini", label = "Gemini", description = "Google Gemini 接口"),
                                    MaiSelectOption(id = "custom", label = "自定义", enabled = false),
                                ),
                            selectedId = "openai",
                            onSelect = {},
                            label = "客户端类型",
                        )
                    }
                }

                MaiSection(title = "滑块与标签") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiSlider(
                            value = 0.7f,
                            onValueChange = {},
                            range = 0f..2f,
                            steps = 19,
                            label = "温度",
                            valueText = "0.70",
                        )
                        MaiSlider(
                            value = 2f,
                            onValueChange = {},
                            range = 0f..4f,
                            steps = 3,
                            label = "重试次数",
                            valueText = "2",
                        )
                        MaiTagsField(
                            values = listOf("maibot", "chat", "生产环境"),
                            onValuesChange = {},
                            label = "关键词",
                        )
                    }
                }

                MaiSection(title = "底部面板") {
                    Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
                        MaiBottomSheet(expanded = false, onExpandedChange = {}) {
                            MaiText(text = "半展开状态的面板内容", role = MaiTextRole.Body)
                        }
                    }
                }
            }
        }
    }
}
