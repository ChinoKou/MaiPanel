package io.github.chinokou.maipanel.core.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 通用对话消息气泡，适配原版圆角与千禧方角加结构线材质（docs/ARCHITECTURE.md §11.5）。
 */
@Composable
public fun MaiMessageBubble(
    isOutgoing: Boolean,
    modifier: Modifier = Modifier,
    highlightBorderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backgroundTint: Color =
        if (isOutgoing) {
            MaiColor.accent.copy(alpha = 0.14f)
        } else {
            MaiColor.surface
        }
    val borderColor: Color =
        highlightBorderColor
            ?: if (isOutgoing) {
                MaiColor.accent.copy(alpha = 0.45f)
            } else {
                MaiColor.border.copy(alpha = 0.7f)
            }
    Column(
        modifier =
            modifier
                .widthIn(min = 56.dp, max = 560.dp)
                .clip(MaiShape.card)
                .background(backgroundTint, MaiShape.card)
                .border(if (highlightBorderColor != null) 2.dp else 1.dp, borderColor, MaiShape.card)
                .padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        content = content,
    )
}

/**
 * 通用引用回复摘要块，支持点击定位到被引用消息。
 */
@Composable
public fun MaiReplyQuoteBlock(
    senderName: String,
    contentPreview: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.field,
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.inline, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .width(3.dp)
                        .background(MaiColor.accent, MaiShape.pill)
                        .padding(vertical = 14.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (senderName.isNotBlank()) {
                    MaiText(
                        text = senderName,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.AccentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MaiText(
                    text = contentPreview,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
