package io.github.chinokou.maipanel.core.designsystem.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import io.github.chinokou.maipanel.core.designsystem.font.MaiFonts
import io.github.chinokou.maipanel.core.designsystem.font.pixelTextStyle
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/** 字体样本的八行文字，按界面语言取中英文样例。 */
private data class FontSampleText(
    val pixelLatin: String,
    val mono: String,
    val mixed: String,
    val numeric: String,
    val chineseFallback: String,
    val monoPath: String,
    val body: String,
    val label: String,
)

private val chineseSample: FontSampleText =
    FontSampleText(
        pixelLatin = "像素拉丁 DEPARTURE MONO 0123456789",
        mono = "等宽 JETBRAINS MONO {\"status\":\"ok\"}",
        mixed = "像素拉丁与中文混排：麦麦面板 MaiPanel",
        numeric = "大号像素数字 12:34:56",
        chineseFallback = "中文回退使用系统字体",
        monoPath = "等宽路径 /api/files/transfers",
        body = "正文样式保持常规字重",
        label = "按钮与导航标签",
    )

private val englishSample: FontSampleText =
    FontSampleText(
        pixelLatin = "PIXEL DEPARTURE MONO 0123456789",
        mono = "MONO JETBRAINS MONO {\"status\":\"ok\"}",
        mixed = "Latin and Chinese mixed: 麦麦面板 MaiPanel",
        numeric = "LARGE PIXEL DIGITS 12:34:56",
        chineseFallback = "Chinese falls back to the system font",
        monoPath = "Mono path /api/files/transfers",
        body = "Body text keeps the regular weight",
        label = "Button and navigation labels",
    )

/** 字体样本：像素拉丁、等宽与中英混排的字体回退，文字按界面语言切换。 */
@Composable
internal fun FontSpecimen() {
    val locales = LocalConfiguration.current.locales
    val language: String = if (locales.isEmpty()) "zh" else locales.get(0).language
    val sample: FontSampleText = if (language == "zh") chineseSample else englishSample
    MaiTheme(dynamicColor = false) {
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
                Text(
                    text = sample.pixelLatin,
                    style = MaiFonts.pixelTextStyle(MaiTypography.body),
                )
                Text(
                    text = sample.mono,
                    style = MaiTypography.code.copy(fontFamily = MaiFonts.mono),
                )
                Text(text = sample.mixed, style = MaiTypography.body)
                Text(
                    text = sample.numeric,
                    style = MaiFonts.pixelTextStyle(MaiTypography.numeric),
                )
                Text(text = sample.chineseFallback, style = MaiTypography.body)
                Text(text = sample.monoPath, style = MaiTypography.code)
                Text(text = sample.body, style = MaiTypography.body)
                Text(text = sample.label, style = MaiTypography.label)
            }
        }
    }
}
