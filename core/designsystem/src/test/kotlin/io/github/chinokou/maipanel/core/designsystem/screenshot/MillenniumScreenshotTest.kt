package io.github.chinokou.maipanel.core.designsystem.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.component.MaiBottomSheet
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationLayout
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationSuite
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 千禧主题的导航套件、对话框与底部面板截图基线（docs/ARCHITECTURE.md §13、§11.10）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MillenniumScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val threeItems: List<MaiNavigationItem> =
        listOf(
            MaiNavigationItem(id = "home", label = "首页", icon = MaiIcons.Navigation.home),
            MaiNavigationItem(id = "chat", label = "麦麦聊天", icon = MaiIcons.Domain.chat),
            MaiNavigationItem(id = "journal", label = "麦麦日志", icon = MaiIcons.Domain.journal),
        )

    private val fiveItems: List<MaiNavigationItem> =
        threeItems +
            listOf(
                MaiNavigationItem(id = "settings", label = "设置", icon = MaiIcons.Navigation.settings),
                MaiNavigationItem(id = "about", label = "关于", icon = MaiIcons.Status.info),
            )

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumNavigationBottomThree() {
        composeRule.setContent {
            MillenniumHost {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                    MaiNavigationSuite(items = threeItems, selectedId = "chat", onSelect = {})
                }
            }
        }
        composeRule.onRoot().captureRoboImage("millennium-navigation-bottom-three.png")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumNavigationBottomFive() {
        composeRule.setContent {
            MillenniumHost {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                    MaiNavigationSuite(items = fiveItems, selectedId = "home", onSelect = {})
                }
            }
        }
        composeRule.onRoot().captureRoboImage("millennium-navigation-bottom-five.png")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumNavigationRail() {
        composeRule.setContent {
            MillenniumHost {
                MaiNavigationSuite(
                    items = threeItems,
                    selectedId = "journal",
                    onSelect = {},
                    layout = MaiNavigationLayout.Rail,
                )
            }
        }
        composeRule.onRoot().captureRoboImage("millennium-navigation-rail.png")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumDialog() {
        composeRule.setContent {
            MillenniumHost {
                MaiDialog(
                    title = "删除记录",
                    text = "删除后无法恢复，确定继续吗？",
                    confirmLabel = "删除",
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNode(isDialog()).captureRoboImage("millennium-dialog.png")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumBottomSheet() {
        composeRule.setContent {
            MillenniumHost {
                MaiBottomSheet(expanded = false, onExpandedChange = {}) {
                    MaiText(text = "面板内容", role = MaiTextRole.Body)
                    MaiText(text = "切换展开状态时输入与选择保持不变。", tone = MaiTextTone.Secondary)
                }
            }
        }
        composeRule.onRoot().captureRoboImage("millennium-bottom-sheet.png")
    }

    /** 千禧主题下的机壳背景与页面边距。 */
    @Composable
    private fun MillenniumHost(content: @Composable () -> Unit) {
        MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false) {
            MaiSurface(
                kind = MaiSurfaceKind.Shell,
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
                ) {
                    content()
                }
            }
        }
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h800dp-mdpi"
    }
}
