package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 可排序网格的封装（docs/ARCHITECTURE.md §11.2、R10）。 */
@RunWith(AndroidJUnit4::class)
class ReorderableGridTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dragHandleStartsReorderAndReportsIndices() {
        var order: List<String> by mutableStateOf(listOf("first", "second", "third", "fourth"))
        val moves: MutableList<Pair<Int, Int>> = mutableListOf()
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                val gridState = rememberLazyGridState()
                val reorderState =
                    rememberMaiReorderableGridState(gridState) { from, to ->
                        moves += from to to
                        order = moveForTest(order, from, to)
                    }
                LazyVerticalGrid(columns = GridCells.Fixed(2), state = gridState) {
                    items(order.size, key = { index -> order[index] }) { index ->
                        val id: String = order[index]
                        MaiReorderableGridItem(state = reorderState, key = id) { _ ->
                            val handleModifier: Modifier = Modifier.testTag("handle-$id").dragHandle()
                            MaiSurface(
                                kind = MaiSurfaceKind.Panel,
                                modifier = Modifier.height(80.dp),
                            ) {
                                MaiIcon(
                                    ref = MaiIcons.Action.drag,
                                    contentDescription = "拖动 $id",
                                    modifier = handleModifier,
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("handle-first").performTouchInput {
            down(center)
            advanceEventTime(20)
            moveBy(
                androidx.compose.ui.geometry
                    .Offset(0f, 40f),
            )
            advanceEventTime(20)
            moveBy(
                androidx.compose.ui.geometry
                    .Offset(0f, 40f),
            )
            advanceEventTime(20)
            moveBy(
                androidx.compose.ui.geometry
                    .Offset(0f, 40f),
            )
            advanceEventTime(20)
            moveBy(
                androidx.compose.ui.geometry
                    .Offset(0f, 40f),
            )
            up()
        }
        composeRule.waitForIdle()

        assertNotNull("拖动应该触发排序回调", moves.firstOrNull())
        assertEquals("被拖动的项从第 0 项开始", 0, moves.first().first)
    }

    private fun moveForTest(
        items: List<String>,
        from: Int,
        to: Int,
    ): List<String> {
        if (from !in items.indices || to !in items.indices) {
            return items
        }
        return items.toMutableList().apply {
            val moving: String = this[from]
            removeAt(from)
            add(to, moving)
        }
    }
}
