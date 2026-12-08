package io.github.chinokou.maipanel.core.ui.graph

/** 关系图节点的视觉语义分类（docs/ARCHITECTURE.md §11.5、§11.6 第 5 条）。 */
public enum class MaiGraphNodeCategory {
    /** 主要实体节点。 */
    Primary,

    /** 次级关联节点（如关系节点）。 */
    Secondary,

    /** 证据来源节点（如文本段）。 */
    Evidence,

    /** 当前检索或定位的焦点节点。 */
    Focus,
}

/** 关系图中的单个节点模型，与服务端 DTO 解耦。 */
public data class MaiGraphNode(
    public val id: String,
    public val label: String,
    public val category: MaiGraphNodeCategory = MaiGraphNodeCategory.Primary,
    public val weight: Float = 1f,
    public val subtitle: String = "",
    public val emphasized: Boolean = false,
)

/** 关系图中的单条连线模型。 */
public data class MaiGraphEdge(
    public val id: String,
    public val sourceId: String,
    public val targetId: String,
    public val label: String = "",
    public val weight: Float = 1f,
    public val directed: Boolean = false,
)

/** 关系图输入数据包。 */
public data class MaiGraphData(
    public val nodes: List<MaiGraphNode> = emptyList(),
    public val edges: List<MaiGraphEdge> = emptyList(),
)

/** 关系图布局算法模式。 */
public enum class MaiGraphLayoutMode {
    /** 确定性力导向布局（枢纽居中、胶囊防重叠，适用于实体关系图）。 */
    ForceDirected,

    /** 放射分层布局（焦点居中，关系与证据分环排布）。 */
    RadialHierarchy,

    /** 三层证据流布局（上层原文段落 -> 中层关系三元组 -> 下层实体，适用于证据子图）。 */
    LayeredHierarchy,
}

/** 关系图当前选中目标。 */
public sealed interface MaiGraphSelection {
    public data object None : MaiGraphSelection

    public data class Node(
        public val nodeId: String,
    ) : MaiGraphSelection

    public data class Edge(
        public val edgeId: String,
    ) : MaiGraphSelection
}

/** 布局计算产出的节点二维位置、等效半径与胶囊半宽半高。 */
public data class MaiGraphPositionedNode(
    public val node: MaiGraphNode,
    public val x: Float,
    public val y: Float,
    public val radius: Float,
    public val halfWidth: Float = radius,
    public val halfHeight: Float = radius,
)

/** 布局计算产出的完整快照，携带边界框与空间网格索引。 */
public class MaiGraphLayoutResult internal constructor(
    public val nodes: List<MaiGraphPositionedNode>,
    public val edges: List<MaiGraphEdge>,
    public val nodeMap: Map<String, MaiGraphPositionedNode>,
    public val minX: Float,
    public val maxX: Float,
    public val minY: Float,
    public val maxY: Float,
    internal val spatialIndex: MaiGraphSpatialIndex,
) {
    public val width: Float
        get() = (maxX - minX).coerceAtLeast(1f)

    public val height: Float
        get() = (maxY - minY).coerceAtLeast(1f)

    public val centerX: Float
        get() = (minX + maxX) * 0.5f

    public val centerY: Float
        get() = (minY + maxY) * 0.5f

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MaiGraphLayoutResult) return false
        return nodes == other.nodes &&
            edges == other.edges &&
            minX == other.minX &&
            maxX == other.maxX &&
            minY == other.minY &&
            maxY == other.maxY
    }

    override fun hashCode(): Int {
        var result = nodes.hashCode()
        result = 31 * result + edges.hashCode()
        result = 31 * result + minX.hashCode()
        result = 31 * result + maxX.hashCode()
        result = 31 * result + minY.hashCode()
        result = 31 * result + maxY.hashCode()
        return result
    }
}
