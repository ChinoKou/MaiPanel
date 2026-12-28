<h1><a name="top"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/cover-dark.svg" /><img src="docs/assets/zh/cover-light.svg" width="100%" alt="MaiPanel · MaiBot WebUI 的 Android 原生客户端" /></picture></h1>

<p><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/strip-status-dark.svg" /><img src="docs/assets/zh/strip-status-light.svg" width="55%" alt="早期开发阶段 · 欢迎反馈与共建" /></picture><a href="https://github.com/ChinoKou/MaiPanel/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/strip-issues-dark.svg" /><img src="docs/assets/zh/strip-issues-light.svg" width="15%" alt="反馈问题" /></picture></a><a href="https://github.com/ChinoKou/MaiPanel/pulls"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/strip-pr-dark.svg" /><img src="docs/assets/zh/strip-pr-light.svg" width="15%" alt="参与开发" /></picture></a><a href="README.en.md"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/strip-lang-dark.svg" /><img src="docs/assets/zh/strip-lang-light.svg" width="15%" alt="Switch to English" /></picture></a></p>

## <a name="connect"></a><img src="docs/assets/shared/icon.svg" width="34" align="absmiddle" alt="" /> 安装与连接

<p>
  <a href="https://github.com/ChinoKou/MaiPanel/releases/latest"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/download-dark.svg" /><img src="docs/assets/zh/download-light.svg" width="138" alt="下载正式版" /></picture></a>&nbsp;
  <a href="https://github.com/ChinoKou/MaiPanel/releases/tag/nightly"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nightly-dark.svg" /><img src="docs/assets/zh/nightly-light.svg" width="138" alt="下载 Nightly" /></picture></a>
</p>

需要 **Android 10 或更高版本**。多数手机安装 `arm64-v8a` 版 APK，不确定设备架构时选择 `universal`。

在电脑或服务器上完成 [MaiBot](https://github.com/Mai-with-u/MaiBot) 的首次配置后，复制手机浏览器能够打开的 WebUI 网址，回到 MaiPanel 添加这台实例。

1. 点击 **新建** 打开连接弹窗，选择 **地址直连**。
2. 在 **实例地址** 粘贴网址；**显示名称** 留空时默认使用主机名。
3. 输入 **访问令牌**，点击 **保存** 留在实例列表，或点击 **保存并登录** 立即连接。[查看直连表单](docs/assets/zh/new-connection-light.svg)

<p align="center">
  <a href="docs/assets/zh/connection-start-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/connection-start-dark.svg" /><img src="docs/assets/zh/connection-start-light.svg" width="318" align="absmiddle" alt="连接页空态与新建直连弹窗，填写名称、地址和访问令牌后保存" /></picture></a>
  <a href="docs/assets/zh/screen-connect-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-connect-dark.svg" /><img src="docs/assets/zh/screen-connect-light.svg" width="318" align="absmiddle" alt="长按实例卡片拖入自动登录凹槽，松手后其他卡片自动补位" /></picture></a>
</p>

**拖拽设为自动登录**　长按常用实例卡片，拖入顶部下沉的「自动登录」凹槽即可在下次启动时自动连接，卡片左侧同步亮起强调色条；向下拖回列表即可取消，长按也能直接在列表内拖拽调整排列顺序。登录后，点击首页顶部的实例卡片即可随时切换。

**原地编辑与卡片手势**　轻触卡片或右侧箭头可原地展开编辑表单，向左滑动露出删除按钮，列表右上角的 **多选** 支持批量清理。连接期间卡片外框环绕扫光，右侧操作转为 **取消** 可随时中止；遇到网络超时、证书校验或令牌错误时，诊断提示与恢复按钮直接展开在卡片内部。

<details>
<summary><strong>通过 EasyTier 在外面连接家里的麦麦</strong></summary>

1. 在 MaiBot 侧安装并启用 [MaiPanel-Bridge](https://github.com/ChinoKou/MaiPanel-Bridge)，启动桥接服务并打开配对页面。
2. 在「新建 → 隧道桥接」中扫描配对二维码，或粘贴完整配对码后点击 **解析配对码**。
3. 核对网关证书指纹并点击 **开始配对**，一体化进度卡会实时勾选密钥生成、隧道建立与握手状态；连通后输入访问令牌，点击 **保存并登录**。

点击首页顶栏的 EasyTier 延迟胶囊可打开网络状态弹窗。内置网络拓扑画布支持双指缩放、单指平移与双击复位，点选任意节点或连线可在画布下方查看协议与双向延迟；存在备选路线时，右上角可在 **全部直连** 与 **仅主路径** 之间切换。

<p align="center">
  <a href="docs/assets/zh/screen-easytier-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-easytier-dark.svg" /><img src="docs/assets/zh/screen-easytier-light.svg" width="320" alt="EasyTier 网络状态弹窗与交互式网络拓扑画布" /></picture></a>
</p>

</details>

## <a name="home"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-home-dark.svg" /><img src="docs/assets/zh/nav-home-light.svg" width="29" align="absmiddle" alt="" /></picture> 首页与导航

顶部实例总览卡将运行信息收进一块下沉仪表屏：运行时长按秒跳动，下方并排呈现 HTTP 探测脉冲与 WebSocket 双向流光两条连接轨道，通道中断或暂停时右侧直接浮现 **重连** 键帽；点击卡片主体打开实例切换，底部状态格可直达对应开关设置。

<p align="center">
  <a href="docs/assets/zh/screen-home-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-home-dark.svg" /><img src="docs/assets/zh/screen-home-light.svg" width="300" align="absmiddle" alt="首页自上而下排布实例总览仪表卡、应用抽屉、统计小组件与底部导航" /></picture></a>
  <a href="docs/assets/zh/catalog-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/catalog-dark.svg" /><img src="docs/assets/zh/catalog-light.svg" width="444" align="absmiddle" alt="全部应用页提供首页显示与固定导航独立开关，拖动六点手柄调整排序" /></picture></a>
</p>

**首页与底栏独立编排**　在「全部应用」里，每张卡片下方都设有 **首页显示** 与 **固定导航** 两个开关，切换到对应排序页签即可按住右侧六点手柄拖拽调整顺序，统一经顶栏保存胶囊生效。底栏首位固定为首页，旁边最多放置四个常用应用；不常打开的页面留在应用目录里，也能从首页顶栏的放大镜全局搜索。

**小组件拖拽与范围联动**　点击首页底部的 **编辑小组件** 打开底部面板，按住六点手柄拖拽排序或增删卡片都会立即生效。多张统计小组件共享同一组时间范围，在任意一张卡片切换 `24 小时`、`7 天` 或 `30 天` 时，其余统计卡片同步刷新，各自选中的子页签保持原位。

**双页签通知中心**　点击首页顶栏铃铛打开通知中心，本机提醒收件箱与官方公告更新按双页签分开呈现，未登录状态下也能查阅本机提醒。

## <a name="settings"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-bot-dark.svg" /><img src="docs/assets/zh/nav-bot-light.svg" width="29" align="absmiddle" alt="" /></picture> 麦麦设置

**概览直达与高亮定位**　默认进入的概览页以深色示波屏浓缩常用项启用进度，下方按模块整理高频摘要。点击概览中的任意模块或子项（例如「上下文」），页面会直接切入对应组合页，自动展开折叠区块并滚动到位，同时以醒目边框短促高亮这组输入框。

**三级目录与源文件检索**　打开 **设置目录** 可按「概览」「常用」「全部」「特殊」逐级浏览，存在未保存改动或保存失败的分区会直接在目录行亮起状态圆点。从「特殊 → 源文件编辑」或概览底部的 **TOML 源码** 卡片可进入等宽原文编辑；展开查找栏后，当前命中项和其余命中项以不同底色区分，`Aa` 切换大小写，`.*` 开启正则表达式，展开 **替换** 支持逐处替换或全部替换。

<p align="center">
  <a href="docs/assets/zh/screen-settings-millennium-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-settings-millennium-dark.svg" /><img src="docs/assets/zh/screen-settings-millennium-light.svg" width="332" align="absmiddle" alt="点击概览中的上下文，直接跳转至聊天与回复并高亮对应输入框区块" /></picture></a>
  <a href="docs/assets/zh/source-search-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/source-search-dark.svg" /><img src="docs/assets/zh/source-search-light.svg" width="332" align="absmiddle" alt="从设置目录进入 TOML 源文件编辑器，逐处查找、批量替换并核对差异" /></picture></a>
</p>

**草稿守护与差异确认**　编辑修改暂存在当前页签内存中，切换页签、离开页面或切回后台前都会询问是否放弃未保存草稿。字段校验提示直接显示在对应输入框旁并自动展开所在折叠块；提交源文件或在保存前检测到服务端配置已被改动时，界面会先列出变更差异供逐项核对。

## <a name="models"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-models-dark.svg" /><img src="docs/assets/zh/nav-models-light.svg" width="29" align="absmiddle" alt="" /></picture> 模型管理

主页面顶部以一张三栏概要卡收纳 **厂商与模型** 入口，下方直接排布 **功能分配** 任务列表；向上滚动浏览时，顶部控制行会平滑固定在顶栏下方，方便随时切换多选或显示高级任务。

<p align="center">
  <a href="docs/assets/zh/screen-models-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-models-dark.svg" /><img src="docs/assets/zh/screen-models-light.svg" width="306" align="absmiddle" alt="模型管理主页顶部展示厂商与模型概要卡，下方展开功能分配卡片列表" /></picture></a>
  <a href="docs/assets/zh/screen-providers-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-providers-dark.svg" /><img src="docs/assets/zh/screen-providers-light.svg" width="306" align="absmiddle" alt="厂商与模型二级页按提供商折叠展示连接测试结果与下沉模型子卡" /></picture></a>
</p>

**任务调序与快捷浮层**　展开任意任务卡片即可看到所选模型列表，按住六点手柄拖动即可调整顺序，向左滑动快速移除，长按行条目可进入批量移除模式。卡片右侧的图标按钮分别打开状态信息弹窗与参数编辑底部浮层。

**厂商折叠卡与分组筛选**　点击顶部「厂商与模型」进入二级管理页，每家提供商以可折叠卡片排布，内置连接测试按钮与下沉模型子卡。输入模型名称或标识并按类型筛选时，结果仍保持按提供商分组并自动展开命中项；点击测试结果标签即可展开耗时与返回详情。

**长按保存胶囊管理副本**　整页改动统一经顶栏保存状态胶囊提交；**长按保存胶囊** 可唤出「配置副本」管理弹窗，将当前搭配命名保存，或在切换副本前顺带归档正在使用的配置。

## <a name="chat"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-chat-dark.svg" /><img src="docs/assets/zh/nav-chat-light.svg" width="29" align="absmiddle" alt="" /></picture> 麦麦聊天

会话列表将上方的「与麦麦聊天」与下方的「麦麦的聊天流」上下分区，外部会话行内直观呈现平台、会话类型与当前状态指示点。展开顶栏更多菜单中的工具抽屉即可按群名、昵称或平台检索，点击行尾齿轮直达对应会话的独立设置页。

<p align="center">
  <a href="docs/assets/zh/screen-chat-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-chat-dark.svg" /><img src="docs/assets/zh/screen-chat-light.svg" width="318" align="absmiddle" alt="聊天室与外部聊天流上下分区的会话列表" /></picture></a>
  <a href="docs/assets/zh/screen-chat-room-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-chat-room-dark.svg" /><img src="docs/assets/zh/screen-chat-room-light.svg" width="318" align="absmiddle" alt="互动聊天室的消息气泡、内联折叠过程卡片与底部输入栏" /></picture></a>
</p>

**沉浸对话与内联折叠卡片**　进入聊天后底部导航栏自动收起，留出完整阅读空间。进行中的处理轮次以内联折叠卡片穿插在消息气泡之间，实时展开进度并在结束后自动收拢。输入栏下方并排提供图片、我的表情与文件附件入口（服务端启用文件功能后自动显示）；中间带头像的身份胶囊可随时打开身份设置弹窗，用于更换头像、修改显示昵称，以及分别开关「隐藏通知消息正文」和「加载会话头像」。

<details>
<summary><strong>查看聊天流实时观察界面</strong></summary>

实时观察页把服务端事件整理为可折叠的时间线卡片穿插在消息气泡之间：收起卡片时可以连续阅读消息，展开后沿时间轨按轮次查看思考摘要、调用参数与返回数据，并支持一键跳转至对应的推理记录。

展开顶栏更多菜单即可直接查看嵌入式统计摘要，或打开带三段切换的底部辅助浮层，在 **统计**、**当前上下文** 与 **子代理** 之间来回切换；工具栏同时提供回跳上一条回复与清屏操作。

<p align="center">
  <a href="docs/assets/zh/screen-chat-observe-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-chat-observe-dark.svg" /><img src="docs/assets/zh/screen-chat-observe-light.svg" width="336" alt="聊天流实时观察页的消息气泡与折叠事件时间线" /></picture></a>
</p>

</details>

## <a name="logs"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-logs-dark.svg" /><img src="docs/assets/zh/nav-logs-light.svg" width="29" align="absmiddle" alt="" /></picture> 麦麦日志与推理过程

「麦麦日志」以全屏深色示波屏呈现实时日志，并按示波屏底色自动校准各模块名称的文字对比度。向上翻阅历史记录时自动暂停贴底，右下角渐显回底浮钮，手动滑回底部自动恢复跟随。打开 **筛选与排版** 面板，可按最低等级、时间范围、回放条数与模块勾选缩小视野，并实时切换三种换行模式：

<p align="center">
  <a href="docs/assets/zh/log-layout-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/log-layout-dark.svg" /><img src="docs/assets/zh/log-layout-light.svg" width="432" align="absmiddle" alt="示波屏排版面板中的三种换行模式、字号与行距滑块" /></picture></a>
  <a href="docs/assets/zh/screen-logs-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-logs-dark.svg" /><img src="docs/assets/zh/screen-logs-light.svg" width="268" align="absmiddle" alt="全屏深色示波屏呈现日志时间、级别色标、模块名称与正文" /></picture></a>
</p>

- **自动换行**　正文随屏幕宽度折行，适合逐条连续阅读。
- **紧凑预览（最多 3 行）**　每条最多展示三行摘要，点击条目弹出详情查看完整正文。
- **单行横向滚动**　保留原文换行结构，支持纵横双向自由拖动与惯性滑行。

字号与行距滑块两侧均设有加减微调按钮，方便在手机屏幕上精确调整。工具抽屉里的清屏操作仅隐藏当前屏幕记录且随时可以恢复，应用退到后台暂停接收期间若错过新日志，顶部会提示一键补拉。

<details>
<summary><strong>查看推理记录与重放工作台</strong></summary>

在聊天流中点击带有推理记录的轮次，或在「推理过程」按阶段、会话与工具名称检索。详情页按记录实际包含的内容动态呈现 **概览**、**上下文**、**工具**、**纯文本** 与沙箱只读预览的 **HTML** 页签；长上下文支持按角色筛选、关键词搜索与一键展开或收起。点击顶栏 **导出** 保存或复制 JSON 时，可以开启 **抹去昵称** 将用户名称统一替换为占位标识。

<p align="center">
  <a href="docs/assets/zh/screen-reasoning-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-reasoning-dark.svg" /><img src="docs/assets/zh/screen-reasoning-light.svg" width="300" alt="推理记录详情页的分页切换、指标卡片与展开的输出结果" /></picture></a>
  <a href="docs/assets/zh/screen-replay-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-replay-dark.svg" /><img src="docs/assets/zh/screen-replay-light.svg" width="300" alt="推理重放工作台分区展示上下文编排、工具定义与模型执行参数" /></picture></a>
</p>

点击 **重放** 进入分级组织的重放工作台：进入 **上下文编排** 可以拖拽调整条目顺序、单条屏蔽，并在表单模式与 JSON 源码之间切换编辑；进入 **工具定义** 可切换继承源记录、自定义工具集或禁用全部工具；回到主卡即可设定目标模型、温度、最大 Token 与 1 至 20 次批量执行次数，批量执行结束后以示波屏汇总成功率与平均耗时。点击 **执行重放** 会实际发起模型请求，费用按提供商规则计算。

</details>

## <a name="learning"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-learning-dark.svg" /><img src="docs/assets/zh/nav-learning-light.svg" width="29" align="absmiddle" alt="" /></picture> 麦麦学习

表达列表在单张卡片内排布情境标题、下沉风格框、来源信息与右上角精选星标，支持向左滑动删除与长按批量管理。打开 **卡片快速审核**，屏幕中央呈现三层卡片堆叠与实时进度条，专为手机单手快速筛选设计：

<p align="center">
  <a href="docs/assets/zh/screen-expressions-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-expressions-dark.svg" /><img src="docs/assets/zh/screen-expressions-light.svg" width="318" align="absmiddle" alt="表达列表卡片展示情境、风格、来源、时间与精选星标" /></picture></a>
  <a href="docs/assets/zh/screen-learning-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-learning-dark.svg" /><img src="docs/assets/zh/screen-learning-light.svg" width="318" align="absmiddle" alt="卡片快速审核的三层牌堆手势、会话计数与底部操作按钮" /></picture></a>
</p>

**向上滑动** 查看下一条，**向下滑动** 返回上一条；在「未精选（随机）」队列中 **向右滑动** 精选通过，**向左滑动** 直接拒绝并删除当前表达。拖动时卡片随角度倾斜并浮现印章反馈，卡片右上角支持就地编辑，下方也提供对应操作按钮；顶部可切换至「已精选（最新）」队列进行复核。

<details>
<summary><strong>浏览学习工作台、黑话词库与表情包相册</strong></summary>

<p align="center">
  <a href="docs/assets/zh/screen-learning-hub-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-learning-hub-dark.svg" /><img src="docs/assets/zh/screen-learning-hub-light.svg" width="300" alt="麦麦学习顶部的三段工作台、计数指标屏与分组入口卡片" /></picture></a>
  <a href="docs/assets/zh/screen-emojis-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-emojis-dark.svg" /><img src="docs/assets/zh/screen-emojis-light.svg" width="300" alt="表情包三列网格展示缩略图、格式、标签与使用次数" /></picture></a>
</p>

「麦麦学习」顶部以 **表达方式**、**黑话** 与 **表情包** 三段工作台汇总统计与分组入口。黑话词库支持按词条或释义搜索、多条件组合筛选与长按批量标记；表情包库支持在 **三列网格** 与 **详情列表** 之间切换，可开启列表直接播放动图，点击缩略图进入全屏灯箱双指缩放浏览，并在详情面板一键保存到手机相册。

</details>

## <a name="memory"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-memory-dark.svg" /><img src="docs/assets/zh/nav-memory-light.svg" width="29" align="absmiddle" alt="" /></picture> 长期记忆

打开「长期记忆 → 知识图谱」，全屏网格画布支持双指缩放、单指平移与双击自动居中，高权重节点以圆角文字胶囊呈现，拥挤区域自动收拢为圆点避免遮挡。点选任意节点后，直接相连的节点与连线同步高亮，画布底部滑出轻量预览条，轻触相邻关系即可逐跳漫游。

<p align="center">
  <a href="docs/assets/zh/screen-graph-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-graph-dark.svg" /><img src="docs/assets/zh/screen-graph-light.svg" width="316" alt="知识图谱关系网画布与底部的缩放居中控制栏" /></picture></a>
  <a href="docs/assets/zh/screen-graph-detail-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-graph-detail-dark.svg" /><img src="docs/assets/zh/screen-graph-detail-light.svg" width="316" alt="三层证据子图按原文片段、关系三元组与涉及词条分层排列" /></picture></a>
</p>

从底部预览打开 **证据子图**，画布转为三层分层排布，顺着连线向上即可追溯支持某条关系的原文片段。底栏常驻缩放、居中与 **返回关系网** 按钮，顶栏也能一键切换到排行列表，点击列表条目中的定位按钮即可回到画布聚焦该节点。

<details>
<summary><strong>查看人物印象与记忆动态</strong></summary>

<p align="center">
  <a href="docs/assets/zh/screen-person-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-person-dark.svg" /><img src="docs/assets/zh/screen-person-light.svg" width="300" alt="人物详情页的顶部规格卡与画像、覆写、证据、别名四段页签" /></picture></a>
  <a href="docs/assets/zh/screen-memory-events-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-memory-events-dark.svg" /><img src="docs/assets/zh/screen-memory-events-light.svg" width="300" alt="按日期分组的记忆动态时间轴，列表内直接标出增删变更" /></picture></a>
</p>

进入「长期记忆 → 人物印象」打开人物详情，顶部身份规格卡下方以 **画像**、**覆写**、**证据** 与 **别名** 四段页签组织内容，画像正文在独立文档框内排版展示。进入「长期记忆 → 记忆动态」，贯通竖向时间轴按日期自动分组，按聊天、时间与分类筛选后，列表卡片直接用 `+` 与 `−` 标明新增和移除的条目，点击可展开完整变更与对象直达入口。

</details>

## <a name="panel"></a><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/nav-panel-dark.svg" /><img src="docs/assets/zh/nav-panel-light.svg" width="29" align="absmiddle" alt="" /></picture> 面板设置

MaiPanel 内置 **千禧** 与 **原版** 两套视觉风格，共用同一套组件与五种承载面（机壳、面板、屏幕、示波屏、键帽），切换时连同图标轮廓、字体排版、动效节奏与触控反馈一并生效：

- **千禧**　铺设连续点阵的机壳与凸起面板、带网格的下沉输入屏、深色示波屏、分段刻度仪表与带立体底座的键帽；按下时键帽顶面下沉且关闭水波纹，搭配方角图标、Departure Mono 像素标题与 JetBrains Mono 等宽字体。
- **原版**　采用 Material 3 的连续圆角卡片、柔和阴影、连续进度条、圆形滑钮、圆角图标与涟漪反馈，在 Android 12 及以上支持开启壁纸动态色彩。

<p align="center">
  <a href="docs/assets/zh/themes-materials-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/themes-materials-dark.svg" /><img src="docs/assets/zh/themes-materials-light.svg" width="960" alt="千禧与原版同屏对比卡片、输入框、仪表、滑块、聊天气泡、底部导航与五种承载面图例" /></picture></a>
</p>

进入「面板设置 → 外观」即可切换风格并在顶部色卡实时预览；两种风格均支持浅色、深色、跟随系统，并自动响应系统高对比度设置。[查看原版风格的麦麦设置](docs/assets/zh/screen-settings-original-light.svg)

### 锁屏后的连接与提醒

默认情况下，MaiPanel 退到后台后自动暂停 WebSocket 以节省电量，回到前台立刻重连。若需在锁屏后持续接收提醒，进入「面板设置 → 实时连接与后台保活」，按界面上的递进引导完成配置：

1. 展开 **系统后台准备**，依次完成 **通知权限**、**关闭电池优化限制** 与 **允许后台运行** 三项配置，返回应用后自动复检状态。
2. 三项全部显示就绪后，下方解锁并开启 **后台保持 WebSocket 连接**。
3. 在 **后台事件订阅** 中按需开启「与麦麦聊天的消息」「麦麦实时日志」或「聊天流实时观察」。

<p align="center">
  <a href="docs/assets/zh/screen-readiness-light.svg"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/screen-readiness-dark.svg" /><img src="docs/assets/zh/screen-readiness-light.svg" width="332" align="absmiddle" alt="系统后台准备从待配置变为已就绪后，下方后台保持连接开关自动解锁" /></picture></a>
</p>

在「面板设置 → 通知设置」里，可以分别调整各模块的系统通知渠道与应用内顶部横幅；在「面板设置 → 自动更新」里，可以切换正式版或 Nightly 通道，并对镜像源一键测速与拖拽排序。

<details>
<summary><strong>管理和导出手机上的记录</strong></summary>

打开左侧应用菜单进入 **存储空间**，查看本机占用与按实例分类的存储域，支持一键整理数据库回收空间，也能按域设置保留天数与条数上限。按关键词、时间范围与状态筛选后，可导出为 `JSON Lines (.jsonl)`、`JSON (.json)` 或 `CSV (.csv)` 文件。

</details>

<p><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/footer-brand-dark.svg" /><img src="docs/assets/zh/footer-brand-light.svg" width="50%" alt="MaiPanel · Kotlin 与 Jetpack Compose" /></picture><a href="https://github.com/ChinoKou/MaiPanel/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/footer-feedback-dark.svg" /><img src="docs/assets/zh/footer-feedback-light.svg" width="25%" alt="反馈问题" /></picture></a><a href="#top"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/zh/footer-top-dark.svg" /><img src="docs/assets/zh/footer-top-light.svg" width="25%" alt="返回顶部" /></picture></a></p>

<sub>项目许可　<a href="LICENSE">GNU GPL v3</a><br />第三方声明　<a href="THIRD_PARTY_NOTICES.md">开源协议与素材清单</a></sub>
