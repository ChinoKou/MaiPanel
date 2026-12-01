package io.github.chinokou.maipanel.core.designsystem.mascot

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * 判断系统是否关闭了动画时长缩放（无障碍「移除动画」）。
 */
@Composable
public fun rememberReduceMotionEnabled(): Boolean {
    val context: Context = LocalContext.current
    return remember(context) {
        val scale: Float =
            runCatching {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f)
        scale <= 0f
    }
}

/**
 * 麦麦静态矢量形象（原样复刻 MaiBot 前端 `TopbarMascot` 静态路径与配色，不含骨骼或面部动画）。
 */
@Composable
public fun MaiMascot(
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val paths: StaticMascotPaths = remember { buildStaticMascotPaths() }
    val semanticsModifier: Modifier =
        if (contentDescription != null) {
            Modifier.semantics {
                this.contentDescription = contentDescription
                this.role = Role.Image
            }
        } else {
            Modifier
        }

    Canvas(
        modifier =
            Modifier
                .size(width = DEFAULT_WIDTH_DP.dp, height = DEFAULT_HEIGHT_DP.dp)
                .then(modifier)
                .then(semanticsModifier),
    ) {
        val scaleX: Float = size.width / VIEWBOX_WIDTH
        val scaleY: Float = size.height / VIEWBOX_HEIGHT
        val scale: Float = minOf(scaleX, scaleY)
        val offsetX: Float = (size.width - VIEWBOX_WIDTH * scale) / 2f
        val offsetY: Float = (size.height - VIEWBOX_HEIGHT * scale) / 2f

        val bodyStroke = Stroke(width = STROKE_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val eyeStroke = Stroke(width = STROKE_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val leafStroke = Stroke(width = STROKE_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)

        withTransform({
            translate(left = offsetX - VIEWBOX_MIN_X * scale, top = offsetY - VIEWBOX_MIN_Y * scale)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            // 头顶麦芽茎与双叶
            drawPath(path = paths.stem, color = LeafColor)
            drawPath(path = paths.stem, color = LeafStrokeColor, style = leafStroke)
            drawPath(path = paths.leftLeaf, color = LeafColor)
            drawPath(path = paths.leftLeaf, color = LeafStrokeColor, style = leafStroke)
            drawPath(path = paths.rightLeaf, color = LeafColor)
            drawPath(path = paths.rightLeaf, color = LeafStrokeColor, style = leafStroke)

            // 尾叶
            drawPath(path = paths.tail, color = TailColor)
            drawPath(path = paths.tail, color = BodyStrokeColor, style = bodyStroke)

            // 橙背与暖米肚皮
            drawPath(path = paths.back, color = BackColor)
            drawPath(path = paths.belly, color = BellyColor)
            drawPath(path = paths.bodyOutline, color = BodyStrokeColor, style = bodyStroke)

            // 静态双眼白眶
            drawOval(
                color = EyeWhiteColor,
                topLeft = Offset(x = 736f - 44f, y = 484f - 45f),
                size = Size(width = 88f, height = 90f),
            )
            drawOval(
                color = EyeStrokeColor,
                topLeft = Offset(x = 736f - 44f, y = 484f - 45f),
                size = Size(width = 88f, height = 90f),
                style = eyeStroke,
            )
            drawOval(
                color = EyeWhiteColor,
                topLeft = Offset(x = 948f - 43f, y = 485f - 44f),
                size = Size(width = 86f, height = 88f),
            )
            drawOval(
                color = EyeStrokeColor,
                topLeft = Offset(x = 948f - 43f, y = 485f - 44f),
                size = Size(width = 86f, height = 88f),
                style = eyeStroke,
            )

            // 静态双瞳与笑嘴
            drawOval(
                color = PupilColor,
                topLeft = Offset(x = 737f - 25f, y = 485f - 26f),
                size = Size(width = 50f, height = 52f),
            )
            drawOval(
                color = PupilColor,
                topLeft = Offset(x = 948f - 25f, y = 485f - 26f),
                size = Size(width = 50f, height = 52f),
            )
            drawPath(path = paths.mouth, color = PupilColor)
        }
    }
}

private data class StaticMascotPaths(
    val stem: Path,
    val leftLeaf: Path,
    val rightLeaf: Path,
    val tail: Path,
    val back: Path,
    val belly: Path,
    val bodyOutline: Path,
    val mouth: Path,
)

private fun buildStaticMascotPaths(): StaticMascotPaths =
    StaticMascotPaths(
        stem = parsePath("M770 274C766 235 768 191 773 158L794 147C798 188 797 235 809 274Z"),
        leftLeaf =
            parsePath(
                "M792 143C788 119 759 93 727 86C694 78 663 85 641 99C615 115 613 135 628 153C650 179 696 185 730 180C756 178 782 167 792 153Z",
            ),
        rightLeaf =
            parsePath(
                "M794 143C799 117 831 101 864 101C900 98 930 111 950 130C970 148 971 168 950 183C929 198 894 200 864 195C829 190 797 174 794 151Z",
            ),
        tail =
            parsePath(
                "M328 394C330 351 309 319 282 319C268 319 258 325 250 336C233 318 215 318 201 329C169 353 165 392 177 427C185 449 200 467 212 480C180 458 147 447 124 453C95 459 81 480 89 509L101 527C81 542 79 567 94 585C117 613 166 605 209 585C189 605 171 631 171 659C170 690 184 716 204 722C220 727 237 718 249 708C262 730 285 733 302 719C320 705 327 680 327 651Z",
            ),
        back =
            parsePath(
                "M258 555C243 493 264 442 315 400C409 323 585 273 735 270C839 265 922 287 981 341C1041 395 1074 479 1062 555L1059 570C800 590 500 580 258 555Z",
            ),
        belly =
            parsePath(
                "M258 555C500 580 800 590 1059 570C1048 637 1007 690 943 729C889 763 817 770 739 769C614 770 486 742 391 701C311 666 268 616 258 555Z",
            ),
        bodyOutline =
            parsePath(
                "M258 555C243 493 264 442 315 400C409 323 585 273 735 270C839 265 922 287 981 341C1041 395 1074 479 1062 555C1053 628 1007 690 943 729C889 763 817 770 739 769C614 770 486 742 391 701C311 666 268 616 258 555Z",
            ),
        mouth = parsePath("M801 588H894C880 611 864 633 849 643C834 639 815 613 801 588Z"),
    )

private fun parsePath(pathData: String): Path = PathParser().parsePathString(pathData).toPath()

private const val DEFAULT_WIDTH_DP: Float = 84f
private const val DEFAULT_HEIGHT_DP: Float = 60f
private const val VIEWBOX_MIN_X: Float = 65f
private const val VIEWBOX_MIN_Y: Float = 75f
private const val VIEWBOX_WIDTH: Float = 1020f
private const val VIEWBOX_HEIGHT: Float = 715f
private const val STROKE_WIDTH: Float = 14f

private val LeafColor: Color = Color(0xFF83C83E)
private val LeafStrokeColor: Color = Color(0xFF18241B)
private val TailColor: Color = Color(0xFF80C440)
private val BackColor: Color = Color(0xFFF68E2C)
private val BellyColor: Color = Color(0xFFF3DDC4)
private val BodyStrokeColor: Color = Color(0xFF18201A)
private val EyeWhiteColor: Color = Color(0xFFFFFFFF)
private val EyeStrokeColor: Color = Color(0xFF141413)
private val PupilColor: Color = Color(0xFF080909)
