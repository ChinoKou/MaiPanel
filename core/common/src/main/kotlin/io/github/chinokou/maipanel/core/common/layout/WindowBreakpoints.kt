package io.github.chinokou.maipanel.core.common.layout

/**
 * 宽窗口下改用右侧面板的窗口宽度断点（docs/ARCHITECTURE.md §11.3）。
 *
 * 导航的底部面板与页内编辑浮层共用这一个断点，600dp 起统一显示右侧面板；
 * 放在 JVM 模块里让 Android 界面与导航实现读取同一份取值。
 */
public const val SIDE_PANEL_MIN_WIDTH_DP: Int = 600
