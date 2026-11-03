package io.github.chinokou.maipanel.core.ui.secure

import android.content.ClipData
import android.content.ClipDescription
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 敏感内容的剪贴板写入（docs/ARCHITECTURE.md §9.2 第 2 条）。
 *
 * 写入的内容在 Android 13 及以上标记为敏感；[label] 只写用途，系统剪贴板界面会显示它。
 */
public class SensitiveClipboard internal constructor(
    private val clipboard: Clipboard,
) {
    /** 复制 [text]，并把 [label] 作为用途说明写进剪贴板。 */
    public suspend fun copy(
        label: String,
        text: String,
    ) {
        val clipData: ClipData = ClipData.newPlainText(label, text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clipData.description.extras =
                PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
        }
        clipboard.setClipEntry(clipData.toClipEntry())
    }
}

/** 取得当前组合的敏感剪贴板。 */
@Composable
public fun rememberSensitiveClipboard(): SensitiveClipboard {
    val clipboard: Clipboard = LocalClipboard.current
    return remember(clipboard) { SensitiveClipboard(clipboard = clipboard) }
}

@MaiPreviews
@Composable
private fun SensitiveClipboardPreview() {
    val clipboard: SensitiveClipboard = rememberSensitiveClipboard()
    val scope: CoroutineScope = rememberCoroutineScope()
    MaiPreviewSurface {
        Column(
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiText(text = "访问令牌")
            MaiButton(
                text = "复制",
                onClick = { scope.launch { clipboard.copy(label = "访问令牌", text = "sample-token") } },
            )
        }
    }
}
