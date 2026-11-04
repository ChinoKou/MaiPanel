package io.github.chinokou.maipanel.core.designsystem.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 图标集合（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 基础图标取自 `material-icons-core`；库里没有的方向性图标与项目专有图标使用 Material 图标的
 * 官方几何数据以内置矢量描述给出，`autoMirror` 在构造时声明。每一项都是不可变值，可在组合之外读取。
 */
public object MaiIcons {
    /** 导航：页面进出、关闭、菜单与折叠展开。 */
    public object Navigation {
        /** 返回上一页。 */
        public val back: ImageVector = Icons.AutoMirrored.Filled.ArrowBack

        /** 关闭或清除当前内容。 */
        public val close: ImageVector =
            maiIcon(
                name = "MaiIcons.Navigation.close",
                autoMirror = true,
                pathData =
                    "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 " +
                        "5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z",
            )

        /** 打开侧边菜单。 */
        public val menu: ImageVector =
            maiIcon(
                name = "MaiIcons.Navigation.menu",
                autoMirror = true,
                pathData = "M3,18h18v-2L3,16v2zM3,13h18v-2L3,11v2zM3,6v2h18L21,6L3,6z",
            )

        /** 展开被折叠的内容。 */
        public val expand: ImageVector =
            maiIcon(
                name = "MaiIcons.Navigation.expand",
                autoMirror = true,
                pathData = "M16.59,8.59L12,13.17 7.41,8.59 6,10l6,6 6,-6z",
            )

        /** 收起已展开的内容。 */
        public val collapse: ImageVector =
            maiIcon(
                name = "MaiIcons.Navigation.collapse",
                autoMirror = true,
                pathData = "M12,8l-6,6 1.41,1.41L12,10.83l4.59,4.58L18,14z",
            )
    }

    /** 操作：常见的增删改与查询动作。 */
    public object Action {
        /** 添加。 */
        public val add: ImageVector = Icons.Default.Add

        /** 编辑。 */
        public val edit: ImageVector = Icons.Default.Edit

        /** 删除。 */
        public val delete: ImageVector = Icons.Default.Delete

        /** 保存。 */
        public val save: ImageVector =
            maiIcon(
                name = "MaiIcons.Action.save",
                pathData =
                    "M17,3L5,3c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2L21,7l-4,-4z" +
                        "M12,19c-1.66,0 -3,-1.34 -3,-3s1.34,-3 3,-3 3,1.34 3,3 -1.34,3 -3,3zM15,9L5,9L5,5h10v4z",
            )

        /** 复制。 */
        public val copy: ImageVector =
            maiIcon(
                name = "MaiIcons.Action.copy",
                pathData =
                    "M16,1L4,1c-1.1,0 -2,0.9 -2,2v14h2L4,3h12L16,1zM19,5L8,5c-1.1,0 -2,0.9 -2,2v14" +
                        "c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2L21,7c0,-1.1 -0.9,-2 -2,-2zM19,21L8,21L8,7h11v14z",
            )

        /** 刷新。 */
        public val refresh: ImageVector = Icons.Default.Refresh

        /** 搜索。 */
        public val search: ImageVector = Icons.Default.Search

        /** 筛选。 */
        public val filter: ImageVector =
            maiIcon(
                name = "MaiIcons.Action.filter",
                pathData = "M10,18h4v-2h-4v2zM3,6v2h18L21,6L3,6zM6,13h12v-2L6,11v2z",
            )

        /** 排序。 */
        public val sort: ImageVector =
            maiIcon(
                name = "MaiIcons.Action.sort",
                autoMirror = true,
                pathData = "M3,18h6v-2L3,16v2zM3,6v2h18L21,6L3,6zM3,13h12v-2L3,11v2z",
            )
    }

    /** 状态：与文字一起表达结果，颜色之外另有图标。 */
    public object Status {
        /** 成功。 */
        public val success: ImageVector = Icons.Default.CheckCircle

        /** 警告。 */
        public val warning: ImageVector = Icons.Default.Warning

        /** 错误。 */
        public val error: ImageVector =
            maiIcon(
                name = "MaiIcons.Status.error",
                pathData =
                    "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                        "M13,17h-2v-2h2v2zM13,13h-2L11,7h2v6z",
            )

        /** 信息。 */
        public val info: ImageVector = Icons.Default.Info

        /** 进行中。 */
        public val loading: ImageVector =
            maiIcon(
                name = "MaiIcons.Status.loading",
                pathData =
                    "M12,6v3l4,-4 -4,-4v3c-4.42,0 -8,3.58 -8,8 0,1.57 0.46,3.03 1.24,4.26L6.7,14.8" +
                        "c-0.45,-0.83 -0.7,-1.79 -0.7,-2.8 0,-3.31 2.69,-6 6,-6zM18.76,7.74L17.3,9.2" +
                        "c0.44,0.84 0.7,1.79 0.7,2.8 0,3.31 -2.69,6 -6,6v-3l-4,4 4,4v-3c4.42,0 8,-3.58 8,-8" +
                        "c0,-1.57 -0.46,-3.03 -1.24,-4.26z",
            )
    }

    /** 领域：分类标记，含义由文字给出。 */
    public object Domain {
        /** 连接与实例。 */
        public val connection: ImageVector =
            maiIcon(
                name = "MaiIcons.Domain.connection",
                pathData =
                    "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4L11,7L7,7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9" +
                        "L7,15.1c-1.71,0 -3.1,-1.39 -3.1,-3.1zM8,13h8v-2L8,11v2zM17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1" +
                        "s-1.39,3.1 -3.1,3.1h-4L13,17h4c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5z",
            )

        /** 聊天与消息。 */
        public val chat: ImageVector =
            maiIcon(
                name = "MaiIcons.Domain.chat",
                pathData =
                    "M20,2H4c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2z",
            )

        /** 记忆与语料。 */
        public val memory: ImageVector =
            maiIcon(
                name = "MaiIcons.Domain.memory",
                pathData =
                    "M18,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4" +
                        "c0,-1.1 -0.9,-2 -2,-2zM6,4h5v8l-2.5,-1.5L6,12V4z",
            )

        /** 插件与扩展。 */
        public val plugins: ImageVector =
            maiIcon(
                name = "MaiIcons.Domain.plugins",
                pathData =
                    "M20.5,11H19V7c0,-1.1 -0.9,-2 -2,-2h-4V3.5C13,2.12 11.88,1 10.5,1S8,2.12 8,3.5V5H4" +
                        "c-1.1,0 -1.99,0.9 -1.99,2v3.8H3.5c1.49,0 2.7,1.21 2.7,2.7s-1.21,2.7 -2.7,2.7H2V20" +
                        "c0,1.1 0.9,2 2,2h3.8v-1.5c0,-1.49 1.21,-2.7 2.7,-2.7 1.49,0 2.7,1.21 2.7,2.7V22H17" +
                        "c1.1,0 2,-0.9 2,-2v-4h1.5c1.38,0 2.5,-1.12 2.5,-2.5S21.88,11 20.5,11z",
            )

        /** 监控与实时。 */
        public val monitor: ImageVector =
            maiIcon(
                name = "MaiIcons.Domain.monitor",
                pathData =
                    "M23,8c0,1.1 -0.9,2 -2,2c-0.18,0 -0.35,-0.02 -0.51,-0.07l-3.56,3.55C16.98,13.64 17,13.82 17,14" +
                        "c0,1.1 -0.9,2 -2,2s-2,-0.9 -2,-2c0,-0.18 0.02,-0.36 0.07,-0.52l-2.55,-2.55" +
                        "C10.36,10.98 10.18,11 10,11s-0.36,-0.02 -0.52,-0.07l-4.55,4.56C4.98,15.65 5,15.82 5,16" +
                        "c0,1.1 -0.9,2 -2,2s-2,-0.9 -2,-2s0.9,-2 2,-2c0.18,0 0.35,0.02 0.51,0.07l4.56,-4.55" +
                        "C8.02,9.36 8,9.18 8,9c0,-1.1 0.9,-2 2,-2s2,0.9 2,2c0,0.18 -0.02,0.36 -0.07,0.52l2.55,2.55" +
                        "C14.64,12.02 14.82,12 15,12s0.36,0.02 0.52,0.07l3.55,-3.56C19.02,8.35 19,8.18 19,8" +
                        "c0,-1.1 0.9,-2 2,-2S23,6.9 23,8z",
            )

        /** 统计与概览。 */
        public val statistics: ImageVector =
            maiIcon(
                name = "MaiIcons.Domain.statistics",
                pathData =
                    "M19,3L5,3c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2L21,5" +
                        "c0,-1.1 -0.9,-2 -2,-2zM9,17L7,17v-7h2v7zM13,17h-2L11,7h2v10zM17,17h-2v-4h2v4z",
            )

        /** 工具与专家模式。 */
        public val expert: ImageVector =
            maiIcon(
                name = "MaiIcons.Domain.expert",
                pathData =
                    "M20,4H4C2.89,4 2,4.9 2,6v12c0,1.1 0.89,2 2,2h16c1.1,0 2,-0.9 2,-2V6C22,4.9 21.11,4 20,4z" +
                        "M20,18H4V8h16V18zM18,17h-6v-2h6V17zM7.5,17l-1.41,-1.41L8.67,13l-2.59,-2.59L7.5,9l4,4L7.5,17z",
            )
    }
}

/** 以内置几何数据构造 24dp 的 Material 图标。 */
private fun maiIcon(
    name: String,
    autoMirror: Boolean = false,
    pathData: String,
): ImageVector =
    ImageVector
        .Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror,
        ).addPath(
            pathData = addPathNodes(pathData),
            fill = SolidColor(Color.Black),
        ).build()
