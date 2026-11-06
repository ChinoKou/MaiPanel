package io.github.chinokou.maipanel.core.designsystem.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/** 主题样本：颜色角色、状态色、领域色与文字样式，浅色与深色共用一套内容。 */
@Composable
internal fun ThemeSpecimen(
    darkTheme: Boolean,
    style: MaiThemeStyle = MaiThemeStyle.Original,
    contrast: Float = 0f,
    dynamicColor: Boolean = false,
) {
    MaiTheme(
        style = style,
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        contrast = contrast,
    ) {
        MaiSurface(
            kind = MaiSurfaceKind.Shell,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(MaiSpacing.page),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiText(text = "主题样本", role = MaiTextRole.Title)
                MaiText(
                    text = if (darkTheme) "深色方案" else "浅色方案",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    ColorSwatch(label = "primary", color = MaterialTheme.colorScheme.primary)
                    ColorSwatch(label = "container", color = MaterialTheme.colorScheme.primaryContainer)
                    ColorSwatch(label = "secondary", color = MaterialTheme.colorScheme.secondary)
                    ColorSwatch(label = "tertiary", color = MaterialTheme.colorScheme.tertiary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    ColorSwatch(label = "surface", color = MaiColor.surface)
                    ColorSwatch(label = "variant", color = MaiColor.surfaceVariant)
                    ColorSwatch(label = "border", color = MaiColor.border)
                    ColorSwatch(label = "error", color = MaterialTheme.colorScheme.error)
                }

                MaiText(text = "状态", role = MaiTextRole.Subtitle)
                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiStatusPill(text = "成功", status = MaiStatus.Success)
                    MaiStatusPill(text = "警告", status = MaiStatus.Warning)
                    MaiStatusPill(text = "危险", status = MaiStatus.Danger)
                    MaiStatusPill(text = "信息", status = MaiStatus.Info)
                }

                MaiText(text = "领域", role = MaiTextRole.Subtitle)
                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiColor.domains.forEach { domain ->
                        Box(
                            modifier =
                                Modifier
                                    .size(width = 40.dp, height = 24.dp)
                                    .background(color = domain, shape = MaiShape.pill),
                        )
                    }
                }

                MaiText(text = "文字样式", role = MaiTextRole.Subtitle)
                MaiText(text = "标题", role = MaiTextRole.Title)
                MaiText(text = "副标题", role = MaiTextRole.Subtitle)
                MaiText(text = "正文样式，用于说明一段内容。", role = MaiTextRole.Body)
                MaiText(text = "辅助说明", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                MaiText(text = "1,234,567", role = MaiTextRole.Number)
                MaiText(text = "{\"status\":\"ok\"}", role = MaiTextRole.Code)

                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiButton(text = "主要", onClick = {})
                    MaiButton(text = "次要", onClick = {}, style = MaiButtonStyle.Secondary)
                    MaiButton(text = "文字", onClick = {}, style = MaiButtonStyle.Text)
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    label: String,
    color: Color,
) {
    Column(
        modifier = Modifier.size(width = 72.dp, height = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 72.dp, height = 32.dp)
                    .background(color = color, shape = MaiShape.field),
        )
        MaiText(text = label, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
    }
}
