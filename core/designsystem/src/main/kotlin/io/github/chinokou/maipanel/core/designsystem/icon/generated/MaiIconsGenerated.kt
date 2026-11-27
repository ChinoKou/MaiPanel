// 由 core:designsystem/src/main/icons 的 SVG 源文件生成，禁止手改；重新生成的方法见 docs/ARCHITECTURE.md §11.4
// 内容校验值（SHA-256）：c2117dea637d391a128ce07350a571226ef848f6c5d82895d020c3a6cf5a012f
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
            id = "attach-file",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0" +
                                " 8.485 8.485l8.379-8.551",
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
            id = "bot-agent",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 2.65 A 1.15 1.15 0 1 1 11.999 2.65 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 4.8 V 7.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 7.6 7.4 H 16.4 C 18.17 7.4 19.6 8.83 19.6 10.6 V 16.6 C 19.6 18.37 18.17 19.8 16.4 19.8 H 7.6 C" +
                                " 5.83 19.8 4.4 18.37 4.4 16.6 V 10.6 C 4.4 8.83 5.83 7.4 7.6 7.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 12.4 H 10.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.6 12.4 H 16.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.6 16.4 H 14.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-all-sections",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.3 3.5 H 8.2 A 1.8 1.8 0 0 1 10.0 5.3 V 8.2 A 1.8 1.8 0 0 1 8.2 10.0 H 5.3 A 1.8 1.8 0 0 1 3.5" +
                                " 8.2 V 5.3 A 1.8 1.8 0 0 1 5.3 3.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 15.8 3.5 H 18.7 A 1.8 1.8 0 0 1 20.5 5.3 V 8.2 A 1.8 1.8 0 0 1 18.7 10.0 H 15.8 A 1.8 1.8 0 0 1" +
                                " 14.0 8.2 V 5.3 A 1.8 1.8 0 0 1 15.8 3.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.3 14.0 H 8.2 A 1.8 1.8 0 0 1 10.0 15.8 V 18.7 A 1.8 1.8 0 0 1 8.2 20.5 H 5.3 A 1.8 1.8 0 0 1 3.5" +
                                " 18.7 V 15.8 A 1.8 1.8 0 0 1 5.3 14.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 15.8 14.0 H 18.7 A 1.8 1.8 0 0 1 20.5 15.8 V 18.7 A 1.8 1.8 0 0 1 18.7 20.5 H 15.8 A 1.8 1.8 0 0 1" +
                                " 14.0 18.7 V 15.8 A 1.8 1.8 0 0 1 15.8 14.0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-capabilities",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 10 8.5 H 14 C 14.83 8.5 15.5 9.17 15.5 10 V 14 C 15.5 14.83 14.83 15.5 14 15.5 H 10 C 9.17 15.5" +
                                " 8.5 14.83 8.5 14 V 10 C 8.5 9.17 9.17 8.5 10 8.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12 10.75 A 1.25 1.25 0 1 1 11.999 10.75 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 8.8 8.8 L 5.8 5.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.2 8.8 L 18.2 5.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.8 15.2 L 5.8 18.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.2 15.2 L 18.2 18.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4.6 3.15 A 1.45 1.45 0 1 1 4.599 3.15 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 19.4 3.15 A 1.45 1.45 0 1 1 19.399 3.15 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 4.6 17.95 A 1.45 1.45 0 1 1 4.599 17.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 19.4 17.95 A 1.45 1.45 0 1 1 19.399 17.95 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-chat",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 10.5 3.0 H 18.8 A 2.2 2.2 0 0 1 21.0 5.2 V 12.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.2 6.6 H 15.3 A 2.2 2.2 0 0 1 17.5 8.8 V 15.0 A 2.2 2.2 0 0 1 15.3 17.2 H 7.8 L 4.4 20.0 A 0.8" +
                                " 0.8 0 0 1 3.0 19.4 V 8.8 A 2.2 2.2 0 0 1 5.2 6.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5.9 11.9 A 1.0 1.0 0 1 0 7.9 11.9 A 1.0 1.0 0 1 0 5.9 11.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 9.25 11.9 A 1.0 1.0 0 1 0 11.25 11.9 A 1.0 1.0 0 1 0 9.25 11.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.6 11.9 A 1.0 1.0 0 1 0 14.6 11.9 A 1.0 1.0 0 1 0 12.6 11.9 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-computer",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 3.6 H 18.8 C 20.02 3.6 21.0 4.58 21.0 5.8 V 14.0 C 21.0 15.22 20.02 16.2 18.8 16.2 H 5.2 C" +
                                " 3.98 16.2 3.0 15.22 3.0 14.0 V 5.8 C 3.0 4.58 3.98 3.6 5.2 3.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 16.2 V 19.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.2 19.8 H 15.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.6 6.3 L 15.8 10.6 L 13.0 11.4 L 14.6 14.0 L 13.3 14.7 L 11.7 12.0 L 9.8 13.8 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-debug",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 12.0 6.8 C 14.8 6.8 16.8 8.9 16.8 11.8 V 15.0 C 16.8 17.8 14.65 19.8 12.0 19.8 C 9.35 19.8 7.2" +
                                " 17.8 7.2 15.0 V 11.8 C 7.2 8.9 9.2 6.8 12.0 6.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.3 11.2 H 16.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 11.2 V 19.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.6 7.3 L 7.4 4.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 14.4 7.3 L 16.6 4.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.2 12.0 H 3.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 16.8 12.0 H 20.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.2 15.8 L 4.0 18.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 16.8 15.8 L 20.0 18.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-desktop-pet",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 4.0 H 18.8 C 20.02 4.0 21.0 4.98 21.0 6.2 V 13.4 C 21.0 14.62 20.02 15.6 18.8 15.6 H 5.2 C" +
                                " 3.98 15.6 3.0 14.62 3.0 13.4 V 6.2 C 3.0 4.98 3.98 4.0 5.2 4.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 15.6 V 19.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.2 19.6 H 15.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.9 7.95 A 1.05 1.05 0 1 1 8.899 7.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 6.75 A 1.05 1.05 0 1 1 11.999 6.75 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 15.1 7.95 A 1.05 1.05 0 1 1 15.099 7.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 10.0 C 13.4 10.0 14.3 11.1 14.3 12.1 C 14.3 12.9 13.6 13.3 12.8 13.1 C 12.3 13.0 11.7 13.0" +
                                " 11.2 13.1 C 10.4 13.3 9.7 12.9 9.7 12.1 C 9.7 11.1 10.6 10.0 12.0 10.0 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-emoji",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.4 3.6 H 17.6 C 19.15 3.6 20.4 4.85 20.4 6.4 V 14.4 L 14.4 20.4 H 6.4 C 4.85 20.4 3.6 19.15 3.6" +
                                " 17.6 V 6.4 C 3.6 4.85 4.85 3.6 6.4 3.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 14.4 20.4 V 16.4 C 14.4 15.3 15.3 14.4 16.4 14.4 H 20.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.8 8.4 A 1.2 1.2 0 1 1 8.799 8.4 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 14.4 8.4 A 1.2 1.2 0 1 1 14.399 8.4 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 8.6 12.9 C 9.7 14.8 13.5 14.8 14.6 12.9",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-experimental",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 8.6 3.5 H 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 9.8 3.5 V 9.2 L 4.8 17.8 C 4.2 18.8 4.9 20.5 6.4 20.5 H 17.6 C 19.1 20.5 19.8 18.8 19.2 17.8 L" +
                                " 14.2 9.2 V 3.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.8 15.0 H 17.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.6 16.65 A 1.05 1.05 0 1 1 10.599 16.65 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 11.15 A 0.95 0.95 0 1 1 13.199 11.15 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-expression",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 5.4 16.4 C 6.2 11.2 11.0 5.4 18.6 4.4 C 19.4 4.3 19.7 4.6 19.6 5.4 C 18.6 13.0 12.8 17.8 7.6 18.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4.4 19.6 L 14.8 9.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.6 19.8 H 20.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 6.6 3.6 C 6.8 5.6 7.6 6.4 9.6 6.6 C 7.6 6.8 6.8 7.6 6.6 9.6 C 6.4 7.6 5.6 6.8 3.6 6.6 C 5.6 6.4" +
                                " 6.4 5.6 6.6 3.6 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-files",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 3.4 6.6 C 3.4 5.38 4.38 4.4 5.6 4.4 H 9.6 L 11.6 6.8 H 18.4 C 19.62 6.8 20.6 7.78 20.6 9.0 V 17.4" +
                                " C 20.6 18.62 19.62 19.6 18.4 19.6 H 5.6 C 4.38 19.6 3.4 18.62 3.4 17.4 V 6.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.4 13.8 H 16.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.4 12.25 A 1.55 1.55 0 1 1 13.399 12.25 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-http",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 3.4 A 8.6 8.6 0 1 1 11.999 3.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 12.0 H 20.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 3.4 C 7.2 7.2 7.2 16.8 12.0 20.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 3.4 C 16.8 7.2 16.8 16.8 12.0 20.6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-identity",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 4.7 5.0 H 19.3 A 2.2 2.2 0 0 1 21.5 7.2 V 17.3 A 2.2 2.2 0 0 1 19.3 19.5 H 4.7 A 2.2 2.2 0 0 1 2.5" +
                                " 17.3 V 7.2 A 2.2 2.2 0 0 1 4.7 5.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.15 10.2 A 1.65 1.65 0 1 0 9.45 10.2 A 1.65 1.65 0 1 0 6.15 10.2 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 5.4 15.8 C 5.8 13.8 9.8 13.8 10.2 15.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 10.0 H 18.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 14.2 H 16.8",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-jargon",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.6 4.2 H 17.4 C 19.17 4.2 20.6 5.63 20.6 7.4 V 16.6 C 20.6 18.37 19.17 19.8 17.4 19.8 H 6.6 C" +
                                " 4.83 19.8 3.4 18.37 3.4 16.6 V 7.4 C 3.4 5.63 4.83 4.2 6.6 4.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 10.55 13.3 C 10.55 14.3 9.75 15.0 8.8 15.0 C 7.85 15.0 7.15 14.2 7.15 13.1 C 7.15 10.9 8.3 9.2" +
                                " 10.2 8.7 L 10.7 10.1 C 9.5 10.5 8.9 11.2 8.85 11.75 C 9.8 11.8 10.55 12.45 10.55 13.3 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 16.25 13.3 C 16.25 14.3 15.45 15.0 14.5 15.0 C 13.55 15.0 12.85 14.2 12.85 13.1 C 12.85 10.9 14.0" +
                                " 9.2 15.9 8.7 L 16.4 10.1 C 15.2 10.5 14.6 11.2 14.55 11.75 C 15.5 11.8 16.25 12.45 16.25 13.3 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-keyword",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 3.4 6.5 H 10.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 12.0 H 8.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 17.5 H 10.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.6 3.8 L 11.6 13.0 H 15.6 L 14.0 20.2 L 20.6 10.8 H 16.5 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-log",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.6 3.2 H 17.4 C 18.62 3.2 19.6 4.18 19.6 5.4 V 18.6 C 19.6 19.82 18.62 20.8 17.4 20.8 H 6.6 C" +
                                " 5.38 20.8 4.4 19.82 4.4 18.6 V 5.4 C 4.4 4.18 5.38 3.2 6.6 3.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 6.95 A 1.05 1.05 0 1 1 7.799 6.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 10.95 A 1.05 1.05 0 1 1 7.799 10.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 14.95 A 1.05 1.05 0 1 1 7.799 14.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 8.0 H 16.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 12.0 H 14.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 16.0 H 16.2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-maim-message",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 5.0 5.2 C 3.8 5.2 3.4 5.9 3.4 7.0 V 17.0 C 3.4 18.1 3.8 18.8 5.0 18.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 19.0 5.2 C 20.2 5.2 20.6 5.9 20.6 7.0 V 17.0 C 20.6 18.1 20.2 18.8 19.0 18.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 12.0 H 8.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.5 12.0 H 20.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 6.2 C 13.93 6.2 15.5 7.77 15.5 9.7 V 14.3 C 15.5 16.23 13.93 17.8 12.0 17.8 C 10.07 17.8 8.5" +
                                " 16.23 8.5 14.3 V 9.7 C 8.5 7.77 10.07 6.2 12.0 6.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 10.55 A 1.45 1.45 0 1 1 11.999 10.55 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-memory",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 5.2 V 18.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 5.5 C 11.2 3.8 8.2 3.6 6.8 5.4 C 4.5 6.0 3.6 8.6 4.4 10.8 C 3.4 12.6 4.0 15.6 6.2 16.8 C 6.8" +
                                " 19.0 9.6 19.8 11.6 18.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 5.5 C 12.8 3.8 15.8 3.6 17.2 5.4 C 19.5 6.0 20.4 8.6 19.6 10.8 C 20.6 12.6 20.0 15.6 17.8" +
                                " 16.8 C 17.2 19.0 14.4 19.8 12.4 18.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.05 11.5 A 1.15 1.15 0 1 0 9.35 11.5 A 1.15 1.15 0 1 0 7.05 11.5 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 14.65 11.5 A 1.15 1.15 0 1 0 16.95 11.5 A 1.15 1.15 0 1 0 14.65 11.5 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-message-receive",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.2 6.0 H 8.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.8 6.0 H 19.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 3.6 V 10.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 13.4 L 9.1 9.8 H 14.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 3.6 13.4 V 17.8 C 3.6 19.13 4.67 20.2 6.0 20.2 H 18.0 C 19.33 20.2 20.4 19.13 20.4 17.8 V 13.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-messages",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 7.5 3.5 H 18.5 A 2.2 2.2 0 0 1 20.7 5.7 V 16.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.2 6.8 H 15.0 A 2.2 2.2 0 0 1 17.2 9.0 V 18.3 A 2.2 2.2 0 0 1 15.0 20.5 H 5.2 A 2.2 2.2 0 0 1 3.0" +
                                " 18.3 V 9.0 A 2.2 2.2 0 0 1 5.2 6.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.5 10.6 H 13.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.2 16.5 C 7.6 13.8 9.2 13.8 10.4 15.5 C 11.4 16.8 12.6 14.8 14.0 15.2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-module",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 14.4 V 10.2 L 5.75 5.4 C 5.9 4.2 7.0 4.0 7.8 4.8 L 9.9 7.0 H 14.1 L 16.2 4.8 C 17.0 4.0 18.1" +
                                " 4.2 18.25 5.4 L 18.8 10.2 V 14.4 A 4.6 4.8 0 0 1 14.2 19.2 H 9.8 A 4.6 4.8 0 0 1 5.2 14.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5.1 10.5 H 3.5 A 1.1 1.1 0 0 0 2.4 11.6 V 13.0 A 1.1 1.1 0 0 0 3.5 14.1 H 5.1 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 18.9 10.5 H 20.5 A 1.1 1.1 0 0 1 21.6 11.6 V 13.0 A 1.1 1.1 0 0 1 20.5 14.1 H 18.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 9.0 10.3 A 0.9 0.9 0 0 1 9.9 11.2 V 12.2 A 0.9 0.9 0 0 1 8.1 12.2 V 11.2 A 0.9 0.9 0 0 1 9.0 10.3 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 15.0 10.3 A 0.9 0.9 0 0 1 15.9 11.2 V 12.2 A 0.9 0.9 0 0 1 14.1 12.2 V 11.2 A 0.9 0.9 0 0 1 15.0" +
                                " 10.3 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 10.3 15.0 C 11.1 15.95 12.9 15.95 13.7 15.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-overview",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.9 16.6 A 8.2 8.2 0 1 1 19.1 16.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.5 13.0 A 1.5 1.5 0 1 0 13.5 13.0 A 1.5 1.5 0 1 0 10.5 13.0 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 13.1 11.9 L 15.6 9.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.5 19.8 H 16.5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-personality",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 7.5 H 13.0 A 2.5 2.5 0 0 1 15.5 10.0 V 17.5 A 2.5 2.5 0 0 1 13.0 20.0 H 6.0 A 2.5 2.5 0 0 1" +
                                " 3.5 17.5 V 10.0 A 2.5 2.5 0 0 1 6.0 7.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 8.2 7.5 V 5.5 A 2.0 2.0 0 0 1 10.2 3.5 H 18.5 A 2.0 2.0 0 0 1 20.5 5.5 V 13.8 A 2.0 2.0 0 0 1 18.5" +
                                " 15.8 H 15.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 9.5 9.6 C 9.8 11.1 10.5 11.8 12.0 12.1 C 10.5 12.4 9.8 13.1 9.5 14.6 C 9.2 13.1 8.5 12.4 7.0 12.1" +
                                " C 8.5 11.8 9.2 11.1 9.5 9.6 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 7.2 16.2 C 8.5 17.4 10.5 17.4 11.8 16.2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-plugin-runtime",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.9 7.6 C 6.6 4.8 9.2 3.6 12.0 3.6 C 14.4 3.6 16.4 4.5 17.4 5.9",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 19.4 9.0 L 15.5 7.3 L 18.8 4.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 19.1 16.4 C 17.4 19.2 14.8 20.4 12.0 20.4 C 9.6 20.4 7.6 19.5 6.6 18.1",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4.6 15.0 L 8.5 16.7 L 5.2 19.1 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 10.2 8.7 L 16.0 12.0 L 10.2 15.3 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-plugin",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 6.8 H 8.8 C 8.7 5.1 9.5 4.0 10.7 4.0 C 11.9 4.0 12.7 5.1 12.6 6.8 H 15.4 C 16.39 6.8 17.2 7.61" +
                                " 17.2 8.6 V 11.4 C 18.9 11.3 20.0 12.1 20.0 13.3 C 20.0 14.5 18.9 15.3 17.2 15.2 V 18.0 C 17.2 18.99" +
                                " 16.39 19.8 15.4 19.8 H 6.0 C 5.01 19.8 4.2 18.99 4.2 18.0 V 8.6 C 4.2 7.61 5.01 6.8 6.0 6.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.7 11.75 A 1.55 1.55 0 1 1 10.699 11.75 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-post-process",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.4 19.4 L 12.8 11.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.4 4.25 A 1.15 1.15 0 1 1 8.399 4.25 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 16.6 3.5 C 16.85 5.65 17.75 6.55 19.9 6.8 C 17.75 7.05 16.85 7.95 16.6 10.1 C 16.35 7.95 15.45" +
                                " 7.05 13.3 6.8 C 15.45 6.55 16.35 5.65 16.6 3.5 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 13.6 14.8 H 20.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 19.2 H 20.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-reply-style",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 4.5 H 18.0 A 2.5 2.5 0 0 1 20.5 7.0 V 17.0 A 2.5 2.5 0 0 1 18.0 19.5 H 6.0 A 2.5 2.5 0 0 1 3.5" +
                                " 17.0 V 7.0 A 2.5 2.5 0 0 1 6.0 4.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.5 8.5 V 15.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 11.2 9.8 H 16.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 11.2 14.2 H 15.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-reply-timing",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 16.5 4.8 A 8.5 8.5 0 1 0 20.5 12.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.95 6.8 A 1.25 1.25 0 1 0 20.45 6.8 A 1.25 1.25 0 1 0 17.95 6.8 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 7.5 V 12.0 L 15.2 15.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.9 12.0 A 1.1 1.1 0 1 0 13.1 12.0 A 1.1 1.1 0 1 0 10.9 12.0 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-shared-groups",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 9.5 5.8 A 2.5 2.5 0 1 0 14.5 5.8 A 2.5 2.5 0 1 0 9.5 5.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.3 17.2 A 2.5 2.5 0 1 0 8.3 17.2 A 2.5 2.5 0 1 0 3.3 17.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.7 17.2 A 2.5 2.5 0 1 0 20.7 17.2 A 2.5 2.5 0 1 0 15.7 17.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 8.0 L 7.0 15.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 8.0 L 17.0 15.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.3 17.2 H 15.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.85 13.4 A 1.15 1.15 0 1 0 13.15 13.4 A 1.15 1.15 0 1 0 10.85 13.4 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-source",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 3.0 H 14.5 L 20.0 8.5 V 19.0 A 2.0 2.0 0 0 1 18.0 21.0 H 6.0 A 2.0 2.0 0 0 1 4.0 19.0 V 5.0 A" +
                                " 2.0 2.0 0 0 1 6.0 3.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 14.5 3.0 V 8.5 H 20.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 12.0 L 10.8 14.8 L 7.8 17.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.0 17.6 H 16.5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-splitter",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.4 3.4 H 17.6 C 18.7 3.4 19.6 4.3 19.6 5.4 V 6.4 C 19.6 7.5 18.7 8.4 17.6 8.4 H 6.4 C 5.3 8.4 4.4" +
                                " 7.5 4.4 6.4 V 5.4 C 4.4 4.3 5.3 3.4 6.4 3.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.0 12.0 H 6.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.3 12.0 H 13.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.6 12.0 H 21.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 6.4 15.6 H 14.2 C 15.3 15.6 16.2 16.5 16.2 17.6 V 18.6 C 16.2 19.7 15.3 20.6 14.2 20.6 H 6.4 C 5.3" +
                                " 20.6 4.4 19.7 4.4 18.6 V 17.6 C 4.4 16.5 5.3 15.6 6.4 15.6 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-telemetry",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 7.75 A 1.45 1.45 0 1 1 11.999 7.75 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 12.4 V 20.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.4 20.0 H 15.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.9 6.1 C 7.2 7.8 7.2 10.6 8.9 12.3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.1 6.1 C 16.8 7.8 16.8 10.6 15.1 12.3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5.8 3.6 C 3.2 6.6 3.2 11.8 5.8 14.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 18.2 3.6 C 20.8 6.6 20.8 11.8 18.2 14.8",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-typo",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 2.65 A 1.15 1.15 0 1 1 11.999 2.65 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 4.8 7.0 H 19.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.8 7.0 C 14.4 11.2 10.6 14.2 5.4 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.2 7.0 C 9.8 11.2 13.4 14.2 18.6 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 4.4 19.4 C 5.8 17.8 7.4 17.8 8.8 19.4 C 10.2 21.0 11.8 21.0 13.2 19.4 C 14.6 17.8 16.2 17.8 17.6" +
                                " 19.4 C 18.4 20.2 19.2 20.2 20.0 19.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-visual",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 3.0 7.0 V 4.4 C 3.0 3.63 3.63 3.0 4.4 3.0 H 7.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.0 3.0 H 19.6 C 20.37 3.0 21.0 3.63 21.0 4.4 V 7.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.0 17.0 V 19.6 C 3.0 20.37 3.63 21.0 4.4 21.0 H 7.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 21.0 17.0 V 19.6 C 21.0 20.37 20.37 21.0 19.6 21.0 H 17.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.4 12.0 C 7.2 9.2 9.5 7.8 12.0 7.8 C 14.5 7.8 16.8 9.2 18.6 12.0 C 16.8 14.8 14.5 16.2 12.0 16.2" +
                                " C 9.5 16.2 7.2 14.8 5.4 12.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 9.9 A 2.1 2.1 0 1 1 11.999 9.9 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-voice",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 12.0 3.8 C 13.33 3.8 14.4 4.87 14.4 6.2 V 9.8 C 14.4 11.13 13.33 12.2 12.0 12.2 C 10.67 12.2 9.6" +
                                " 11.13 9.6 9.8 V 6.2 C 9.6 4.87 10.67 3.8 12.0 3.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.4 9.8 C 6.4 13.2 8.9 15.6 12.0 15.6 C 15.1 15.6 17.6 13.2 17.6 9.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 15.6 V 20.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.6 20.2 H 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.6 7.0 C 2.5 8.8 2.5 11.2 3.6 13.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 20.4 7.0 C 21.5 8.8 21.5 11.2 20.4 13.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-webui",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 3.8 H 18.8 C 20.02 3.8 21.0 4.78 21.0 6.0 V 18.0 C 21.0 19.22 20.02 20.2 18.8 20.2 H 5.2 C" +
                                " 3.98 20.2 3.0 19.22 3.0 18.0 V 6.0 C 3.0 4.78 3.98 3.8 5.2 3.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.0 8.8 H 21.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.0 8.8 V 20.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.0 5.35 A 0.95 0.95 0 1 1 5.999 5.35 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 9.2 5.35 A 0.95 0.95 0 1 1 9.199 5.35 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.4 12.6 H 17.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.4 16.4 H 15.8",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "brain",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 5a3 3 0 1 0-5.997.125 4 4 0 0 0-2.526 5.77 4 4 0 0 0 .556 6.588A4 4 0 1 0 12 18Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 5a3 3 0 1 1 5.997.125 4 4 0 0 1 2.526 5.77 4 4 0 0 1-.556 6.588A4 4 0 1 1 12 18Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M15 13a4.5 4.5 0 0 1-3-4 4.5 4.5 0 0 1-3 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.599 6.5a3 3 0 0 0 .399-1.375",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6.003 5.125A3 3 0 0 0 6.401 6.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M3.477 10.896a4 4 0 0 1 .585-.396",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19.938 10.5a4 4 0 0 1 .585.396",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 18a4 4 0 0 1-1.967-.516",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19.967 17.484A4 4 0 0 1 18 18",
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
            id = "clock",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 6v6l4 2",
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
            id = "download",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m7 10 5 5 5-5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 15V3",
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
            id = "image-add",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M16 5h6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 2v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 11.5V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h7.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 9a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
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
            id = "logs",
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
            id = "open-external",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 3h6v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M10 14 21 3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "pause",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "play",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M6 3l14 9-14 9V3z",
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
            id = "reply",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M20 18v-2a4 4 0 0 0-4-4H4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m9 17-5-5 5-5",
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
            id = "scroll-to-bottom",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 17V3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m6 11 6 6 6-6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 21H5",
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
            id = "send",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M3.714 3.048a.498.498 0 0 0-.683.627l2.843 7.627a2 2 0 0 1 0 1.396l-2.842 7.627a.498.498 0 0 0" +
                                " .682.627l18-8.5a.5.5 0 0 0 0-.904z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 12h16",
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
            id = "test",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78" +
                                " 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z",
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
            id = "tools",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218a6 6 0 0" +
                                " 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259c.438.12.54.662.219.984z",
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
            id = "user",
            autoMirror = false,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 7a4 4 0 1 0 8 0a4 4 0 1 0-8 0",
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "attach-file",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0" +
                                " 8.485 8.485l8.379-8.551",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "back",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "bot-agent",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 2.65 A 1.15 1.15 0 1 1 11.999 2.65 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 4.8 V 7.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 7.6 7.4 H 16.4 C 18.17 7.4 19.6 8.83 19.6 10.6 V 16.6 C 19.6 18.37 18.17 19.8 16.4 19.8 H 7.6 C" +
                                " 5.83 19.8 4.4 18.37 4.4 16.6 V 10.6 C 4.4 8.83 5.83 7.4 7.6 7.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 12.4 H 10.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.6 12.4 H 16.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.6 16.4 H 14.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-all-sections",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.3 3.5 H 8.2 A 1.8 1.8 0 0 1 10.0 5.3 V 8.2 A 1.8 1.8 0 0 1 8.2 10.0 H 5.3 A 1.8 1.8 0 0 1 3.5" +
                                " 8.2 V 5.3 A 1.8 1.8 0 0 1 5.3 3.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 15.8 3.5 H 18.7 A 1.8 1.8 0 0 1 20.5 5.3 V 8.2 A 1.8 1.8 0 0 1 18.7 10.0 H 15.8 A 1.8 1.8 0 0 1" +
                                " 14.0 8.2 V 5.3 A 1.8 1.8 0 0 1 15.8 3.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.3 14.0 H 8.2 A 1.8 1.8 0 0 1 10.0 15.8 V 18.7 A 1.8 1.8 0 0 1 8.2 20.5 H 5.3 A 1.8 1.8 0 0 1 3.5" +
                                " 18.7 V 15.8 A 1.8 1.8 0 0 1 5.3 14.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 15.8 14.0 H 18.7 A 1.8 1.8 0 0 1 20.5 15.8 V 18.7 A 1.8 1.8 0 0 1 18.7 20.5 H 15.8 A 1.8 1.8 0 0 1" +
                                " 14.0 18.7 V 15.8 A 1.8 1.8 0 0 1 15.8 14.0 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-capabilities",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 10 8.5 H 14 C 14.83 8.5 15.5 9.17 15.5 10 V 14 C 15.5 14.83 14.83 15.5 14 15.5 H 10 C 9.17 15.5" +
                                " 8.5 14.83 8.5 14 V 10 C 8.5 9.17 9.17 8.5 10 8.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12 10.75 A 1.25 1.25 0 1 1 11.999 10.75 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 8.8 8.8 L 5.8 5.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.2 8.8 L 18.2 5.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.8 15.2 L 5.8 18.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.2 15.2 L 18.2 18.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4.6 3.15 A 1.45 1.45 0 1 1 4.599 3.15 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 19.4 3.15 A 1.45 1.45 0 1 1 19.399 3.15 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 4.6 17.95 A 1.45 1.45 0 1 1 4.599 17.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 19.4 17.95 A 1.45 1.45 0 1 1 19.399 17.95 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-chat",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 10.5 3.0 H 18.8 A 2.2 2.2 0 0 1 21.0 5.2 V 12.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.2 6.6 H 15.3 A 2.2 2.2 0 0 1 17.5 8.8 V 15.0 A 2.2 2.2 0 0 1 15.3 17.2 H 7.8 L 4.4 20.0 A 0.8" +
                                " 0.8 0 0 1 3.0 19.4 V 8.8 A 2.2 2.2 0 0 1 5.2 6.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5.9 11.9 A 1.0 1.0 0 1 0 7.9 11.9 A 1.0 1.0 0 1 0 5.9 11.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 9.25 11.9 A 1.0 1.0 0 1 0 11.25 11.9 A 1.0 1.0 0 1 0 9.25 11.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.6 11.9 A 1.0 1.0 0 1 0 14.6 11.9 A 1.0 1.0 0 1 0 12.6 11.9 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-computer",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 3.6 H 18.8 C 20.02 3.6 21.0 4.58 21.0 5.8 V 14.0 C 21.0 15.22 20.02 16.2 18.8 16.2 H 5.2 C" +
                                " 3.98 16.2 3.0 15.22 3.0 14.0 V 5.8 C 3.0 4.58 3.98 3.6 5.2 3.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 16.2 V 19.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.2 19.8 H 15.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.6 6.3 L 15.8 10.6 L 13.0 11.4 L 14.6 14.0 L 13.3 14.7 L 11.7 12.0 L 9.8 13.8 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-debug",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 12.0 6.8 C 14.8 6.8 16.8 8.9 16.8 11.8 V 15.0 C 16.8 17.8 14.65 19.8 12.0 19.8 C 9.35 19.8 7.2" +
                                " 17.8 7.2 15.0 V 11.8 C 7.2 8.9 9.2 6.8 12.0 6.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.3 11.2 H 16.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 11.2 V 19.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.6 7.3 L 7.4 4.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 14.4 7.3 L 16.6 4.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.2 12.0 H 3.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 16.8 12.0 H 20.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.2 15.8 L 4.0 18.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 16.8 15.8 L 20.0 18.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-desktop-pet",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 4.0 H 18.8 C 20.02 4.0 21.0 4.98 21.0 6.2 V 13.4 C 21.0 14.62 20.02 15.6 18.8 15.6 H 5.2 C" +
                                " 3.98 15.6 3.0 14.62 3.0 13.4 V 6.2 C 3.0 4.98 3.98 4.0 5.2 4.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 15.6 V 19.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.2 19.6 H 15.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.9 7.95 A 1.05 1.05 0 1 1 8.899 7.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 6.75 A 1.05 1.05 0 1 1 11.999 6.75 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 15.1 7.95 A 1.05 1.05 0 1 1 15.099 7.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 10.0 C 13.4 10.0 14.3 11.1 14.3 12.1 C 14.3 12.9 13.6 13.3 12.8 13.1 C 12.3 13.0 11.7 13.0" +
                                " 11.2 13.1 C 10.4 13.3 9.7 12.9 9.7 12.1 C 9.7 11.1 10.6 10.0 12.0 10.0 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-emoji",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.4 3.6 H 17.6 C 19.15 3.6 20.4 4.85 20.4 6.4 V 14.4 L 14.4 20.4 H 6.4 C 4.85 20.4 3.6 19.15 3.6" +
                                " 17.6 V 6.4 C 3.6 4.85 4.85 3.6 6.4 3.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 14.4 20.4 V 16.4 C 14.4 15.3 15.3 14.4 16.4 14.4 H 20.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.8 8.4 A 1.2 1.2 0 1 1 8.799 8.4 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 14.4 8.4 A 1.2 1.2 0 1 1 14.399 8.4 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 8.6 12.9 C 9.7 14.8 13.5 14.8 14.6 12.9",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-experimental",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 8.6 3.5 H 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 9.8 3.5 V 9.2 L 4.8 17.8 C 4.2 18.8 4.9 20.5 6.4 20.5 H 17.6 C 19.1 20.5 19.8 18.8 19.2 17.8 L" +
                                " 14.2 9.2 V 3.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.8 15.0 H 17.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.6 16.65 A 1.05 1.05 0 1 1 10.599 16.65 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 11.15 A 0.95 0.95 0 1 1 13.199 11.15 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-expression",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 5.4 16.4 C 6.2 11.2 11.0 5.4 18.6 4.4 C 19.4 4.3 19.7 4.6 19.6 5.4 C 18.6 13.0 12.8 17.8 7.6 18.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4.4 19.6 L 14.8 9.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.6 19.8 H 20.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 6.6 3.6 C 6.8 5.6 7.6 6.4 9.6 6.6 C 7.6 6.8 6.8 7.6 6.6 9.6 C 6.4 7.6 5.6 6.8 3.6 6.6 C 5.6 6.4" +
                                " 6.4 5.6 6.6 3.6 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-files",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 3.4 6.6 C 3.4 5.38 4.38 4.4 5.6 4.4 H 9.6 L 11.6 6.8 H 18.4 C 19.62 6.8 20.6 7.78 20.6 9.0 V 17.4" +
                                " C 20.6 18.62 19.62 19.6 18.4 19.6 H 5.6 C 4.38 19.6 3.4 18.62 3.4 17.4 V 6.6 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.4 13.8 H 16.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.4 12.25 A 1.55 1.55 0 1 1 13.399 12.25 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-http",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 3.4 A 8.6 8.6 0 1 1 11.999 3.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 12.0 H 20.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 3.4 C 7.2 7.2 7.2 16.8 12.0 20.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 3.4 C 16.8 7.2 16.8 16.8 12.0 20.6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-identity",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 4.7 5.0 H 19.3 A 2.2 2.2 0 0 1 21.5 7.2 V 17.3 A 2.2 2.2 0 0 1 19.3 19.5 H 4.7 A 2.2 2.2 0 0 1 2.5" +
                                " 17.3 V 7.2 A 2.2 2.2 0 0 1 4.7 5.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.15 10.2 A 1.65 1.65 0 1 0 9.45 10.2 A 1.65 1.65 0 1 0 6.15 10.2 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 5.4 15.8 C 5.8 13.8 9.8 13.8 10.2 15.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 10.0 H 18.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 14.2 H 16.8",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-jargon",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.6 4.2 H 17.4 C 19.17 4.2 20.6 5.63 20.6 7.4 V 16.6 C 20.6 18.37 19.17 19.8 17.4 19.8 H 6.6 C" +
                                " 4.83 19.8 3.4 18.37 3.4 16.6 V 7.4 C 3.4 5.63 4.83 4.2 6.6 4.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 10.55 13.3 C 10.55 14.3 9.75 15.0 8.8 15.0 C 7.85 15.0 7.15 14.2 7.15 13.1 C 7.15 10.9 8.3 9.2" +
                                " 10.2 8.7 L 10.7 10.1 C 9.5 10.5 8.9 11.2 8.85 11.75 C 9.8 11.8 10.55 12.45 10.55 13.3 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 16.25 13.3 C 16.25 14.3 15.45 15.0 14.5 15.0 C 13.55 15.0 12.85 14.2 12.85 13.1 C 12.85 10.9 14.0" +
                                " 9.2 15.9 8.7 L 16.4 10.1 C 15.2 10.5 14.6 11.2 14.55 11.75 C 15.5 11.8 16.25 12.45 16.25 13.3 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-keyword",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 3.4 6.5 H 10.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 12.0 H 8.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 17.5 H 10.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.6 3.8 L 11.6 13.0 H 15.6 L 14.0 20.2 L 20.6 10.8 H 16.5 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-log",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.6 3.2 H 17.4 C 18.62 3.2 19.6 4.18 19.6 5.4 V 18.6 C 19.6 19.82 18.62 20.8 17.4 20.8 H 6.6 C" +
                                " 5.38 20.8 4.4 19.82 4.4 18.6 V 5.4 C 4.4 4.18 5.38 3.2 6.6 3.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 6.95 A 1.05 1.05 0 1 1 7.799 6.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 10.95 A 1.05 1.05 0 1 1 7.799 10.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 14.95 A 1.05 1.05 0 1 1 7.799 14.95 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 8.0 H 16.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 12.0 H 14.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 16.0 H 16.2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-maim-message",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 5.0 5.2 C 3.8 5.2 3.4 5.9 3.4 7.0 V 17.0 C 3.4 18.1 3.8 18.8 5.0 18.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 19.0 5.2 C 20.2 5.2 20.6 5.9 20.6 7.0 V 17.0 C 20.6 18.1 20.2 18.8 19.0 18.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.4 12.0 H 8.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.5 12.0 H 20.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 6.2 C 13.93 6.2 15.5 7.77 15.5 9.7 V 14.3 C 15.5 16.23 13.93 17.8 12.0 17.8 C 10.07 17.8 8.5" +
                                " 16.23 8.5 14.3 V 9.7 C 8.5 7.77 10.07 6.2 12.0 6.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 10.55 A 1.45 1.45 0 1 1 11.999 10.55 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-memory",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 5.2 V 18.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 5.5 C 11.2 3.8 8.2 3.6 6.8 5.4 C 4.5 6.0 3.6 8.6 4.4 10.8 C 3.4 12.6 4.0 15.6 6.2 16.8 C 6.8" +
                                " 19.0 9.6 19.8 11.6 18.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 12.0 5.5 C 12.8 3.8 15.8 3.6 17.2 5.4 C 19.5 6.0 20.4 8.6 19.6 10.8 C 20.6 12.6 20.0 15.6 17.8" +
                                " 16.8 C 17.2 19.0 14.4 19.8 12.4 18.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.05 11.5 A 1.15 1.15 0 1 0 9.35 11.5 A 1.15 1.15 0 1 0 7.05 11.5 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 14.65 11.5 A 1.15 1.15 0 1 0 16.95 11.5 A 1.15 1.15 0 1 0 14.65 11.5 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-message-receive",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.2 6.0 H 8.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.8 6.0 H 19.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 3.6 V 10.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 13.4 L 9.1 9.8 H 14.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 3.6 13.4 V 17.8 C 3.6 19.13 4.67 20.2 6.0 20.2 H 18.0 C 19.33 20.2 20.4 19.13 20.4 17.8 V 13.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-messages",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 7.5 3.5 H 18.5 A 2.2 2.2 0 0 1 20.7 5.7 V 16.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.2 6.8 H 15.0 A 2.2 2.2 0 0 1 17.2 9.0 V 18.3 A 2.2 2.2 0 0 1 15.0 20.5 H 5.2 A 2.2 2.2 0 0 1 3.0" +
                                " 18.3 V 9.0 A 2.2 2.2 0 0 1 5.2 6.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.5 10.6 H 13.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.2 16.5 C 7.6 13.8 9.2 13.8 10.4 15.5 C 11.4 16.8 12.6 14.8 14.0 15.2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-module",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 14.4 V 10.2 L 5.75 5.4 C 5.9 4.2 7.0 4.0 7.8 4.8 L 9.9 7.0 H 14.1 L 16.2 4.8 C 17.0 4.0 18.1" +
                                " 4.2 18.25 5.4 L 18.8 10.2 V 14.4 A 4.6 4.8 0 0 1 14.2 19.2 H 9.8 A 4.6 4.8 0 0 1 5.2 14.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5.1 10.5 H 3.5 A 1.1 1.1 0 0 0 2.4 11.6 V 13.0 A 1.1 1.1 0 0 0 3.5 14.1 H 5.1 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 18.9 10.5 H 20.5 A 1.1 1.1 0 0 1 21.6 11.6 V 13.0 A 1.1 1.1 0 0 1 20.5 14.1 H 18.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 9.0 10.3 A 0.9 0.9 0 0 1 9.9 11.2 V 12.2 A 0.9 0.9 0 0 1 8.1 12.2 V 11.2 A 0.9 0.9 0 0 1 9.0 10.3 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 15.0 10.3 A 0.9 0.9 0 0 1 15.9 11.2 V 12.2 A 0.9 0.9 0 0 1 14.1 12.2 V 11.2 A 0.9 0.9 0 0 1 15.0" +
                                " 10.3 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 10.3 15.0 C 11.1 15.95 12.9 15.95 13.7 15.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-overview",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.9 16.6 A 8.2 8.2 0 1 1 19.1 16.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.5 13.0 A 1.5 1.5 0 1 0 13.5 13.0 A 1.5 1.5 0 1 0 10.5 13.0 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 13.1 11.9 L 15.6 9.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.5 19.8 H 16.5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-personality",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 7.5 H 13.0 A 2.5 2.5 0 0 1 15.5 10.0 V 17.5 A 2.5 2.5 0 0 1 13.0 20.0 H 6.0 A 2.5 2.5 0 0 1" +
                                " 3.5 17.5 V 10.0 A 2.5 2.5 0 0 1 6.0 7.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 8.2 7.5 V 5.5 A 2.0 2.0 0 0 1 10.2 3.5 H 18.5 A 2.0 2.0 0 0 1 20.5 5.5 V 13.8 A 2.0 2.0 0 0 1 18.5" +
                                " 15.8 H 15.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 9.5 9.6 C 9.8 11.1 10.5 11.8 12.0 12.1 C 10.5 12.4 9.8 13.1 9.5 14.6 C 9.2 13.1 8.5 12.4 7.0 12.1" +
                                " C 8.5 11.8 9.2 11.1 9.5 9.6 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 7.2 16.2 C 8.5 17.4 10.5 17.4 11.8 16.2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-plugin-runtime",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.9 7.6 C 6.6 4.8 9.2 3.6 12.0 3.6 C 14.4 3.6 16.4 4.5 17.4 5.9",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 19.4 9.0 L 15.5 7.3 L 18.8 4.9 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 19.1 16.4 C 17.4 19.2 14.8 20.4 12.0 20.4 C 9.6 20.4 7.6 19.5 6.6 18.1",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 4.6 15.0 L 8.5 16.7 L 5.2 19.1 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 10.2 8.7 L 16.0 12.0 L 10.2 15.3 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-plugin",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 6.8 H 8.8 C 8.7 5.1 9.5 4.0 10.7 4.0 C 11.9 4.0 12.7 5.1 12.6 6.8 H 15.4 C 16.39 6.8 17.2 7.61" +
                                " 17.2 8.6 V 11.4 C 18.9 11.3 20.0 12.1 20.0 13.3 C 20.0 14.5 18.9 15.3 17.2 15.2 V 18.0 C 17.2 18.99" +
                                " 16.39 19.8 15.4 19.8 H 6.0 C 5.01 19.8 4.2 18.99 4.2 18.0 V 8.6 C 4.2 7.61 5.01 6.8 6.0 6.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.7 11.75 A 1.55 1.55 0 1 1 10.699 11.75 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-post-process",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 4.4 19.4 L 12.8 11.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.4 4.25 A 1.15 1.15 0 1 1 8.399 4.25 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 16.6 3.5 C 16.85 5.65 17.75 6.55 19.9 6.8 C 17.75 7.05 16.85 7.95 16.6 10.1 C 16.35 7.95 15.45" +
                                " 7.05 13.3 6.8 C 15.45 6.55 16.35 5.65 16.6 3.5 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 13.6 14.8 H 20.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 19.2 H 20.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-reply-style",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 4.5 H 18.0 A 2.5 2.5 0 0 1 20.5 7.0 V 17.0 A 2.5 2.5 0 0 1 18.0 19.5 H 6.0 A 2.5 2.5 0 0 1 3.5" +
                                " 17.0 V 7.0 A 2.5 2.5 0 0 1 6.0 4.5 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.5 8.5 V 15.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 11.2 9.8 H 16.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 11.2 14.2 H 15.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-reply-timing",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 16.5 4.8 A 8.5 8.5 0 1 0 20.5 12.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.95 6.8 A 1.25 1.25 0 1 0 20.45 6.8 A 1.25 1.25 0 1 0 17.95 6.8 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 7.5 V 12.0 L 15.2 15.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.9 12.0 A 1.1 1.1 0 1 0 13.1 12.0 A 1.1 1.1 0 1 0 10.9 12.0 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-shared-groups",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 9.5 5.8 A 2.5 2.5 0 1 0 14.5 5.8 A 2.5 2.5 0 1 0 9.5 5.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.3 17.2 A 2.5 2.5 0 1 0 8.3 17.2 A 2.5 2.5 0 1 0 3.3 17.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.7 17.2 A 2.5 2.5 0 1 0 20.7 17.2 A 2.5 2.5 0 1 0 15.7 17.2 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.8 8.0 L 7.0 15.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.2 8.0 L 17.0 15.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.3 17.2 H 15.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.85 13.4 A 1.15 1.15 0 1 0 13.15 13.4 A 1.15 1.15 0 1 0 10.85 13.4 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-source",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.0 3.0 H 14.5 L 20.0 8.5 V 19.0 A 2.0 2.0 0 0 1 18.0 21.0 H 6.0 A 2.0 2.0 0 0 1 4.0 19.0 V 5.0 A" +
                                " 2.0 2.0 0 0 1 6.0 3.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 14.5 3.0 V 8.5 H 20.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 7.8 12.0 L 10.8 14.8 L 7.8 17.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 13.0 17.6 H 16.5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-splitter",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 6.4 3.4 H 17.6 C 18.7 3.4 19.6 4.3 19.6 5.4 V 6.4 C 19.6 7.5 18.7 8.4 17.6 8.4 H 6.4 C 5.3 8.4 4.4" +
                                " 7.5 4.4 6.4 V 5.4 C 4.4 4.3 5.3 3.4 6.4 3.4 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.0 12.0 H 6.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 10.3 12.0 H 13.7",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.6 12.0 H 21.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 6.4 15.6 H 14.2 C 15.3 15.6 16.2 16.5 16.2 17.6 V 18.6 C 16.2 19.7 15.3 20.6 14.2 20.6 H 6.4 C 5.3" +
                                " 20.6 4.4 19.7 4.4 18.6 V 17.6 C 4.4 16.5 5.3 15.6 6.4 15.6 Z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-telemetry",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 7.75 A 1.45 1.45 0 1 1 11.999 7.75 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 12.4 V 20.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.4 20.0 H 15.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.9 6.1 C 7.2 7.8 7.2 10.6 8.9 12.3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.1 6.1 C 16.8 7.8 16.8 10.6 15.1 12.3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 5.8 3.6 C 3.2 6.6 3.2 11.8 5.8 14.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 18.2 3.6 C 20.8 6.6 20.8 11.8 18.2 14.8",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-typo",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 12.0 2.65 A 1.15 1.15 0 1 1 11.999 2.65 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 4.8 7.0 H 19.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 15.8 7.0 C 14.4 11.2 10.6 14.2 5.4 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.2 7.0 C 9.8 11.2 13.4 14.2 18.6 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 4.4 19.4 C 5.8 17.8 7.4 17.8 8.8 19.4 C 10.2 21.0 11.8 21.0 13.2 19.4 C 14.6 17.8 16.2 17.8 17.6" +
                                " 19.4 C 18.4 20.2 19.2 20.2 20.0 19.4",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-visual",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M 3.0 7.0 V 4.4 C 3.0 3.63 3.63 3.0 4.4 3.0 H 7.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 17.0 3.0 H 19.6 C 20.37 3.0 21.0 3.63 21.0 4.4 V 7.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.0 17.0 V 19.6 C 3.0 20.37 3.63 21.0 4.4 21.0 H 7.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 21.0 17.0 V 19.6 C 21.0 20.37 20.37 21.0 19.6 21.0 H 17.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData =
                            "M 5.4 12.0 C 7.2 9.2 9.5 7.8 12.0 7.8 C 14.5 7.8 16.8 9.2 18.6 12.0 C 16.8 14.8 14.5 16.2 12.0 16.2" +
                                " C 9.5 16.2 7.2 14.8 5.4 12.0 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 9.9 A 2.1 2.1 0 1 1 11.999 9.9 Z",
                        filled = true,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-voice",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 12.0 3.8 C 13.33 3.8 14.4 4.87 14.4 6.2 V 9.8 C 14.4 11.13 13.33 12.2 12.0 12.2 C 10.67 12.2 9.6" +
                                " 11.13 9.6 9.8 V 6.2 C 9.6 4.87 10.67 3.8 12.0 3.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.4 9.8 C 6.4 13.2 8.9 15.6 12.0 15.6 C 15.1 15.6 17.6 13.2 17.6 9.8",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.0 15.6 V 20.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 8.6 20.2 H 15.4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.6 7.0 C 2.5 8.8 2.5 11.2 3.6 13.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 20.4 7.0 C 21.5 8.8 21.5 11.2 20.4 13.0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "bot-webui",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M 5.2 3.8 H 18.8 C 20.02 3.8 21.0 4.78 21.0 6.0 V 18.0 C 21.0 19.22 20.02 20.2 18.8 20.2 H 5.2 C" +
                                " 3.98 20.2 3.0 19.22 3.0 18.0 V 6.0 C 3.0 4.78 3.98 3.8 5.2 3.8 Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 3.0 8.8 H 21.0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 9.0 8.8 V 20.2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 6.0 5.35 A 0.95 0.95 0 1 1 5.999 5.35 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 9.2 5.35 A 0.95 0.95 0 1 1 9.199 5.35 Z",
                        filled = true,
                    ),
                    MaiIconPath(
                        pathData = "M 12.4 12.6 H 17.6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M 12.4 16.4 H 15.8",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "brain",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 5a3 3 0 1 0-5.997.125 4 4 0 0 0-2.526 5.77 4 4 0 0 0 .556 6.588A4 4 0 1 0 12 18Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 5a3 3 0 1 1 5.997.125 4 4 0 0 1 2.526 5.77 4 4 0 0 1-.556 6.588A4 4 0 1 1 12 18Z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M15 13a4.5 4.5 0 0 1-3-4 4.5 4.5 0 0 1-3 4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M17.599 6.5a3 3 0 0 0 .399-1.375",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6.003 5.125A3 3 0 0 0 6.401 6.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M3.477 10.896a4 4 0 0 1 .585-.396",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19.938 10.5a4 4 0 0 1 .585.396",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 18a4 4 0 0 1-1.967-.516",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19.967 17.484A4 4 0 0 1 18 18",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "chat",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "clock",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 6v6l4 2",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "close",
            autoMirror = true,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "download",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m7 10 5 5 5-5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M12 15V3",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "edit",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "image-add",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M16 5h6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 2v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M21 11.5V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h7.5",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 9a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "info",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            id = "language",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "logs",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            id = "memory",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "open-external",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 3h6v6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M10 14 21 3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "pause",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M15 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M7 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "play",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M6 3l14 9-14 9V3z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "plugins",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "reply",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M20 18v-2a4 4 0 0 0-4-4H4",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m9 17-5-5 5-5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "save",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            id = "scroll-to-bottom",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M12 17V3",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "m6 11 6 6 6-6",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M19 21H5",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "search",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            id = "send",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M3.714 3.048a.498.498 0 0 0-.683.627l2.843 7.627a2 2 0 0 1 0 1.396l-2.842 7.627a.498.498 0 0 0" +
                                " .682.627l18-8.5a.5.5 0 0 0 0-.904z",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M6 12h16",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "server",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            strokeLineCap = StrokeCap.Square,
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
            id = "test",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78" +
                                " 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "theme",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            id = "tools",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData =
                            "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218a6 6 0 0" +
                                " 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259c.438.12.54.662.219.984z",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "transfer",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
            id = "user",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            paths =
                listOf(
                    MaiIconPath(
                        pathData = "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
                        filled = false,
                    ),
                    MaiIconPath(
                        pathData = "M8 7a4 4 0 1 0 8 0a4 4 0 1 0-8 0",
                        filled = false,
                    ),
                ),
        ),
        MaiIconVector(
            id = "warning",
            autoMirror = false,
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Square,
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
internal const val ICON_CONTENT_SHA256: String = "c2117dea637d391a128ce07350a571226ef848f6c5d82895d020c3a6cf5a012f"
