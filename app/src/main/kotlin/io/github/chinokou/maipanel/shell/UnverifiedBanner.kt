package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.designsystem.component.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 版本未经验证的全局提示条（docs/ARCHITECTURE.md §3 第 2 条、§10.1）。
 *
 * 服务端版本高于已验证的上限时，会话照常就绪，提示条给出结论与支持的版本范围；范围文本读取
 * `CoreCompatibility` 常量，不写具体版本号（R9）。
 */
@Composable
internal fun UnverifiedBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaiColor.surfaceVariant,
        contentColor = MaiColor.content,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiIcon(imageVector = MaiIcons.Status.warning, contentDescription = null, tint = MaiColor.warning)
                MaiText(text = stringResource(R.string.shell_unverified_title), role = MaiTextRole.Subtitle)
            }
            MaiText(
                text =
                    stringResource(
                        R.string.shell_unverified_message,
                        CoreCompatibility.MIN_SUPPORTED.toString(),
                        CoreCompatibility.MAX_SUPPORTED.toString(),
                    ),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}
