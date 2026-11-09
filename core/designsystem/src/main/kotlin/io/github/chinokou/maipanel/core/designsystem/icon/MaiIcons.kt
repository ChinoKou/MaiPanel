package io.github.chinokou.maipanel.core.designsystem.icon

import io.github.chinokou.maipanel.core.common.icon.MaiIconRef

/**
 * 图标集合（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 属性给出 [MaiIconRef] 标识，矢量数据由 [LocalMaiIconSet] 按标识提供。标识名与源文件名一致，
 * 方向性图标的镜像在生成配置中声明。
 */
public object MaiIcons {
    /** 导航：页面进出、关闭、菜单与折叠展开。 */
    public object Navigation {
        /** 返回上一页。 */
        public val back: MaiIconRef = MaiIconRef("back")

        /** 进入下一层页面。 */
        public val forward: MaiIconRef = MaiIconRef("forward")

        /** 关闭或清除当前内容。 */
        public val close: MaiIconRef = MaiIconRef("close")

        /** 打开侧边菜单。 */
        public val menu: MaiIconRef = MaiIconRef("menu")

        /** 展开被折叠的内容。 */
        public val expand: MaiIconRef = MaiIconRef("expand")

        /** 收起已展开的内容。 */
        public val collapse: MaiIconRef = MaiIconRef("collapse")

        /** 首页。 */
        public val home: MaiIconRef = MaiIconRef("home")

        /** 设置。 */
        public val settings: MaiIconRef = MaiIconRef("settings")
    }

    /** 操作：常见的增删改与查询动作。 */
    public object Action {
        /** 添加。 */
        public val add: MaiIconRef = MaiIconRef("add")

        /** 编辑。 */
        public val edit: MaiIconRef = MaiIconRef("edit")

        /** 删除。 */
        public val delete: MaiIconRef = MaiIconRef("delete")

        /** 保存。 */
        public val save: MaiIconRef = MaiIconRef("save")

        /** 复制。 */
        public val copy: MaiIconRef = MaiIconRef("copy")

        /** 刷新。 */
        public val refresh: MaiIconRef = MaiIconRef("refresh")

        /** 搜索。 */
        public val search: MaiIconRef = MaiIconRef("search")

        /** 筛选。 */
        public val filter: MaiIconRef = MaiIconRef("filter")

        /** 排序。 */
        public val sort: MaiIconRef = MaiIconRef("sort")

        /** 通知。 */
        public val notifications: MaiIconRef = MaiIconRef("bell")

        /** 更多内容。 */
        public val more: MaiIconRef = MaiIconRef("more")

        /** 显示被遮挡的内容。 */
        public val show: MaiIconRef = MaiIconRef("eye")

        /** 隐藏正在显示的内容。 */
        public val hide: MaiIconRef = MaiIconRef("eye-off")
    }

    /** 状态：与文字一起表达结果，颜色之外另有图标。 */
    public object Status {
        /** 成功。 */
        public val success: MaiIconRef = MaiIconRef("check")

        /** 警告。 */
        public val warning: MaiIconRef = MaiIconRef("warning")

        /** 错误。 */
        public val error: MaiIconRef = MaiIconRef("error")

        /** 信息。 */
        public val info: MaiIconRef = MaiIconRef("info")

        /** 进行中。 */
        public val loading: MaiIconRef = MaiIconRef("refresh")
    }

    /** 领域：分类标记，含义由文字给出。 */
    public object Domain {
        /** 连接与实例。 */
        public val connection: MaiIconRef = MaiIconRef("connection")

        /** 聊天与消息。 */
        public val chat: MaiIconRef = MaiIconRef("chat")

        /** 记忆与语料。 */
        public val memory: MaiIconRef = MaiIconRef("memory")

        /** 插件与扩展。 */
        public val plugins: MaiIconRef = MaiIconRef("plugins")

        /** 监控与实时。 */
        public val monitor: MaiIconRef = MaiIconRef("monitor")

        /** 日志与运行输出。 */
        public val journal: MaiIconRef = MaiIconRef("journal")

        /** 统计与概览。 */
        public val statistics: MaiIconRef = MaiIconRef("stats")

        /** 工具与专家模式。 */
        public val expert: MaiIconRef = MaiIconRef("expert")

        /** 锁与应用锁。 */
        public val lock: MaiIconRef = MaiIconRef("lock")

        /** 外观与主题。 */
        public val theme: MaiIconRef = MaiIconRef("theme")

        /** 界面语言。 */
        public val language: MaiIconRef = MaiIconRef("language")
    }
}
