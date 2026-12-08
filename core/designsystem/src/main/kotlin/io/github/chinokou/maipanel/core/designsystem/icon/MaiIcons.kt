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

        /** 快速回到底部。 */
        public val scrollToBottom: MaiIconRef = MaiIconRef("scroll-to-bottom")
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

        /** 触发连接或能力测试。 */
        public val test: MaiIconRef = MaiIconRef("test")

        /** 导出或下载文件。 */
        public val download: MaiIconRef = MaiIconRef("download")

        /** 暂停实时更新。 */
        public val pause: MaiIconRef = MaiIconRef("pause")

        /** 恢复实时更新。 */
        public val play: MaiIconRef = MaiIconRef("play")

        /** 发送消息。 */
        public val send: MaiIconRef = MaiIconRef("send")

        /** 添加文件附件。 */
        public val attachFile: MaiIconRef = MaiIconRef("attach-file")

        /** 添加图片。 */
        public val imageAdd: MaiIconRef = MaiIconRef("image-add")

        /** 引用或回复。 */
        public val reply: MaiIconRef = MaiIconRef("reply")

        /** 在外部打开或跳转。 */
        public val openExternal: MaiIconRef = MaiIconRef("open-external")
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

        /** 服务器与运行实例。 */
        public val server: MaiIconRef = MaiIconRef("server")

        /** 聊天与消息。 */
        public val chat: MaiIconRef = MaiIconRef("chat")

        /** 记忆与语料。 */
        public val memory: MaiIconRef = MaiIconRef("memory")

        /** 学习（表达、黑话与表情包）。 */
        public val learning: MaiIconRef = MaiIconRef("learning")

        /** 插件与扩展。 */
        public val plugins: MaiIconRef = MaiIconRef("plugins")

        /** 监控与实时。 */
        public val monitor: MaiIconRef = MaiIconRef("monitor")

        /** 日志与运行输出。 */
        public val logs: MaiIconRef = MaiIconRef("logs")

        /** 统计与概览。 */
        public val statistics: MaiIconRef = MaiIconRef("stats")

        /** 终端与调试工具。 */
        public val expert: MaiIconRef = MaiIconRef("expert")

        /** 锁与凭证保护。 */
        public val lock: MaiIconRef = MaiIconRef("lock")

        /** 外观与主题。 */
        public val theme: MaiIconRef = MaiIconRef("theme")

        /** 界面语言。 */
        public val language: MaiIconRef = MaiIconRef("language")

        /** 配置与 Bot 设置。 */
        public val config: MaiIconRef = MaiIconRef("config")

        /** 模型与任务分配。 */
        public val models: MaiIconRef = MaiIconRef("models")

        /** 推理思考。 */
        public val brain: MaiIconRef = MaiIconRef("brain")

        /** 工具执行。 */
        public val tools: MaiIconRef = MaiIconRef("tools")

        /** 用户与私聊。 */
        public val user: MaiIconRef = MaiIconRef("user")

        /** 耗时与时间轴。 */
        public val clock: MaiIconRef = MaiIconRef("clock")
    }

    /** 麦麦设置模块专用图标集合。 */
    public object BotSettings {
        /** 麦麦设置模块与 Hero 徽标。 */
        public val module: MaiIconRef = MaiIconRef("bot-module")

        /** 麦麦设置概览页。 */
        public val overview: MaiIconRef = MaiIconRef("bot-overview")

        /** Bot 身份与基础设置。 */
        public val identity: MaiIconRef = MaiIconRef("bot-identity")

        /** 人格设定与性格卡片。 */
        public val personality: MaiIconRef = MaiIconRef("bot-personality")

        /** 聊天交互与对话核心。 */
        public val chat: MaiIconRef = MaiIconRef("bot-chat")

        /** 回复节律与时机。 */
        public val replyTiming: MaiIconRef = MaiIconRef("bot-reply-timing")

        /** 回复风格与语气节奏。 */
        public val replyStyle: MaiIconRef = MaiIconRef("bot-reply-style")

        /** 记忆系统。 */
        public val memory: MaiIconRef = MaiIconRef("bot-memory")

        /** 消息理解与多模态汇总。 */
        public val messages: MaiIconRef = MaiIconRef("bot-messages")

        /** 共享分组与群聊联结。 */
        public val sharedGroups: MaiIconRef = MaiIconRef("bot-shared-groups")

        /** 全部设置分区目录。 */
        public val allSections: MaiIconRef = MaiIconRef("bot-all-sections")

        /** TOML 配置源码与直接编辑。 */
        public val source: MaiIconRef = MaiIconRef("bot-source")

        /** 能力编排与调度中心。 */
        public val capabilities: MaiIconRef = MaiIconRef("bot-capabilities")

        /** 表达方式学习。 */
        public val expression: MaiIconRef = MaiIconRef("bot-expression")

        /** 俚语与黑话词库。 */
        public val jargon: MaiIconRef = MaiIconRef("bot-jargon")

        /** 表情包贴纸与使用策略。 */
        public val emoji: MaiIconRef = MaiIconRef("bot-emoji")

        /** 桌面宠物与互动。 */
        public val desktopPet: MaiIconRef = MaiIconRef("bot-desktop-pet")

        /** 视觉图像与识图理解。 */
        public val visual: MaiIconRef = MaiIconRef("bot-visual")

        /** 消息接收与入站过滤。 */
        public val messageReceive: MaiIconRef = MaiIconRef("bot-message-receive")

        /** 语音输入输出功能。 */
        public val voice: MaiIconRef = MaiIconRef("bot-voice")

        /** 关键词匹配与触发响应。 */
        public val keywordReaction: MaiIconRef = MaiIconRef("bot-keyword")

        /** 回复润色与后处理。 */
        public val responsePostProcess: MaiIconRef = MaiIconRef("bot-post-process")

        /** 中文错字生成模拟。 */
        public val chineseTypo: MaiIconRef = MaiIconRef("bot-typo")

        /** 回复消息智能分段。 */
        public val responseSplitter: MaiIconRef = MaiIconRef("bot-splitter")

        /** HTTP 接口与网关。 */
        public val http: MaiIconRef = MaiIconRef("bot-http")

        /** WebUI 控制台与服务。 */
        public val webui: MaiIconRef = MaiIconRef("bot-webui")

        /** 插件目录与权限管控。 */
        public val plugin: MaiIconRef = MaiIconRef("bot-plugin")

        /** 插件运行时与生命周期。 */
        public val pluginRuntime: MaiIconRef = MaiIconRef("bot-plugin-runtime")

        /** 日志级别与日志输出。 */
        public val log: MaiIconRef = MaiIconRef("bot-log")

        /** 调试开关与诊断追踪。 */
        public val debug: MaiIconRef = MaiIconRef("bot-debug")

        /** 遥测采样与统计。 */
        public val telemetry: MaiIconRef = MaiIconRef("bot-telemetry")

        /** MaimMessage 中继客户端协议。 */
        public val maimMessage: MaiIconRef = MaiIconRef("bot-maim-message")

        /** 实验性前沿功能。 */
        public val experimental: MaiIconRef = MaiIconRef("bot-experimental")

        /** 智能体任务与自动化。 */
        public val agent: MaiIconRef = MaiIconRef("bot-agent")

        /** 电脑桌面接管与操作。 */
        public val computer: MaiIconRef = MaiIconRef("bot-computer")

        /** 档案文件与存储配额。 */
        public val files: MaiIconRef = MaiIconRef("bot-files")
    }
}
