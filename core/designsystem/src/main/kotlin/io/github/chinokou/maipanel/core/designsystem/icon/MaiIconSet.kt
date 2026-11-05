package io.github.chinokou.maipanel.core.designsystem.icon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.generated.MaiIconVector
import io.github.chinokou.maipanel.core.designsystem.icon.generated.roundIconVectors
import io.github.chinokou.maipanel.core.designsystem.icon.generated.squareIconVectors

/** 图标变体（docs/ARCHITECTURE.md §11.4）。 */
public enum class MaiIconVariant {
    /** 圆头端点与圆角连接，线宽 1.8。 */
    Round,

    /** 方头端点与尖角连接，线宽 2.5。 */
    Square,
}

/**
 * 图标集：按 [MaiIconRef] 给矢量数据（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 标识缺失属于编程错误，查询时就地抛出。
 */
public interface MaiIconSet {
    /** 取标识对应的图标。 */
    public fun vector(ref: MaiIconRef): ImageVector
}

/**
 * 当前主题提供的图标集。
 *
 * 不提供静默默认值：组件必须在 `MaiTheme` 之内使用，缺失主题属于编程错误，读取时就地抛出。
 */
public val LocalMaiIconSet: ProvidableCompositionLocal<MaiIconSet> =
    staticCompositionLocalOf {
        throw IllegalStateException("读取图标集时没有 MaiTheme，组件必须包在 MaiTheme 之内")
    }

/** 主题提供的图标集，默认圆头变体；两套变体各自缓存已构造的矢量。 */
@Composable
internal fun rememberMaiIconSet(variant: MaiIconVariant = MaiIconVariant.Round): MaiIconSet = remember(variant) { maiIconSet(variant) }

/** 取指定变体的图标集；不依赖组合，供测试与生成校验使用。 */
internal fun maiIconSet(variant: MaiIconVariant): MaiIconSet =
    when (variant) {
        MaiIconVariant.Round -> RoundIconSet
        MaiIconVariant.Square -> SquareIconSet
    }

private val RoundIconSet: MaiIconSet by lazy { GeneratedIconSet(roundIconVectors) }

private val SquareIconSet: MaiIconSet by lazy { GeneratedIconSet(squareIconVectors) }

/** 生成物数据的图标集：按标识建索引，构造过的矢量留在进程内。 */
private class GeneratedIconSet(
    vectors: List<MaiIconVector>,
) : MaiIconSet {
    private val byId: Map<String, MaiIconVector> = vectors.associateBy { vector -> vector.id }
    private val cache: MutableMap<String, ImageVector> = mutableMapOf()

    override fun vector(ref: MaiIconRef): ImageVector =
        cache.getOrPut(ref.id) {
            val vector: MaiIconVector =
                byId[ref.id]
                    ?: throw IllegalStateException("图标集里没有标识为 ${ref.id} 的图标")
            vector.toImageVector()
        }
}

/** 把生成物的路径数据构造成 24dp 的矢量。 */
private fun MaiIconVector.toImageVector(): ImageVector {
    val builder: ImageVector.Builder =
        ImageVector
            .Builder(
                name = "MaiIcons.$id",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
                autoMirror = autoMirror,
            ).also { builder ->
                paths.forEach { path ->
                    if (path.filled) {
                        builder.addPath(
                            pathData = addPathNodes(path.pathData),
                            fill = SolidColor(Color.Black),
                        )
                    } else {
                        builder.addPath(
                            pathData = addPathNodes(path.pathData),
                            stroke = SolidColor(Color.Black),
                            strokeLineWidth = strokeLineWidth,
                            strokeLineCap = strokeLineCap,
                            strokeLineJoin = strokeLineJoin,
                        )
                    }
                }
            }
    return builder.build()
}
