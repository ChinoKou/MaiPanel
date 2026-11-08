package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

/** 下拉菜单的位置计算（docs/ARCHITECTURE.md §11.4 第 3 条）。 */
class MaiSelectMenuPositionTest {
    private val provider: MaiSelectMenuPositionProvider = MaiSelectMenuPositionProvider(marginPx = MARGIN)

    @Test
    fun opensBelowTheAnchorWhenThereIsRoom() {
        val offset: IntOffset =
            provider.calculatePosition(
                anchorBounds = IntRect(left = 0, top = 100, right = 400, bottom = 200),
                windowSize = IntSize(width = 1000, height = 1000),
                layoutDirection = LayoutDirection.Ltr,
                popupContentSize = IntSize(width = 400, height = 300),
            )

        assertEquals(IntOffset(x = 0, y = 208), offset)
    }

    @Test
    fun opensAboveTheAnchorWhenTheBottomIsTight() {
        val offset: IntOffset =
            provider.calculatePosition(
                anchorBounds = IntRect(left = 0, top = 700, right = 400, bottom = 800),
                windowSize = IntSize(width = 1000, height = 1000),
                layoutDirection = LayoutDirection.Ltr,
                popupContentSize = IntSize(width = 400, height = 300),
            )

        assertEquals(IntOffset(x = 0, y = 392), offset)
    }

    @Test
    fun staysInsideTheWindowWhenNeitherSideFits() {
        val offset: IntOffset =
            provider.calculatePosition(
                anchorBounds = IntRect(left = 0, top = 400, right = 400, bottom = 500),
                windowSize = IntSize(width = 1000, height = 1000),
                layoutDirection = LayoutDirection.Ltr,
                popupContentSize = IntSize(width = 400, height = 700),
            )

        assertEquals(292, offset.y)
    }

    private companion object {
        const val MARGIN: Int = 8
    }
}
