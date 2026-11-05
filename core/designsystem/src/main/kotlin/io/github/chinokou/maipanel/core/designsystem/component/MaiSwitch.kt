package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 开关：整行可点击，状态描述为开或关（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 可点击节点带 `Role.Switch` 语义，读屏软件按开关播报并由 [stateDescription] 读出当前状态；
 * Material3 的开关本体不接收输入，避免同一行出现两个可点击节点。
 *
 * @param checked 是否打开。
 * @param onCheckedChange 状态变化回调。
 * @param label 开关文字。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param stateDescription 状态描述；为空时使用开或关，传入的文字带原因时由它一并播报（如不可用原因）。
 */
@Composable
public fun MaiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateDescription: String? = null,
) {
    val stateText: String =
        stateDescription
            ?: stringResource(if (checked) R.string.mai_switch_on else R.string.mai_switch_off)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).semantics { this.stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(text = label, role = MaiTextRole.Body, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@MaiPreviews
@Composable
private fun MaiSwitchPreview() {
    MaiPreviewSurface {
        MaiSwitch(checked = true, onCheckedChange = {}, label = "启用自动保存")
        MaiSwitch(checked = false, onCheckedChange = {}, label = "启用通知")
        MaiSwitch(checked = true, onCheckedChange = {}, label = "不可用开关", enabled = false)
    }
}
