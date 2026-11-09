// 由 core:designsystem/src/main/icons 的 SVG 源文件生成，禁止手改；重新生成的方法见 docs/ARCHITECTURE.md §11.4
// 内容校验值（SHA-256）：d623fb18dcfaf47b8d681f9995bdbfd890c37ab61e876397918dcd6069e90609
package io.github.chinokou.maipanel.core.designsystem.icon.generated

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin

/** 图标的一条路径；`filled` 为 true 时使用填充而不是描边。 */
internal data class MaiIconPath(
    val pathData: String,
    val filled: Boolean,
)

/** 一个图标在一个变体下的矢量数据。 */
internal data class MaiIconVector(
    val id: String,
    val autoMirror: Boolean,
    val strokeLineWidth: Float,
    val strokeLineCap: StrokeCap,
    val strokeLineJoin: StrokeJoin,
    val paths: List<MaiIconPath>,
)

/** 圆头变体：线宽 1.8、圆头端点与圆角连接。 */
internal val roundIconVectors: List<MaiIconVector> =
    listOf(
        MaiIconVector(
            id = "about",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 17h.01",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "add",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M5 12h14",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 5v14",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "back",
            autoMirror = true,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m12 19-7-7 7-7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 12H5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bell",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10.268 21a2 2 0 0 0 3.464 0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0" +
                                " 4.499-1.411 5.956-2.738 7.326",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "chat",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1" +
                                " 2-2h16a2 2 0 0 1 2 2z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "check",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M20 6 9 17l-5-5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "close",
            autoMirror = true,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M18 6 6 18",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m6 6 12 12",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "collapse",
            autoMirror = true,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m18 15-6-6-6 6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "config",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10 5H3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 19H3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 3v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M16 17v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 12h-9",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 19h-5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 5h-7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 10v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 12H3",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "connection",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "copy",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 10 8 H 20 A 2 2 0 0 1 22 10 V 20 A 2 2 0 0 1 20 22 H 10 A 2 2 0 0 1 8 20 V 10 A 2 2 0 0 1 10 8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "delete",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10 11v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 11v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M3 6h18",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "edit",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0" +
                                " .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m15 5 4 4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "error",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12 8 L 12 12",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12 16 L 12.01 16",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "expand",
            autoMirror = true,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m6 9 6 6 6-6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "expert",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m7 11 2-2-2-2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M11 13h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5 3 H 19 A 2 2 0 0 1 21 5 V 19 A 2 2 0 0 1 19 21 H 5 A 2 2 0 0 1 3 19 V 5 A 2 2 0 0 1 5 3 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "eye-off",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14.084 14.158a3 3 0 0 1-4.242-4.242",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m2 2 20 20",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "eye",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "files",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 2h-4a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2V8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M16.706 2.706A2.4 2.4 0 0 0 15 2v5a1 1 0 0 0 1 1h5a2.4 2.4 0 0 0-.706-1.706z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M5 7a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h8a2 2 0 0 0 1.732-1",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "filter",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M10 20a1 1 0 0 0 .553.895l2 1A1 1 0 0 0 14 21v-7a2 2 0 0 1 .517-1.341L21.74 4.67A1 1 0 0 0 21 3H3a1" +
                                " 1 0 0 0-.742 1.67l7.225 7.989A2 2 0 0 1 10 14z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "forward",
            autoMirror = true,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m9 18 6-6-6-6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "home",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "info",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 16v-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 8h.01",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "journal",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M2 6h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 10h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 14h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 18h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 2 H 18 A 2 2 0 0 1 20 4 V 20 A 2 2 0 0 1 18 22 H 6 A 2 2 0 0 1 4 20 V 4 A 2 2 0 0 1 6 2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.5 8h5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.5 12H16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.5 16H14",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "language",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m5 8 6 6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m4 14 6-6 2-3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 5h12",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 2h1",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m22 22-5-10-5 10",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 18h6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "learning",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M21.42 10.922a1 1 0 0 0-.019-1.838L12.83 5.18a2 2 0 0 0-1.66 0L2.6 9.08a1 1 0 0 0 0 1.832l8.57" +
                                " 3.908a2 2 0 0 0 1.66 0z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M22 10v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 12.5V16a6 3 0 0 0 12 0v-3.5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "lock",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 11V7a5 5 0 0 1 10 0v4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "memory",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 5v16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M20.001 19A2 2 0 0022 17V5a2 2 0 00-1.999-2L16 3.002A5 5 0 0012 5a5 5 0 00-4-2H4a2 2 0 00-2 2v12a2 2" +
                                " 0 001.999 2H8a5 5 0 014 2 5 5 0 014-2z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "menu",
            autoMirror = true,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M4 5h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 12h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 19h16",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "models",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 18V5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M15 13a4.17 4.17 0 01-3-4 4.17 4.17 0 01-3 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.707 6.294A3 3 0 1012 5a3 3 0 10-5.707 1.294",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.996 5.125a4 4 0 012.526 5.77",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M18 18a4 4 0 002-7.465",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19.967 17.482a4 4 0 11-7.967.517 4 4 0 11-7.967-.517",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 18a4 4 0 01-2-7.465",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6.004 5.125a4 4 0 00-2.526 5.77",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "monitor",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35" +
                                " 8.36A2 2 0 0 1 4.49 12H2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "more",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 11 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 18 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "plugins",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414" +
                                " 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474" +
                                " 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015" +
                                " 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1" +
                                " 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "refresh",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 3v5h-5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 16H3v5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "save",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15.2 3a2 2 0 0 1 1.4.6l3.8 3.8a2 2 0 0 1 .6 1.4V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17 21v-7a1 1 0 0 0-1-1H8a1 1 0 0 0-1 1v7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 3v4a1 1 0 0 0 1 1h7",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "search",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m21 21-4.34-4.34",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3 11 a 8 8 0 1 0 16 0 a 8 8 0 1 0 -16 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "server",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4 2 H 20 A 2 2 0 0 1 22 4 V 8 A 2 2 0 0 1 20 10 H 4 A 2 2 0 0 1 2 8 V 4 A 2 2 0 0 1 4 2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4 14 H 20 A 2 2 0 0 1 22 16 V 20 A 2 2 0 0 1 20 22 H 4 A 2 2 0 0 1 2 20 V 16 A 2 2 0 0 1 4 14 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 6 L 6.01 6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 18 L 6.01 18",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "settings",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34" +
                                " 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0" +
                                " 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35" +
                                " 6.051a2.34 2.34 0 0 0 3.319-1.915",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9 12 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "sort",
            autoMirror = true,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m21 16-4 4-4-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17 20V4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m3 8 4-4 4 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 4v16",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "stats",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M3 3v16a2 2 0 0 0 2 2h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M18 17V9",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M13 17V5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 17v-3",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "terminal",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 19h8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m4 17 6-6-6-6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "theme",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0" +
                                " 1-1.4 2.8z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13 6.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17 10.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 12.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8 7.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "transfer",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M8 3 4 7l4 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 7h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m16 21 4-4-4-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M20 17H4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "warning",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 9v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 17h.01",
                        filled = false,
                    ),
                ),
        ),
    )

/** 方头变体：线宽 2.5、方头端点与尖角连接。 */
internal val squareIconVectors: List<MaiIconVector> =
    listOf(
        MaiIconVector(
            id = "about",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 17h.01",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "add",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M5 12h14",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 5v14",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "back",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m12 19-7-7 7-7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 12H5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bell",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10.268 21a2 2 0 0 0 3.464 0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0" +
                                " 4.499-1.411 5.956-2.738 7.326",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "chat",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1" +
                                " 2-2h16a2 2 0 0 1 2 2z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "check",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M20 6 9 17l-5-5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "close",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M18 6 6 18",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m6 6 12 12",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "collapse",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m18 15-6-6-6 6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "config",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10 5H3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 19H3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 3v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M16 17v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 12h-9",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 19h-5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 5h-7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 10v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 12H3",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "connection",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "copy",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 10 8 H 20 A 2 2 0 0 1 22 10 V 20 A 2 2 0 0 1 20 22 H 10 A 2 2 0 0 1 8 20 V 10 A 2 2 0 0 1 10 8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "delete",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10 11v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 11v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M3 6h18",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "edit",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0" +
                                " .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m15 5 4 4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "error",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12 8 L 12 12",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12 16 L 12.01 16",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "expand",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m6 9 6 6 6-6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "expert",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m7 11 2-2-2-2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M11 13h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5 3 H 19 A 2 2 0 0 1 21 5 V 19 A 2 2 0 0 1 19 21 H 5 A 2 2 0 0 1 3 19 V 5 A 2 2 0 0 1 5 3 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "eye-off",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14.084 14.158a3 3 0 0 1-4.242-4.242",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m2 2 20 20",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "eye",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "files",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 2h-4a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2V8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M16.706 2.706A2.4 2.4 0 0 0 15 2v5a1 1 0 0 0 1 1h5a2.4 2.4 0 0 0-.706-1.706z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M5 7a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h8a2 2 0 0 0 1.732-1",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "filter",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M10 20a1 1 0 0 0 .553.895l2 1A1 1 0 0 0 14 21v-7a2 2 0 0 1 .517-1.341L21.74 4.67A1 1 0 0 0 21 3H3a1" +
                                " 1 0 0 0-.742 1.67l7.225 7.989A2 2 0 0 1 10 14z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "forward",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m9 18 6-6-6-6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "home",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "info",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 2 12 a 10 10 0 1 0 20 0 a 10 10 0 1 0 -20 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 16v-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 8h.01",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "journal",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M2 6h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 10h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 14h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 18h4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 2 H 18 A 2 2 0 0 1 20 4 V 20 A 2 2 0 0 1 18 22 H 6 A 2 2 0 0 1 4 20 V 4 A 2 2 0 0 1 6 2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.5 8h5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.5 12H16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M9.5 16H14",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "language",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m5 8 6 6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m4 14 6-6 2-3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M2 5h12",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 2h1",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m22 22-5-10-5 10",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M14 18h6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "learning",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M21.42 10.922a1 1 0 0 0-.019-1.838L12.83 5.18a2 2 0 0 0-1.66 0L2.6 9.08a1 1 0 0 0 0 1.832l8.57" +
                                " 3.908a2 2 0 0 0 1.66 0z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M22 10v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 12.5V16a6 3 0 0 0 12 0v-3.5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "lock",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 11V7a5 5 0 0 1 10 0v4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "memory",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 5v16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M20.001 19A2 2 0 0022 17V5a2 2 0 00-1.999-2L16 3.002A5 5 0 0012 5a5 5 0 00-4-2H4a2 2 0 00-2 2v12a2 2" +
                                " 0 001.999 2H8a5 5 0 014 2 5 5 0 014-2z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "menu",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M4 5h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 12h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 19h16",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "models",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 18V5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M15 13a4.17 4.17 0 01-3-4 4.17 4.17 0 01-3 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.707 6.294A3 3 0 1012 5a3 3 0 10-5.707 1.294",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.996 5.125a4 4 0 012.526 5.77",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M18 18a4 4 0 002-7.465",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19.967 17.482a4 4 0 11-7.967.517 4 4 0 11-7.967-.517",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 18a4 4 0 01-2-7.465",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6.004 5.125a4 4 0 00-2.526 5.77",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "monitor",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35" +
                                " 8.36A2 2 0 0 1 4.49 12H2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "more",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 11 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 18 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4 12 a 1 1 0 1 0 2 0 a 1 1 0 1 0 -2 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "plugins",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414" +
                                " 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474" +
                                " 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015" +
                                " 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1" +
                                " 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "refresh",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 3v5h-5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 16H3v5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "save",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15.2 3a2 2 0 0 1 1.4.6l3.8 3.8a2 2 0 0 1 .6 1.4V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17 21v-7a1 1 0 0 0-1-1H8a1 1 0 0 0-1 1v7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 3v4a1 1 0 0 0 1 1h7",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "search",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m21 21-4.34-4.34",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3 11 a 8 8 0 1 0 16 0 a 8 8 0 1 0 -16 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "server",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4 2 H 20 A 2 2 0 0 1 22 4 V 8 A 2 2 0 0 1 20 10 H 4 A 2 2 0 0 1 2 8 V 4 A 2 2 0 0 1 4 2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4 14 H 20 A 2 2 0 0 1 22 16 V 20 A 2 2 0 0 1 20 22 H 4 A 2 2 0 0 1 2 20 V 16 A 2 2 0 0 1 4 14 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 6 L 6.01 6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 18 L 6.01 18",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "settings",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34" +
                                " 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0" +
                                " 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35" +
                                " 6.051a2.34 2.34 0 0 0 3.319-1.915",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9 12 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "sort",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m21 16-4 4-4-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17 20V4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m3 8 4-4 4 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 4v16",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "stats",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M3 3v16a2 2 0 0 0 2 2h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M18 17V9",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M13 17V5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 17v-3",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "terminal",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 19h8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m4 17 6-6-6-6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "theme",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0" +
                                " 1-1.4 2.8z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13 6.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17 10.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6 12.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8 7.5 a 0.5 0.5 0 1 0 1 0 a 0.5 0.5 0 1 0 -1 0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "transfer",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M8 3 4 7l4 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M4 7h16",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m16 21 4-4-4-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M20 17H4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "warning",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 9v4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 17h.01",
                        filled = false,
                    ),
                ),
        ),
    )

/** 图标源数据的内容校验值（docs/ARCHITECTURE.md R12）。 */
internal const val ICON_CONTENT_SHA256: String = "d623fb18dcfaf47b8d681f9995bdbfd890c37ab61e876397918dcd6069e90609"
