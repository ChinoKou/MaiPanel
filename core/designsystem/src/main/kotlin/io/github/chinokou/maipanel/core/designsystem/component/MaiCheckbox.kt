package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 复选框：方框在文字左侧，整行可点击。
 *
 * 可点击节点带 `Role.Checkbox` 语义，读屏软件按复选框播报，并由 [stateDescription] 读出选中状态；
 * 方框自绘：方形边框与线框，选中时取强调色并显示对勾。
 *
 * @param checked 是否选中。
 * @param onCheckedChange 状态变化回调。
 * @param label 复选框文字。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param stateDescription 状态描述；为空时使用已选中或未选中。
 * @param alignEnd 方框与文字这一组是否贴整行右侧；关闭时从整行左侧开始。
 */
@Composable
public fun MaiCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateDescription: String? = null,
    alignEnd: Boolean = false,
) {
    val stateText: String =
        stateDescription
            ?: stringResource(if (checked) R.string.mai_checkbox_checked else R.string.mai_checkbox_unchecked)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange,
                ).semantics {
                    this.stateDescription = stateText
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
    ) {
        CheckboxBox(checked = checked, enabled = enabled)
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        MaiText(
            text = label,
            role = MaiTextRole.Body,
            tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
            modifier = if (alignEnd) Modifier else Modifier.weight(1f),
        )
    }
}

/** 紧凑型无文字复选框，适用于列表卡片前导批量选择，保证最小触摸目标与读屏语义。 */
@Composable
public fun MaiCompactCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compactSize: Boolean = false,
) {
    val stateText: String =
        stringResource(if (checked) R.string.mai_checkbox_checked else R.string.mai_checkbox_unchecked)
    val sizeModifier: Modifier =
        if (compactSize) {
            modifier.size(MaiComponentMetrics.checkboxBoxSize)
        } else {
            modifier
                .minimumInteractiveComponentSize()
                .size(MaiSize.touchTarget)
        }
    Box(
        modifier =
            sizeModifier
                .clip(MaiShape.field)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange,
                ).semantics {
                    this.contentDescription = contentDescription
                    this.stateDescription = stateText
                },
        contentAlignment = Alignment.Center,
    ) {
        CheckboxBox(checked = checked, enabled = enabled)
    }
}

/** 自绘的方形复选框：24dp 方框，选中时填充强调色并显示对勾。 */
@Composable
private fun CheckboxBox(
    checked: Boolean,
    enabled: Boolean,
) {
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = tokens.depth.lineWidth
    val fill =
        when {
            !enabled -> MaiColor.contentDisabled.copy(alpha = DISABLED_ALPHA)
            checked -> MaiColor.accent
            else -> MaiColor.screen
        }
    Box(
        modifier =
            Modifier
                .size(MaiComponentMetrics.checkboxBoxSize)
                .background(color = fill, shape = MaiShape.field)
                .border(width = borderWidth, color = MaiColor.border, shape = MaiShape.field)
                .testTag(MaiTestTags.CHECKBOX_BOX),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            MaiIcon(
                ref = MaiIcons.Status.success,
                contentDescription = null,
                tint = if (enabled) MaiColor.onAccent else MaiColor.contentDisabled,
                modifier = Modifier.size(MaiComponentMetrics.checkboxIconSize),
            )
        }
    }
}

/** 不可用方框的不透明度。 */
private const val DISABLED_ALPHA: Float = 0.24f

@MaiPreviews
@Composable
private fun MaiCheckboxPreview() {
    MaiPreviewSurface {
        MaiCheckbox(checked = true, onCheckedChange = {}, label = "自动登录")
        MaiCheckbox(checked = false, onCheckedChange = {}, label = "记住令牌")
        MaiCheckbox(checked = false, onCheckedChange = {}, label = "贴右侧", alignEnd = true)
        MaiCheckbox(checked = true, onCheckedChange = {}, label = "不可用", enabled = false)
    }
}
