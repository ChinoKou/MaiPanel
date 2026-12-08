# 新增 feature 模块

本文件是新增 feature 模块的施工模板。模块划分、依赖方向与能力归宿以 `docs/ARCHITECTURE.md` 为准：feature 模块在该能力区域的第一个页面施工时创建（§14），区域与服务端领域的对应见 §7.1，主要页面见 §10.2。移动端界面设计参考、`core` 组件选用索引与按需抽象方法见 `docs/construction/ui-design-guide.md`。

## 1. 目录

可从“全部应用”打开的独立应用使用 `:feature:apps:<name>`，目录为 `feature/apps/<name>/`。页面、业务数据、资源和测试都随应用维护。使用 `maipanel.android.feature` 约定插件，由 `:app` 显式依赖；应用之间不建立 Gradle 依赖。通用交互可以在同一次开发中扩展 `core:ui` 或 `core:designsystem`。

以 `feature/apps/memory` 为例，包名为 `io.github.chinokou.maipanel.feature.apps.memory`：

- `feature/apps/memory/build.gradle.kts`
- `feature/apps/memory/src/main/kotlin/io/github/chinokou/maipanel/feature/apps/memory/`
  - `data/`：需要按应用自有模型落盘的仓库、配置模型与 `StorageDomainHandler` 实现（在 `core:data` 的 `MaiPanelDatabase` 新增对应表及 Schema 迁移，并使用 `PreferencesStore` 强类型模块配置）
  - `domain/`：Repository 与领域模型
  - `ui/<页面>/`：每个页面一个子包，含 `XxxRoute.kt`、`XxxScreen.kt`、`XxxViewModel.kt`、`XxxUiState.kt` 与页面私有组件
  - `di/MemoryModule.kt`：Hilt 模块，提供 `PanelApplication`、按需提供本机存储域元数据 `StorageDomainUiSpec`、通知渠道元数据 `NotificationChannelUiSpec`，以及首页卡片 `HomeCard` 和搜索入口 `GlobalSearchSource`
- `feature/apps/memory/src/main/res/values/strings.xml`：中文文案
- `feature/apps/memory/src/main/res/values-en/strings.xml`：英文文案
- `feature/apps/memory/src/test/kotlin/io/github/chinokou/maipanel/feature/apps/memory/`：Repository、ViewModel 与界面测试

## 2. 构建接线

`settings.gradle.kts`：

```kotlin
include(":feature:apps:memory")
```

`feature/apps/memory/build.gradle.kts`：

```kotlin
plugins {
    id("maipanel.android.feature")
}

dependencies {
    // 只声明本模块特有的依赖；allowlist 之外的依赖不会由约定插件提供。
}
```

约定插件 `maipanel.android.feature` 提供 Android 库、Compose、依赖注入、namespace 与 §5.2 允许的 core 依赖。模块脚本只追加本模块特有的依赖，版本来自版本目录。`:app` 的依赖中加入 `project(":feature:apps:memory")`。

## 3. 导航与注册

导航目的地在 `MaiNavDisplay` 中自动使用应用转场策略。页内多页面与二级子页切换使用 `MaiPageHost`，通过稳定的状态键值与 `BackHandler` 表达进入、返回或替换，不向 `core:navigation` 新增单应用导航文件。

独立应用只需在自身 Hilt Module 中调用 `panelApplication(...)` 声明应用标识、标题、图标、关键词、默认排序（`defaultOrder`）、底栏默认挂载（`defaultNavPinned`）与可选关联存储域（`storageDomainId`），宿主自动按统一 `AppDestination(id)` 完成路由分发，并在模块缺席时回退兜底不可用提示页：

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object MemoryModule {
    @Provides
    @IntoSet
    fun application(): PanelApplication =
        panelApplication(
            id = "memory",
            group = AreaGroup.Data,
            title = R.string.memory_area_title,
            shortTitle = R.string.memory_area_short_title,
            icon = MaiIcons.Domain.memory,
            keywords = R.array.memory_area_keywords,
            defaultOrder = 10,
            defaultHomeVisible = true,
            defaultNavPinned = false,
            storageDomainId = "memory",
        ) { onBack ->
            val navigator: MaiNavigator = LocalMaiNavigator.current
            MemoryRoute(onBack = onBack, onNavigate = navigator::navigate)
        }
}
```

若本应用仅需跳转到全局设置、通知设置或统一存储管理中的本模块存储域，直接经 `core.navigation.settings` 下的目标页（如 `LocalStorage(profileId = ..., domainId = "memory", query = ...)` 或 `NotificationSettings`）导航即可，无需在本地另建存储设置界面。

当应用被固定到导航栏成为顶层根页面时，传给内容槽的 `onBack` 为 `null`（隐藏根级返回按钮）；未固定打开时传入返回首页/目录的回调。需要接收跨应用跳转或通知携带的一次性参数时，在 Route 中使用 `ConsumeAppLaunchArgsEffect(appId)` 消费并自动清理参数。需要阻止用户带着未保存草稿切走或返回时，在 Route 或页面中使用 `NavigationLeaveEffect(enabled, onRequestLeave)` 统一拦截全部离开操作。

`ModuleDescriptor.id` 是保存首页与导航排列的稳定标识。`title`、`shortTitle` 和关键词需要中英文资源。`defaultHomeVisible` 表达首页初始可见性。所有注册应用都进入目录与搜索。固定到导航栏使其作为常驻顶层入口显示在底栏和侧栏；任意入口触发的离场行为都统一经由 `NavigationLeaveEffect` 确认。

若本应用需要向本机落盘持久化记录、提供可调节通知渠道或注册额外全局搜索入口，在同一 Hilt Module 通过 multibinding 注册以下核心能力描述，宿主会自动识别接入：

1. 本机存储域：在 `core:data` 新增业务表与对应 Schema 迁移，实现并注册 `@IntoSet StorageDomainHandler` 与 `StorageDomainUiSpec`。
2. 通知渠道：使用自有稳定 `channelId` 派发 `RealtimeAlert`，并注册 `@IntoSet NotificationChannelUiSpec`。
3. 全局搜索：按需注册 `@IntoSet GlobalSearchSource`；常规应用已在注册 `PanelApplication` 时自动加入全局搜索。

提供给首页的卡片同样用 multibinding：`HomeCard` 的 `id` 是稳定标识，`defaultOrder` 决定默认顺序且不能重复，`defaultSpan` 是相对跨度，`HomeCardSpan.Full` 占当前整行、`HomeCardSpan.Half` 占半行；内容是 composable。卡片内容与其他页面一样只用设计令牌与 `Mai*` 组件：

```kotlin
@Provides
@IntoSet
fun summaryCard(): HomeCard = HomeCard(
    id = "memory-summary",
    title = R.string.memory_card_summary_title,
    defaultOrder = 10,
    defaultSpan = HomeCardSpan.Full,
) {
    MemorySummaryCardContent()
}
```

首页只负责排布、顺序与显示，小组件的加载、错误与空状态由提供方自己处理；小组件容器用 `core:ui` 的状态容器展示内容。应用的显示与顺序在首页"更多"格打开的"全部应用"页调整，小组件的顺序与显示在首页底部的"编辑小组件"面板调整，两者都由 `feature:panel:home` 提供。全局搜索由应用外壳持有，页面经 `core:ui` 的 `LocalGlobalSearch` 打开搜索覆盖层。feature 不直接读导航器。

## 4. 施工顺序

多个大型应用分轮独立施工，不在同一轮中并行铺开多套完整界面。单个应用按以下顺序推进：

1. **前置业务核对与信息架构确认**：
   - 确定应用唯一标识 `id`、所属分组与（如需持久化的）存储域 `domainId`；发出的 `RealtimeAlert` 填好 `channelId`、`sourceModuleId` 与 `profileId`。
   - 对照 MaiBot Core 前端与后端路由，将本领域端点区分为「用户直接操作」「联动辅助」「纯只读查询」三类：仅作联动配合的接口不自动升格为独立用户入口，纯只读接口归入概览或详情区并如实命名。
   - 核对 `core/testing/fixtures` 真实样本或测试实例响应，列出时间、维度、容量与状态枚举的可读格式化规则。
   - 先确定完整的页面层级树（一级概览或目录 → 二级工作台或列表 → 三级详情或编辑 → 四级子列表）、每个页面的顶栏按钮清单（至多 2 至 3 枚）、默认折叠项与单张卡片的信息行数，再进入编码。
2. 本区域用到的 contract 尚未施工时，在 `core:contract` 的领域包中写类型化声明（Api 方法带信封注解；WebSocket、NDJSON、传输与图片端点用 ARCHITECTURE §2 规定的声明）、DTO、多态与宽容 Parser 及端点路径助手，并在 `EndpointDispositions.kt` 把这些端点标为 `Typed`；feature 层只做领域映射与界面展示，不直接解析服务端原始协议格式。
3. 如需在应用内部持久化记录或保存自有配置，在 `core:data` 增加表结构与 `DatabaseMigration` 升级步骤，在应用内接入 `PreferencesStore` 强类型模块配置与 `StorageDomainHandler`。
4. 写 `domain/` 的 Repository：经 `core:session` 取得当前会话，调用 contract 声明，把 DTO 映射为领域模型，`ApiResult` 原样向上传递。
5. 写 ViewModel 与 UiState：只依赖 Repository，以 `StateFlow<UiState>` 发布状态；包含多个独立子域的大型应用按子域划分状态控制器或协作者类，避免单个 ViewModel 过度膨胀。
6. 参照 `docs/construction/ui-design-guide.md` 与 ARCHITECTURE §11.2 编写界面：动笔前先对照指南 §5.2 实际阅读对应标杆页面的源码实现，组合 `MaiScaffold`、轻量页面骨架与 `MaiPageHost` 二级页，复用 `core:designsystem`、`core:ui` 与 `core:form`，不绕开公共控件手写无动画私有变体；确认存在跨模块复用的界面能力再按需提炼进 ARCHITECTURE §11.5 指定的归属位置。
7. 通过 Hilt 注册 `PanelApplication`、按需注册 `HomeCard`、`StorageDomainHandler`/`StorageDomainUiSpec`、`NotificationChannelUiSpec` 与 `GlobalSearchSource`。
8. 写中英文字符串资源。
9. 接入 `:tools:contract-extract` 契约工作流：在 `LiveScenarios` 补充该应用的核心业务场景，在 `Workflow.kt` 的 `capturedSamples` 登记需要采集的 `*-real.json` 真实样本，在 `tools/contract-extract/build.gradle.kts` 的 `replaySuites` 登记对应回放测试套件，并运行 `verifyCore` 与 `acceptContract` 采集入库真实样本。
10. 写测试（第 7 节），完成第 5 节全模块同类自检清单，再运行质量门。

## 5. 页面清单与全模块同类自检

1. 页面组合 `MaiScaffold` 或 ARCHITECTURE §11.2 的轻量页面骨架，状态用 `core:ui` 的状态容器，覆盖加载、空、错误、内容与部分可用。
2. compact、medium 与 expanded 宽度、字号放大下都可用；预览覆盖 ARCHITECTURE §11.10 的矩阵，预览不需要应用外壳。
3. 写操作按 ARCHITECTURE §11.7 的风险等级确认，风险等级在领域层声明。
4. UiState 中不出现 contract DTO、`Secret` 与网络类型（ARCHITECTURE §9.2）。
5. 界面元素只来自设计令牌、`Mai*` 组件、`core:ui` 与 `core:form`，不直接使用 Material3 与图标库（ARCHITECTURE R10）；文案来自字符串资源；不写具体 Core 版本号。
6. 提供首页卡片时，卡片内容自带标题与状态处理，跨度按内容选择占整行或占半行；卡片不读取导航器，点击与跳转经回调交给首页。
7. **交付前与缺陷修复后的全模块同类扫描**（收到某一类界面问题反馈时，先在整个模块内检索全部同类调用点一并修正，避免同一毛病跨子页反复出现）：
   - 扫描全部 `MaiEditorSheet` 调用：筛选与只读查看类面板不传确认按钮，选项修改后立即生效；
   - 扫描全部 `MaiCheckbox` 调用：列表卡片内多选行全部使用纯方框重载并传 `compactSize = true`，多选操作栏置于列表正上方；
   - 扫描全部 `FlowRow` 与 `MaiFilterChip` 调用：排序、列数排版、导出范围与长列表选择均改用带动画的 `MaiInlineSelect` / `MaiFoldCard`，且不同筛选维度不混排成一行；
   - 扫描全部 `MaiTopBar` 与 `MaiIconButton`：筛选或搜索激活态仅着色为 `MaiColor.accent`、不附加 `showBadgeDot` 红点，顶栏下不强插筛选摘要条，不重复放置同一说明或刷新入口；
   - 核对全部列表卡片与详情正文：无未格式化的 RFC 时间戳或原始英文缩写单位，浏览列表不对高频默认态铺满徽标框，卡片内嵌入的 Markdown 正文启用 `MaiMarkdown(framed = true)`。

## 6. 承载面与主题风格

1. 页面根用机壳承载面：`MaiScaffold` 与 `MaiHomeTemplate` 已经画好底色、厚度与纹理，页面不再各自绘制底色或边框。卡片与浮层用面板承载面（`MaiCard` 已提供），输入类控件用屏幕承载面，可点击控件用键帽承载面；需要自己选承载面时用 `MaiSurface(MaiSurfaceKind.…)`，五种取值是 `Shell`、`Panel`、`Screen`、`Scope`、`Keycap`。厚度、描边、斜面与纹理全部取 token，页面不写这些参数。
2. 页面与组件不判断主题风格。风格由 `MaiThemeStyle` 表达，`MaiTheme` 按风格构造 token 与 Material 方案，页面只读 `MaiColor`、`MaiSpacing`、`MaiShape`、`MaiTypography`、`MaiMotion` 与 `MaiSize`。需要按风格分支的行为只出现在 `core:designsystem` 的主题装配与外壳的浮层外观参数里。
3. 预览覆盖两套风格：`@MaiPreviews` 分别以原版与千禧组合一次，浅色、深色与动态色彩、三种宽度与中英文按 ARCHITECTURE §11.10 的矩阵选取。像素字体只用于展示文字，按钮、导航与正文使用系统无衬线（ARCHITECTURE §11.4）。
4. 千禧下没有涟漪：反馈方式由 token 的 `MaiFeedbackTokens` 给出，可点击的承载面自带按压位移与方头焦点轮廓。拿不到主题反馈的残留 Material3 组件用 `Modifier.maiFocusRing()` 补绘焦点轮廓。

## 7. 测试

1. 协议与数据流回归测试：使用 `core:testing` 的 `FakeMaiBotServer` 与 `Fixtures.read(<domain>, "<name>-real")`，消费经 `verifyCore` 与 `acceptContract` 采集的真实样本，并随 `prepareCoreReplay` 参与 `replayCore`。
2. 异常与状态机测试：并发竞态、乱序帧、通知节流窗口、业务失败、422、401、429 与契约不符等分支使用独立合成场景或手工异常 fixture；ViewModel 测试使用 `core:testing` 的测试会话与 Store 替身验证状态序列。
3. 只写纯 JVM 测试。禁止新增 Compose 语义测试、Robolectric 测试、截图测试与 adb 脚本。
4. 测试替身只来自 `core:testing`。
5. 界面是否可读、可用由用户在设备上逐项核对，Agent 不驱动模拟器。

## 8. 验收

1. 改动模块的 `pureJvmTest` 和受影响的架构、契约检查通过；消费服务端契约的模块必须通过 `:tools:contract-extract:pureJvmTest`（含 `SampleRegistryGuardTest`、`ReplayCoverageGuardTest`）以及 `:tools:contract-extract:verifyCore`（或 `replayCore`）；执行全树 `lintDebug`，最后分别执行 `spotlessApply` 与 `spotlessCheck`。
2. 本区域在 ARCHITECTURE §7.1 中的全部 `Typed` 端点都有页面或任务流程。
3. 新增的模块与依赖符合 ARCHITECTURE §5.1 与 §5.2。
4. 界面验收由用户在设备上完成，执行记录写明设备、步骤与结果。
