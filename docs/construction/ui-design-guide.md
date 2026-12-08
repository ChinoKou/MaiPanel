# MaiPanel 界面设计参考与 Core 组件扩展指南

本指南整理 MaiPanel 在手机端形成的界面设计语言、双主题令牌规范、`core` 层组件选用索引与按需抽象方法，供新增或迭代 `feature:apps:*`、`feature:panel:*` 页面时直接查阅。

模块边界、依赖方向与硬性约束以 `docs/ARCHITECTURE.md` 为准；新建模块的目录结构与构建接线流程见 `docs/construction/adding-a-feature.md`。

## 1. 文档定位与按需扩展纪律

1. **参考指引与自由组合**：不同应用在手机端的合理交互形态各不相同。后续应用应按自身核心任务选择最顺手的移动端信息架构，借助 MaiPanel 的设计令牌、五种承载面与 `core` 层积木保持全局双主题协调，避免机械套用桌面端布局。
2. **严守按需抽象**：仅当某种交互模式或视觉积木已经在真实业务中得到验证并出现跨模块复用需求时，才将其提炼进 `core` 层；不预先编写尚无真实调用方的通用大模板或空壳组件。

## 2. 移动端原生设计原则

从服务端能力到手机端原生页面，遵循以下六条转化规律：

```mermaid
flowchart LR
    A["服务端能力与桌面多栏页面"] --> B["分级钻取<br/>MaiPageHost 单屏单任务"]
    A --> C["触控重构<br/>长按说明 / 抽屉 / 拖拽排序"]
    A --> D["顶栏极简<br/>状态胶囊 + 按需工具抽屉"]
    A --> E["弱网容错<br/>内存草稿 / 本地库 / 断档补拉"]
    A --> F["读写分离<br/>高频重组视图 + 原始领域写回"]
```

1. **分级钻取，单屏聚焦单一任务**：桌面端常见的双栏、三栏或复杂弹窗并排布局，在手机窄屏上容易退化为单选下拉盲区或超长纵向堆叠。在应用内部用 `MaiPageHost` 划分清晰的层级（概览或目录 → 列表 → 详情 → 编辑或工作台），同一时刻让一个屏幕集中完成一件事。
2. **脱离鼠标悬停依赖，以原生触控重构交互**：
   - 桌面端的鼠标悬停提示改用长按条目或标签弹出 `MaiInfoDialog`。
   - 桌面端零散的气泡浮层与侧边辅助栏统一收口进 `MaiEditorSheet`（内部可配 `MaiSegmentedBar` 分页）。
   - 字段密集、需要频繁呼出键盘的重表单从居中弹窗升格为 `MaiPageHost` 全屏二级页，按高频与高级分栏直填。
   - 善用左滑动作（`MaiSwipeRevealCard`）、长按拖拽排序（`MaiReorderableColumn` / `MaiReorderableLazyColumn`）与二维自由滑行（`MaiLogViewer`）。
3. **顶栏克制与视口净空，次级工具按需展开**：
   - 顶栏右侧保持克制，典型组合为「双段状态胶囊（`MaiSplitStatusCapsule`）+ 至多两枚图标按钮」，把屏幕主体留给核心内容。
   - 顶栏搜索与筛选图标激活时统一着色为 `MaiColor.accent`，不附加 `showBadgeDot` 红点，也不在顶栏下方强行追加筛选摘要条。
   - 搜索框、快捷批量按钮与临时开关收纳在顶栏下方的 `MaiUtilityDrawer` 中，仅在用户主动打开时展开。
   - 多维筛选与排版设置放入 `MaiEditorSheet` 且改后即生效，数量可能超过 6 项的动态维度（如聊天流、共享组列表）默认折叠，不长期挤占内容区。
   - 进入高沉浸二级页面（如聊天对话、推理重放、全屏图谱）时，通过 `ShellBottomBarEffect(hidden = true)` 隐藏外壳底栏，由页面直接管理 `navigationBars` 与 `ime` 安全区。
4. **面向移动弱网与切后台的状态容错**：
   - 配置编辑采用 ViewModel 内存草稿、`ConfigSaveCapsule` 显式提交、保存前服务端基线比对，以及 `NavigationLeaveEffect` 与 `AppBackgroundEffect` 双重离场守卫，防止弱网环境下误触自动保存或丢失编辑。
   - 实时流与日志借助 Room 3 持久化、被动暂停跟随（用户上滑浏览即停跟，右下角渐显回底按钮）与 `BackgroundGapCard` 断档补拉应对应用退入后台。
   - 瞬态反馈（连接失败提示、模型测试结论）采用限时自动清除机制，避免过期提示长期占据屏幕。
5. **按移动端高频阅读习惯重组信息，面向人类呈现数据**：
   - 页面先呈现用户当前最关注的状态与高频操作，低频配置折叠或归入次级目录，避免把后端原始字段树或全部服务端接口直接铺满首屏。
   - 所有时间、维度、容量与枚举必须先格式化为可读文案，严禁直接渲染 RFC 时间戳、`1024d` 等原始响应字符串或内部枚举英文键；浏览列表不对高频默认态铺满徽标框，仅突出异常态或需要辨认的目标状态。
   - 同一份配置项在不同视图中展示时，所有写入路径必须直指同一底层字段状态，不复制字段副本造成脏状态错位。
6. **双主题同构与物理质感统一**：
   - `Original`（原版）提供现代 Material 3 视觉与动态色彩；`Millennium`（千禧）提供点阵机壳、网格下沉屏、深色示波屏、立体键帽厚度与紧凑按压动效。
   - 两套风格共用同一套令牌与组件树；业务页面严禁直接分支判断 `MaiThemeStyle`。

## 3. 设计令牌、五种承载面与排版体系

### 3.1 六组设计令牌

业务页面与 `core:ui`、`core:form` 组件只能读取 `io.github.chinokou.maipanel.core.designsystem.token` 下的令牌对象，禁止手写字面颜色、字面排版或直接引用 `MaterialTheme`（架构测试强制检查）：

| 令牌对象 | 职责与核心角色 | 使用约定 |
|---|---|---|
| `MaiColor` | 语义底色（`background`、`surface`、`surfaceSunken`）、文字色（`content`、`contentSecondary`、`contentDisabled`）、边框分隔（`border`、`divider`）、强调与操作色（`accent`/`onAccent`/`accentText`、`primaryAction`/`onPrimaryAction`）、四态语义色（`success`/`warning`/`danger`/`info` 及各自 `*Text`）、材质色（`screen*`、`scope*`、`keycap*`）、六领域色 `domain(MaiDomain)` | 浅底状态文字一律使用 `accentText`、`successText`、`warningText`、`dangerText`、`infoText` 或对应 `MaiTextTone`，保障 4.5:1 对比度；`danger` 底色上的前景文字与图标统一使用 `onDanger` / `MaiTextTone.OnDanger` |
| `MaiSpacing` | `page`（页边距）、`section`（区块间距）、`card`（卡片内边距）、`field`（字段间距）、`listItem`（列表行距）、`inline`（行内紧凑间距） | 页面垂直间距、卡片内部留白与按钮间隔统一取自对应层级 |
| `MaiShape` | `card`、`field`、`dialog`、`sheet`、`pill` 等圆角形状 | 由深度令牌派生，原版为连续圆角、千禧为方角，页面无需手写圆角值 |
| `MaiTypography` | `display`、`title`、`subtitle`、`body`、`input`、`caption`、`label`、`number`、`numeric`、`code` | 通过 `MaiText(role = MaiTextRole.…)` 使用，避免直接拼装 `TextStyle` |
| `MaiMotion` | `short`、`medium`、`long` 三档时长及对应曲线 | 控件状态切换用 `short`，展开收起与面板过渡用 `medium`，长程反馈用 `long` |
| `MaiSize` | `touchTarget`（`48.dp`）及标准控件高度常量 | 交互尺寸不随主题风格变化，确保双主题下操作手感一致 |

### 3.2 五种承载面与三层视觉密度

`MaiSurface(kind = MaiSurfaceKind.…)`（`core.designsystem.material`）是全应用统一的材质原语，在千禧主题下自动让厚度、内斜面、点阵或网格纹理参与布局，在原版主题下呈现对应的平面描边与层级：

| 承载面 (`MaiSurfaceKind`) | 视觉隐喻 | 典型场景与封装组件 |
|---|---|---|
| `Shell` | 机壳底板 | 页面最底层背景；`MaiScaffold` 与 `MaiHomeTemplate` 已自带，页面无需重复绘制 |
| `Panel` | 凸起面板 | 卡片与浮层使用 `MaiSurfaceDock.Floating`（`MaiCard`、`MaiFoldCard`、`MaiDialog`）；贴边底栏、底部抽屉与侧边栏使用 `Bottom` / `Start` / `End` 停靠模式，取消底部悬空厚度并仅在内容接壤边绘制结构线 |
| `Screen` | 下沉屏幕 | 输入框、分段切换槽、参数指标条与代码预览（`MaiTextField`、`MaiSegmentedBar`、`MaiScreenMetricRow`、`MaiScreenSpecGrid`、`MaiCodePreviewBox`） |
| `Scope` | 深色示波屏 | 实时日志流、状态遥测仪表盘与终端输出块（`MaiScopePanel`、`MaiLogViewer`、`MaiCodePreviewBox(Scope)`） |
| `Keycap` | 物理键帽 | 主次按钮、导航条目与一级筛选键帽（`MaiButton`、`MaiFilterKeycap`、`MaiNavigationEntry`），按下时底座收起并伴随按压位移 |

页面视觉密度分为三层，避免平铺同级卡片造成层次混乱：

1. **第一层（模块与分区）**：在 `MaiScaffold` 机壳底面上放置 `MaiCard`、`MaiFoldCard` 或 `MaiModuleCard`，形成清晰的任务分组。
2. **第二层（下沉参数与次级摘要）**：在卡片内部使用 `MaiRecessedCard`、`MaiScreenMetricRow`、`MaiScreenSpecGrid` 或 `MaiInlineFeedbackStrip`，承接紧凑数据、嵌套子项与行内提示。
3. **第三层（原始代码与实时波形）**：使用 `MaiScopePanel`、`MaiLogViewer` 或 `MaiCodePreviewBox` 呈现高密度等宽日志、遥测读数与原始负载。

### 3.3 字体、状态指示与触控热区约定

1. **字体分工**：
   - `Departure Mono` 仅用于 `display` 与 `title` 的拉丁展示文字；中文一律回退至系统无衬线字体，确保小屏字形清晰可读。
   - 正文、按钮、标签与导航项统一使用系统无衬线字体。
   - 等宽数据按语境使用 `MaiTextRole.Number`（正文等宽数字）、`MaiTextRole.Numeric`（大号统计数字）与 `MaiTextRole.Code`（代码、日志与路径，基于 `JetBrains Mono Medium`）。
2. **状态与动效语法**：
   - 颜色之外必须搭配文字、图标或形状表达状态（`MaiStatus`、`MaiStatusPill`、`MaiTag`、`MaiStatusLed`、`MaiStatusDot`）。
   - 进行中或实时活动状态可用 `MaiStatusLed`、`MaiStatusDot(pulsing = true)`、`rememberMaiPulseAlpha`、`Modifier.maiHighlightBorder(...)` 或 `Modifier.maiOrbitHighlightBorder(...)` 表达，所有呼吸与扫光动效内置对系统减少动画设置的响应。
   - 跨页定位某张卡片或错误字段时，配合 `rememberTimedHighlight` 与 `MaiHighlightState` 触发短促高亮后自动消隐。
3. **触控热区规则**：
   - 标准独立按钮、复选框与列表行均需保证至少 `48.dp`（`MaiSize.touchTarget`）触摸目标。
   - 孤立的紧凑图标按钮（如右下角 44dp `MaiScrollToBottomButton` / `MaiScrollToTopButton`、代码查找栏折叠态入口键）在维持视觉尺寸不变的同时补齐 48dp 隐形触摸热区；外层不可套用 `.clip(...)` 截断热区。
   - 紧密排列的操作键组（如列表行尾纵向多枚小按钮、展开态代码查找栏相邻图标键、整张卡片已承接点击的 `MaiCheckbox(compactSize = true)`）保持自身紧凑热区，防止相邻热区互相重叠引发误触。

### 3.4 窗口断点与 Edge-to-Edge 边距配方

1. **窗口宽度分级（`core.ui.template.MaiWindowClass`）**：`Compact (< 600dp)`、`Medium (600dp..839dp)`、`Expanded (>= 840dp)`，经 `currentMaiWindowClass()` 读取。窄屏手机体验优先，宽屏按需展开双栏或右侧面板。
2. **标准 `WindowInsets` 配方**：
   - `MaiScaffold` 下发的 `PaddingValues` 在内容区消费一次；滚动列表把底部安全区放入 `LazyColumn` 的 `contentPadding`，让最后一项停在系统手势条上方且滚动时内容自然穿过手势条。
   - 停靠在底部的固定操作栏调用 `Modifier.navigationBarsPadding()`；需要随软键盘上抬的输入栏调用 `Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))`，避免两者重复叠加。
   - 停靠在右侧的宽屏侧面板若外层已应用 `.imePadding()`，内层安全区仅消费 `WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom)`。

## 4. Core 层积木索引（按开发意图查阅）

以下包路径均省略公共前缀 `io.github.chinokou.maipanel.`。

### 4.1 页面骨架与结构容器

| 需求意图 | 推荐组件 | 所属包路径 | 关键说明 |
|---|---|---|---|
| 通用页面壳层与顶栏 | `MaiScaffold`、`MaiTopBar` | `core.designsystem.component` | `MaiScaffold` 内置机壳底面、安全区与 `bottomBar` 槽；`MaiTopBar` 提供 `onBack`（顶层页传 `null` 隐藏返回键）与 `actions` 槽 |
| 首页惰性网格与刷新 | `MaiHomeTemplate` | `core.ui.home` | 首页专用单列/双列瀑布流与下拉刷新宿主，配合 `HomeCard` multibinding 使用 |
| 实时流基础壳层 | `MaiMonitorTemplate` | `core.ui.template` | 提供顶栏、可选筛选条与单一内容槽，适合聊天侧栏、聊天观察与实时监控页按需扩展内部布局 |
| 日志类全屏监控页 | `MaiLogMonitorScaffold` | `core.ui.log` | 封装 `MaiLogViewer` 示波屏、被动暂停跟底（满容量末尾条目变化仍正常贴底）、回底浮钮、向上加载历史锚点保持与详情浮层/宽屏双栏 |
| 表单编辑正文区 | `MaiEditorContent`、`MaiEditorTemplate` | `core.ui.template` | `MaiEditorContent` 仅负责表单与差异主体，由页面自行组织顶栏与导航；`MaiEditorTemplate` 包含完整编辑页顶栏与底栏 |
| 对象详情页骨架 | `MaiDetailTemplate` | `core.ui.template` | 头部摘要、分组内容与固定主操作区的详情页结构 |
| 顶栏下可折叠工具抽屉 | `MaiUtilityDrawer` | `core.ui.chrome` | 平滑展开收起搜索栏、快捷操作与次级筛选标签，底部带分隔线；语义标记经 `contentModifier` 挂在展开内容上 |
| 页面内左侧滑动抽屉 | `MaiSideDrawer` | `core.ui.drawer` | 左侧手势滑出式目录抽屉，配合 `BackHandler` 优先关闭抽屉 |

### 4.2 卡片、分区与数据展示

| 需求意图 | 推荐组件 | 所属包路径 | 关键说明 |
|---|---|---|---|
| 标准分组卡片 | `MaiCard` | `core.designsystem.component` | 支持标题、副标题、图标、左侧识别色带、右侧扩展槽与底部扩展槽 |
| 可折叠卡片 | `MaiFoldCard`、`MaiExpandablePanel` | `core.designsystem.component` | `MaiFoldCard` 支持图标徽章、标题徽标、副标题、右侧操作槽与 `compact` 紧凑模式，适用于任务、提供商、组合配置块与设置组 |
| 卡片内二级下沉区 | `MaiRecessedCard` | `core.designsystem.component` | 用于嵌套子项、预览块与卡片内紧凑操作区，避免卡片套卡片的双层厚度 |
| 模块概览入口卡 | `MaiModuleCard` | `core.designsystem.component` | 适用于首页/总览页中带图标、摘要与跳转箭头的导航入口卡 |
| 下沉屏幕多列指标条 | `MaiScreenMetricRow`、`MaiScreenMetric` | `core.designsystem.component` | 以 `Screen` 承载面排布 2–4 列计数/指标，支持按列配置 `weight`、`onClick` 轻触跳转与底部 `footer` 进度条 |
| 下沉屏幕双列规格网格 | `MaiScreenSpecGrid`、`MaiScreenSpecItem` | `core.designsystem.component` | 左侧标签与右侧等宽数值（`MaiTextRole.Number`），适用于设备、模型与推理详情规格表 |
| 深色示波屏仪表块 | `MaiScopePanel`、`MaiScopeMetricRow` | `core.designsystem.component` | 用于实时运行统计、系统健康遥测与关键能力概览 |
| 只读代码与原始文本块 | `MaiCodePreviewBox` | `core.designsystem.component` | 统一 `Screen` / `Scope` 材质、等宽排版、可选最大高度纵向滚动、横向滚动与文本选择复制 |
| 高密度摘要与键值行 | `MaiSummaryRow`、`MaiCompactStatusGrid`、`MaiCompactMetricStrip`、`MaiKeyValueRow`、`MaiListRow` | `core.designsystem.component` | `MaiListRow` 不自绘分隔线，统一由外层容器经 `MaiDivider` 控制；区块大分界使用 `MaiDivider(engraved = true)` |
| 页面级与行内提示条 | `MaiBanner`、`MaiInlineFeedbackStrip` | `core.designsystem.component` | `MaiBanner` 用于页面顶部全局提醒；`MaiInlineFeedbackStrip` 用于卡片或表单内联紧凑反馈（支持外框高亮、状态灯与右侧快捷操作） |

### 4.3 按钮、胶囊、标签与指示器

| 需求意图 | 推荐组件 | 所属包路径 | 关键说明 |
|---|---|---|---|
| 主次与危险按钮 | `MaiButton` | `core.designsystem.component` | 样式支持 `Primary`、`Secondary`、`Text`、`Danger`；尺寸支持 `Small(32dp)`、`Medium(36dp)`、`Large(46dp)` |
| 顶栏与工具图标键 | `MaiIconButton`、`MaiRefreshIconButton` | `core.designsystem.component` | 顶栏筛选与搜索激活态统一通过 `tint = MaiColor.accent` 表达，不加红点；`showBadgeDot` 仅用于未读通知等强提醒入口；`MaiRefreshIconButton` 统一加载态匀速旋转 |
| 紧凑辅助图标键 | `MaiCompactActionButton`、`MaiInlineIconButton` | `core.designsystem.component` | `MaiCompactActionButton` 用于密集排布的列表行尾动作组；`MaiInlineIconButton` 仅用于无外层裁剪且不紧邻其他按钮的孤立紧凑图标 |
| 列表回底/回顶浮钮 | `MaiScrollToBottomButton`、`MaiScrollToTopButton` | `core.designsystem.component` | 保持 44dp 紧凑视觉外观并内建 48dp 隐形热区，配合 `rememberScrollToBottomMetrics` 按距离渐显 |
| 顶栏双段状态胶囊 | `MaiSplitStatusCapsule` | `core.designsystem.component` | 左段状态/计数（可选 `MaiStatusLed`，超长自动省略不挤出右图标），中间竖线分隔，右段图标（可选旋转），支持整体或左右分段全高点击 |
| 强语义状态胶囊 | `MaiStatusPill`、`MaiBadge`、`MaiIconBadge` | `core.designsystem.component` | 用于连接态、运行态与模块角标 |
| 轻量属性标签 | `MaiTag`、`MaiKeyValueTag` | `core.designsystem.component` | 适合卡片摘要行密集排布多个分类或规格标签，支持 `Neutral`/`Muted`/`Accent`/`Status`/`Domain` |
| 状态指示点与刻度条 | `MaiStatusDot`、`MaiStatusLed`、`MaiMeter` | `core.designsystem.component` | `MaiStatusDot` 支持 `pulsing` 脉冲；`MaiMeter` 用于比例与开关启用进度条 |

### 4.4 输入、开关、选择与筛选控件

| 需求意图 | 推荐组件 | 所属包路径 | 关键说明 |
|---|---|---|---|
| 文本、数字与密钥输入 | `MaiTextField`、`MaiNumberField`、`MaiSecretField`、`MaiInlineSearchField` | `core.designsystem.component` | `MaiTextField` 与 `MaiNumberField` 同时提供受控与 `TextFieldState` 重载；`MaiInlineSearchField` 适用于工具抽屉内的紧凑单行搜索 |
| 复选框（多选/半选） | `MaiCheckbox` | `core.designsystem.component` | 纯方框重载支持 `compactSize` 与 `indeterminate` 半选态：列表卡片内多选行必须使用 `compactSize = true` 并居中排布于首行，避免带标题默认高度重载撑高卡片；带文字重载仅用于独立表单选项行 |
| 开关与滑块 | `MaiSwitch`、`MaiSettingSwitch`、`MaiInlineSwitch`、`MaiSlider` | `core.designsystem.component` | 设置行优先使用 `MaiSettingSwitch`（标题 + 说明 + 长按扩展）；工具条紧凑开关用 `MaiInlineSwitch` |
| 2–4 项互斥分段切换 | `MaiSegmentedBar` | `core.designsystem.component` | 采用「凹槽滑轨 + 连续滑动键帽」造型，与下沉网格显示屏清晰区分；支持 `compact = true` 嵌入卡片顶部切换图表或视图 |
| 卡片式单选与行内展开选单 | `MaiChoiceCard`、`MaiChoiceGroup`、`MaiInlineSelect` | `core.designsystem.component` | 排序方式、列数排版、导出范围与长列表选择优先使用带动画的 `MaiInlineSelect`、`MaiFoldCard` 或 `MaiChoiceGroup`，避免平铺大面积标签流或频繁弹出浮动下拉框 |
| 工具栏溢出菜单 | `MaiDropdownMenu` | `core.designsystem.component` | 仅用于顶栏或工具栏右侧「更多」动作列表，不作为表单字段选择器使用 |
| 一级主视角筛选条 | `MaiFilterBar`、`MaiFilterKeycap` | `core.designsystem.component` | 立体键帽视觉重量较高，适合页面一级分组或主视角切换 |
| 次级轻量筛选胶囊 | `MaiFilterChip` | `core.designsystem.component` | 扁平胶囊样式，选中态采用强调底色与 `OnAccent` 文字，支持独立清除区；仅用于同一维度内的轻量条件切换，禁止代替折叠选择器或将不同维度条件混排成一行 |

### 4.5 浮层、二级页与确认边界

当一个任务需要离开当前主视图时，按内容复杂度、键盘输入需求与导航返回预期从下表选取载体：

| 载体 | 适用场景 | 典型样例 | 关键注意事项 |
|---|---|---|---|
| `MaiPageHost` 全屏二级页 | 字段较多的复杂表单、独立子工作台、需要清晰层级钻取的多步操作 | 提供商/模型分页编辑页、聊天流设置页、推理详情与重放工作台 | 应用内状态机驱动，配合 `BackHandler` 与 `NavigationLeaveEffect`，不向 `core:navigation` 新增独立路由文件；沉浸编辑页可调用 `ShellBottomBarEffect(hidden = true)` 隐藏外壳底栏 |
| `MaiEditorSheet` 自适应面板 | 筛选排版面板、只读详情抽屉、单项参数调整、辅助工具多页签面板 | 日志筛选与排版、任务分配详情、聊天观察统计/上下文/子代理面板、联网服务编辑 | 窄屏可拖拽底部抽屉，宽屏右侧滑入。**筛选与只读查看类面板**不传 `confirmLabel` / `onConfirm`，选项修改后立即生效，右上角按需用 `headerActions` 放「重置」，下滑或点空白即关闭；**写入提交类表单面板**才展示确认操作，配合 `dirty = true` 离场守卫与 `dismissOnConfirm = false` 校验控流 |
| `MaiDialog` / `MaiDialogContent` 居中弹窗 | 短小信息确认、快速新建向导、单次状态诊断展示、需要可见进度与取消控制的异步导出 | 新建连接弹窗、EasyTier 网络诊断弹窗、配置版本快照管理、模型测试详情、JSON 导出进度 | 避免在居中弹窗里堆叠超过一屏的复杂表单；需滚动正文时在 `body` 内显式加 `verticalScroll`；异步导出类弹窗在请求期间保留可见进度与取消操作，不在点击后立即消失 |
| `MaiInfoDialog` | 纯只读字段说明、帮助文档、规则优先级说明 | 长按表单字段标题查看说明 | 统一标题、说明正文与单个关闭按钮 |
| `MaiConfirmPanel` / `rememberRiskConfirmation` | 写操作风险确认（对应 `docs/ARCHITECTURE.md` §11.7 四级风险） | 删除实例、覆盖配置、清空数据、重启服务 | 风险等级由领域层声明，破坏性操作自动要求输入确认文字 |
| `MaiFieldDiffDialog` | 提交前配置基线变更核对与冲突确认 | 麦麦设置基线变化确认、TOML 保存差异核对 | 基于 `MaiDialogContent` + `MaiFieldDiff` 统一展示基线、当前草稿与服务端新值，密码字段自动脱敏为「已修改」 |

### 4.6 复合业务积木（`:core:ui` / `:core:form` / `:core:navigation`）

| 能力领域 | 核心组件与入口 | 所属包路径 | 适用说明 |
|---|---|---|---|
| 状态容器与定位高亮 | `MaiStateContainer`、`MaiSubmitFeedback`、`rememberTimedHighlight` | `core.ui.state` | `ApiError` 到文案与恢复动作的映射统一由 `MaiStateContainer` 与 `MaiSubmitFeedback` 承担；`rememberTimedHighlight` 支持在定时消隐前先执行滚动定位 |
| 列表分页、左滑与排序 | `MaiPaginationBar`、`rememberScrollToBottomMetrics`、`MaiSwipeRevealCard`、`MaiReorderableColumn`、`MaiReorderableLazyColumn` | `core.ui.list`、`core.ui.reorder` | `MaiSwipeRevealCard` 透传 `canTriggerAction` 防止微滑误触，仅放删除等单一高频快捷动作，不重复塞入点击卡片即可进入的编辑操作；拖拽排序必须提供右侧手柄与无障碍上移/下移动作 |
| 编辑器与代码检索 | `MaiCodeEditor`、`MaiCodeSearchToolbar`、`MaiJsonView`、`MaiMarkdown`、`MaiSandboxedHtmlView` | `core.ui.editor`、`core.ui.json`、`core.ui.markdown`、`core.ui.webhost` | `MaiCodeSearchToolbar` 封装查找、替换、匹配计数与安全正则替换；卡片内嵌入 Markdown 数据正文时使用 `MaiMarkdown(framed = true, title = ...)` 包裹在独立下沉文档容器中 |
| 配置保存与滚动标题 | `ConfigSaveCapsule`、`ConfigSectionHubHeaderContent`、`rememberHubScrollProgress` | `core.ui.editor` | `ConfigSaveCapsule` 按「失败 > 提交中 > 未保存 > 已保存（2.2s 自动回归已同步）> 已同步」呈现状态，支持长按扩展（如配置版本管理） |
| 日志排版与详情块 | `MaiLogViewer`、`MaiLogTypographySettingsCard`、`MaiLogDetailBlock` | `core.ui.log` | 供日志监控页共享字号、行距、折行配置（支持内凹滑块与左侧色带）与统一详情元数据 + 示波屏正文块 |
| 时间线与嵌套过程卡 | `MaiTimelineRailBlock`、`MaiDisclosureChip`、`rememberBulkExpandState`、`MaiExpandableText`、`MaiOverflowFlowRow` | `core.ui.timeline` | 适用于聊天思考过程、工具调用追踪、推理上下文步骤与记忆时间线 |
| 图表、关系图与时间筛选 | `MaiTimeSeriesChart`、`MaiRankedBarChart`、`MaiGraphCanvas`、`MaiGraphLayoutEngine`、`MaiTimeRangeField` | `core.ui.chart`、`core.ui.graph`、`core.ui.time` | 图表与关系图底层均封装在 `:core:ui` 内；`MaiGraphCanvas` 提供圆角文字胶囊节点、屏幕空间防重叠绘制、一跳高亮与贴底缩放居中控制栏 |
| 媒体、对话与扫码 | `MaiMessageBubble`、`MaiReplyQuoteBlock`、`MaiMediaThumbnail`、`MaiAvatarImage`、`MaiImageLightboxDialog`、`MaiImageGalleryLightbox`、`MaiImageLoader`、`MediaPicker`、`MaiVoicePlayer`、`MaiQrScannerOverlay` | `core.ui.conversation`、`core.ui.media`、`core.ui.scanner` | 媒体统一经 `MediaSource` 加载；`MaiImageGalleryLightbox` 支持左右滑页、双指/双击缩放、下拉关闭、动图播放与无损保存到系统相册；长列表动图页经 `MaiImageLoader.configureVolatileBytesCache` / `clearVolatileBytesCache` 管理页面作用域原图缓存；大文件读写使用 `MediaPicker.pickFileToTempFile` 与 `saveFileToDocument` |
| 后台缺口与格式化 | `BackgroundGapCard`、`BackgroundReadinessChecklist`、`rememberSensitiveClipboard`、`MaiFormatters` | `core.ui.platform`、`core.ui.secure`、`core.ui.format` | `MaiFormatters` 统一字节容量、紧凑大数、毫秒耗时、Token 速率、短模型名与缓存命中状态映射 |
| 动态表单 | `MaiForm`、`FormFieldEditor`、`FormEditorContext`、`MaiExpandableField`、`MaiExpandableSelect`、`MaiStringListEditor`、`MaiFieldDiffDialog` | `core.form.ui` | 面向服务端 schema 驱动的配置页，支持按字段路径注册专用编辑器与自定义上下文 |
| 导航注册与生命周期 | `panelApplication`、`AppDestination`、`AppLaunchKeys`、`ConsumeAppLaunchArgsEffect`、`MaiPageHost`、`NavigationLeaveEffect`、`AppBackgroundEffect`、`ShellBottomBarEffect` | `core.navigation`、`core.navigation.apps` | 应用在自身 DI 中注册 `panelApplication`，不在 `core:navigation` 新增单应用导航文件 |

### 4.7 宿主 `CompositionLocal` 与 Hilt Multibinding 速查

业务页面优先读取宿主统一注入的 `CompositionLocal`，避免自行重复创建平台宿主实例：

| 入口符号 | 所属包路径 | 用途 |
|---|---|---|
| `LocalMaiNavigator` | `core.navigation` | 获取导航器发起跨模块跳转与返回 |
| `LocalAppLaunchArgs` / `ConsumeAppLaunchArgsEffect` | `core.navigation.apps` | 读取并一次性消费跨应用跳转或通知透传参数 |
| `LocalNotificationTargetHandler` | `core.navigation.apps` | 经外壳统一路由通知目标（含跨实例切换确认） |
| `LocalGlobalSearch` | `core.ui.home` | 调起外壳全局搜索覆盖层 |
| `LocalLinkOpener` | `core.ui.link` | 使用系统浏览器安全打开外部链接（宿主在 `MaiPanelApp` 注入） |
| `LocalTextDocumentExporter` | `core.ui.export` | 调起系统文档保存器导出纯文本文件（宿主在 `MaiPanelApp` 注入） |
| `LocalMediaPicker` / `LocalMaiImageLoader` | `core.ui.media` | 选取本机图片/文件与按会话加载鉴权图片 |
| `LocalQrScannerHost` | `core.ui.scanner` | 调起原生相机二维码扫描 |
| `LocalSandboxedHtmlRenderer` | `core.ui.webhost` | 在受限 WebView 沙箱内渲染自定义 HTML 快照 |
| `LocalBackgroundKeepAliveController` | `core.ui.platform` | 查询与引导系统后台保活就绪项 |
| `LocalBottomSheetAppearance` / `LocalSidePanelAppearance` | `core.navigation` | 由外壳注入的双主题浮层材质与拖动条外观 |

平台底座扩展统一经 Hilt `@IntoSet` 注册：`PanelApplication`、`HomeCard`、`StorageDomainHandler` + `StorageDomainUiSpec`、`NotificationChannelUiSpec`、`BackgroundSubscriptionUiSpec`、`GlobalSearchSource`、`SessionBackgroundCollector`。

## 5. 成熟页面原型、未来业务适配与状态约定

### 5.1 五种常用页面组合范式

1. **配置与资产管理工作台**（参考 `feature:apps:bot-settings`、`feature:apps:model-manager`）：
   - 顶栏右侧放置 `ConfigSaveCapsule` + `MaiRefreshIconButton`；全量编辑驻留 ViewModel 内存草稿，经 `NavigationLeaveEffect` 与 `AppBackgroundEffect` 守护离开与切后台。
   - 一级页面先呈现核心概览（`MaiScopePanel` / `MaiScreenMetricRow` / `MaiModuleCard`）与高频折叠分组；重表单通过 `MaiPageHost` 切入全屏二级页，轻量参数查看或选择走 `MaiEditorSheet`。
2. **实时流监控页**（参考 `feature:apps:logs`、`feature:panel:settings` 面板日志）：
   - 直接组合 `MaiLogMonitorScaffold`，顶栏放 `MaiSplitStatusCapsule`（连接/条数状态 + 重连）+ 筛选钮 + 更多工具钮。
   - 搜索与清屏/回放工具放入 `MaiUtilityDrawer`，级别、模块与排版设置放入 `MaiEditorSheet`（修改后立即生效，无底部确认按钮），后台断档在列表顶部以 `BackgroundGapCard` 提示并支持一键补拉。
3. **分级钻取检查器与互动流**（参考 `feature:apps:reasoning`、`feature:apps:chat`）：
   - 在单入口内使用 `MaiPageHost` 维护多级页面状态机；列表页结合右上角搜索/筛选按钮、`MaiUtilityDrawer`、`MaiInlineSearchField`、`MaiEditorSheet` 与底部 `MaiPaginationBar`。
   - 嵌套推理或思考过程采用 `MaiTimelineRailBlock` + `MaiDisclosureChip` + `rememberBulkExpandState` 默认折叠，按需逐层展开。
4. **即时生效设置与条目管理**（参考 `feature:panel:settings`、`feature:panel:home`）：
   - `MaiScaffold` 内按功能分组放置 `MaiCard`，内部选用 `MaiSegmentedBar`、`MaiChoiceGroup`、`MaiInlineSelect`、`MaiSettingSwitch` 与 `MaiListRow` + `MaiDivider`。
5. **多工作台应用的概览目录页与多级钻取**（参考 `feature:apps:learning`、`feature:apps:memory`）：
   - 当单一应用下包含多个独立子工作台（或子能力间关联紧密）时，一级页面以 `MaiSegmentedBar` 分域概览或统一概览目录页呈现：顶部放高频核心指标与入口，下方按「浏览 / 导入 / 维护」语义归组排布等高入口卡片，避免把全部功能列表与筛选条直接堆满首屏。
   - 点击入口后经 `MaiPageHost` 进入三级列表/概览页（顶栏右上角统一放置搜索与筛选图标按钮，列表支持顶部多选与底部分页）与四级详情/编辑/成员页。

### 5.2 标杆源码对照与施工反面清单

编写新页面前，按交互场景先实际阅读对应标杆页面的源码实现，沿用一致的视觉密度与交互手感：

| 高频交互场景 | 标杆参照文件 | 关键复用要点 |
|---|---|---|
| 顶栏搜索抽屉、筛选弹窗与激活态着色 | `feature/apps/logs/.../ui/LogsScreen.kt`、`LogsSheets.kt` | 筛选生效仅将筛选图标着色为 `MaiColor.accent`，不加红点、不插摘要横条；筛选面板修改即生效，无底部确认栏 |
| 列表顶部多选操作栏与行内紧凑复选框 | `feature/apps/model-manager/.../ui/ModelLibraryView.kt`、`TaskAssignmentView.kt` | 多选栏置于列表正上方（左侧三态全选与计数，右侧批量动作与退出）；列表行使用 `MaiCheckbox(compactSize = true)` |
| 聊天流默认折叠筛选与高密度上下文卡片 | `feature/apps/reasoning/.../ui/records/ReasoningFilesPane.kt`、`ReasoningReplayScreen.kt` | 长列表维度默认折叠，卡片信息紧凑分层、避免冗余前缀字样撑大纵向高度 |
| 新建向导入口与独立全屏表单页 | `feature/panel/connection/.../ui/login/LoginScreen.kt`、`feature/apps/model-manager/.../ui/ModelConfigScreen.kt` | 新建操作由顶栏或列表操作入口触发弹窗或全屏二级页，不做成与浏览列表并列的顶栏标签页 |
| 异步检测与测试连接进行中反馈 | `feature/apps/model-manager/.../ui/ModelOverviewView.kt`、`ModelLibraryView.kt` | 测试与自检进行中提供明确的旋转或脉冲状态反馈，完成后短促展示结果 |

以下模式在施工中明确禁止：

1. **禁止给筛选与只读查看类 `MaiEditorSheet` 附加「应用 / 关闭」按钮**：纯本地筛选与展示选项改动后立即生效，下拉或点击空白区域即关闭；仅在存在写入提交动作时提供确认按钮。
2. **禁止在筛选生效后插入顶部摘要横条或强加 `showBadgeDot` 红点**：激活状态统一经顶栏筛选/搜索图标强调色表达，列表顶部区域留给多选栏与核心内容。
3. **禁止将批量多选操作栏放在页面底部顶替 `MaiPaginationBar`**：多选栏统一展开在列表正上方，底部翻页栏保持原位，方便跨页续选。
4. **禁止在多选列表卡片中使用带标题默认高度的 `MaiCheckbox`**：统一使用纯方框重载并传入 `compactSize = true`，防止每个条目被撑出大片空白。
5. **禁止用平铺 `FlowRow` + `MaiFilterChip` 代替折叠展开选择器**：排序、列数排版、导出范围与长列表枚举统一使用 `MaiInlineSelect` 或 `MaiFoldCard`；禁止把两个不同维度的条件混排在同一组标签行内。
6. **禁止绕开已有公共组件手写无动画私有控件**：折叠面板、枚举选择、底栏抽屉、日志排版与分页条统一复用 `core` 层组件。
7. **禁止满屏贴默认状态徽标或透出原始 API 格式**：浏览列表中不给绝大多数正常条目贴「AI 通过」「未精选」灰蓝大框；禁止直接渲染 RFC 时间戳、`1024d`、内部枚举英文键；外部 Markdown 数据正文必须使用 `MaiMarkdown(framed = true)` 与外层卡片区隔。
8. **禁止重复入口与缺少反馈的耗时按钮**：同一说明/指南在流程内只保留唯一合理入口，不在页内重复放置与顶栏刷新等价的按钮，自检/测试/导出类耗时动作必须具备可见进行中状态。

### 5.3 未来扩展应用的移动端适配指引

后续接入插件市场、语料审核、记忆图谱、文件传输、远程电脑等新领域时，可按具体任务形态组合以下模式：

1. **批量多选与顶部操作栏**：列表进入多选模式后，在列表正上方平滑展开顶部多选操作栏（左侧 `MaiCheckbox(indeterminate = ...)` 全选与已选计数，右侧批量动作与退出），行首展示 `MaiCheckbox(compactSize = true)`，底部 `MaiPaginationBar` 保持在原位。
2. **异步长任务与运行时未就绪态**：服务端返回“初始化中/运行中”状态时，在页面主区域展示带进度或状态的提示卡并随页面生命周期轮询或订阅实时域，不将其归类为网络错误。
3. **两阶段破坏性操作**：涉及批量删除、配置覆盖或数据迁移时，先请求影响预览并展示清晰摘要（数量与后果），再经 `rememberRiskConfirmation` 确认执行；服务端支持回收站或恢复时顺带提供快捷恢复入口。
4. **宽表在手机窄屏的降级呈现**：桌面端多列数据表在手机端转为“顶部主摘要行 + 下沉 `MaiScreenMetricRow` / `MaiScreenSpecGrid` 或折叠详情”卡片，不强行横向挤压多列文字。
5. **专属视口独立设计**：图谱画布、卡片式审核流、远程桌面画面与沙箱扩展网页围绕自身核心交互单独设计视口与手势，仅复用 MaiPanel 令牌、顶栏与状态反馈组件，不强行套用通用列表壳层。

### 5.4 状态流与壳层接入约定

1. **四层分离**：`XxxRoute` 负责获取 `hiltViewModel()`、收集 `StateFlow<UiState>` 并处理副作用；`XxxScreen` 保持无状态（仅接收 `UiState` 与回调），确保可直接独立预览。`UiState` 中不得出现 contract DTO、`Secret` 与网络类型。
2. **一次性启动参数消费**：跨应用跳转或点击通知带入 `AppDestination(appId, args)` 时，在 `Route` 中调用 `ConsumeAppLaunchArgsEffect(appId = ...)` 处理参数并自动清理，避免配置变更或切回页面后重复触发。
3. **限时自动清理与竞态防护**：
   - 需要定时自动消隐的瞬态结果（例如 5 秒错误提示、15 秒测试结果），在 ViewModel 内先取消旧定时器并启动新的延迟清除协程，再发布终态，确保状态更新后定时器必然就位。
   - 会被快速筛选或切换条件中断的异步列表加载，在 ViewModel 中维护递增代次号（如 `AtomicLong`），请求返回时仅当仍为最新代次才写入状态。
4. **统一接入平台底座**：本机存储记录、通知渠道、后台持续事件订阅、首页小组件与全局搜索均通过 Hilt multibinding 注册，应用内不重复建设存储管理或通知开关页面。

## 6. 何时以及如何向 Core 层抽象新组件

### 6.1 判断时机

1. **首次施工留在模块内**：在第一个应用实现新交互时，组件先放在模块私有的 `ui/components/` 包中，随真实数据与设备手感持续打磨，不急于下沉。
2. **满足以下任一条件时提炼至 `core`**：
   - 第二个独立 `feature` 模块出现相同的视觉结构或交互逻辑。
   - 同一模块内部重复出现三处以上、且明显属于跨应用通用能力的基础控件、格式化函数或状态辅助原语。
3. **选择正确归属模块**：
   - 仅依赖令牌、材质与图标的无业务原子组件 → `:core:designsystem`。
   - 组合多个基础控件、包含滚动/拖拽/手势/格式化/第三方 UI 封装的复合积木 → `:core:ui`。
   - 强绑定动态表单模型与 schema 的控件 → `:core:form`。
   - 跨模块路由协议与导航生命周期钩子 → `:core:navigation`。

### 6.2 晋升 Core 层检查清单

1. **双主题零分支**：颜色、间距、圆角、线宽、动效与材质全部读取 `Mai*` 令牌与 `MaiSurface`；除 `core:designsystem/theme` 外不引用 `MaterialTheme`，不以主题风格枚举写条件分支。
2. **类型与 API 规范**：满足 Kotlin explicit API（全部公开声明显式写出可见性与返回类型）；不使用 `!!`、不使用 `Any`、未参数化容器与宽 `Exception`。
3. **无障碍与双语**：提供 `Role`、`contentDescription`（不向 `stateDescription` 复制同一文本导致重复朗读）；独立可点控件满足 48dp 最小触摸目标（孤立紧凑图标补齐隐形热区，密集按钮组保持紧凑尺寸）；新增固定文案同步写入 `values/strings.xml` 与 `values-en/strings.xml`。
4. **预览与纯 JVM 测试**：为新增组件添加 `@MaiPreviews` + `MaiPreviewSurface` 预览样本，覆盖原版与千禧双主题；对所有纯状态计算、过滤、格式化与索引逻辑编写纯 JVM 单元测试并通过四步质量门。
