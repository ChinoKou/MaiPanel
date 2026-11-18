# 新增 feature 模块

本文件是新增 feature 模块的施工模板。模块划分、依赖方向与能力归宿以 `docs/ARCHITECTURE.md` 为准：feature 模块在该能力区域的第一个页面施工时创建（§14），区域与服务端领域的对应见 §7.1，主要页面见 §10.2。

## 1. 目录

可从“全部应用”打开的独立应用使用 `:feature:apps:<name>`，目录为 `feature/apps/<name>/`。页面、业务数据、资源和测试都随应用维护。使用 `maipanel.android.feature` 约定插件，由 `:app` 显式依赖；应用之间不建立 Gradle 依赖。通用交互可以在同一次开发中扩展 `core:ui` 或 `core:designsystem`。

以 `feature/memory` 为例，包名为 `io.github.chinokou.maipanel.feature.memory`：

- `feature/memory/build.gradle.kts`
- `feature/memory/src/main/kotlin/io/github/chinokou/maipanel/feature/memory/`
  - `domain/`：Repository 与领域模型
  - `ui/<页面>/`：每个页面一个子包，含 `XxxRoute.kt`、`XxxScreen.kt`、`XxxViewModel.kt`、`XxxUiState.kt` 与页面私有组件
  - `navigation/MemoryEntries.kt`：entry builder
  - `di/MemoryModule.kt`：Hilt 模块，提供 entry builder、`ModuleDescriptor`，以及本区域提供给首页的卡片（`HomeCard`）
- `feature/memory/src/main/res/values/strings.xml`：中文文案
- `feature/memory/src/main/res/values-en/strings.xml`：英文文案
- `feature/memory/src/test/kotlin/io/github/chinokou/maipanel/feature/memory/`：Repository、ViewModel 与界面测试

## 2. 构建接线

`settings.gradle.kts`：

```kotlin
include(":feature:memory")
```

`feature/memory/build.gradle.kts`：

```kotlin
plugins {
    id("maipanel.android.feature")
}

dependencies {
    // 只声明本模块特有的依赖；allowlist 之外的依赖不会由约定插件提供。
}
```

约定插件 `maipanel.android.feature` 已经提供 Android 库、Compose、依赖注入、namespace 与 §5.2 允许的 core 依赖，模块脚本只追加本模块特有的依赖（版本一律来自 `gradle/libs.versions.toml`）。`:app` 的依赖中加入 `project(":feature:memory")`。

## 3. 导航与注册

本区域的 NavKey 写在 `core:navigation`，作为 `Destination` 的子接口：

```kotlin
@Serializable
sealed interface MemoryDestination : Destination {
    @Serializable
    data object Records : MemoryDestination

    @Serializable
    data class RecordDetail(val recordId: String) : MemoryDestination
}
```

feature 内的 entry builder 用 `destination<K>` 注册；窗格 metadata 用 `core:navigation` 的 `MaiPanes` 函数生成，浮层用 `MaiOverlays`，feature 不直接使用自适应导航库：

```kotlin
fun EntryProviderScope<NavKey>.memoryEntries() {
    destination<MemoryDestination.Records>(metadata = MaiPanes.list("memory-records")) {
        RecordsRoute()
    }
    destination<MemoryDestination.RecordDetail>(
        metadata = MaiPanes.detail("memory-records"),
    ) { key ->
        RecordDetailRoute(recordId = key.recordId)
    }
}
```

列表条目与详情条目的 `sceneKey` 相同才组成同一个列表-详情场景；`sceneKey` 带能力区域前缀，同一个 `NavDisplay` 内两组列表-详情不能用同一个 key。

浮层条目用 `MaiOverlays.dialog()` 或 `MaiOverlays.bottomSheet()`。浮层条目必须压在至少一个普通条目之上，不能作为顶层的起始 key；浮层本身显示敏感内容时传 `secure = true`：

```kotlin
fun EntryProviderScope<NavKey>.memoryOverlays() {
    destination<MemoryDestination.ImportSheet>(metadata = MaiOverlays.bottomSheet()) {
        ImportSheetRoute()
    }
    destination<MemoryDestination.TokenDialog>(metadata = MaiOverlays.dialog(secure = true)) {
        TokenDialogRoute()
    }
}
```

导航在条目内容的 composable 中经 `LocalMaiNavigator` 读取，以回调参数交给 Route；Route 与 ViewModel 不接触导航器：

```kotlin
destination<MemoryDestination.Records>(metadata = MaiPanes.list("memory-records")) {
    val navigator: MaiNavigator = LocalMaiNavigator.current
    RecordsRoute(
        onOpenRecord = { recordId -> navigator.navigate(MemoryDestination.RecordDetail(recordId)) },
    )
}
```

应用根页面通过 Hilt 注册一次。独立详情页与浮层可另外使用 `EntryInstaller`，同一目的地只安装一次：

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object MemoryModule {
    @Provides
    @IntoSet
    fun application(): PanelApplication = panelApplication<MemoryDestination.Records>(
        ModuleDescriptor(
            id = "memory",
            group = AreaGroup.Data,
            title = R.string.memory_area_title,
            shortTitle = R.string.memory_area_short_title,
            icon = MaiIcons.Domain.memory,
            keywords = R.array.memory_area_keywords,
            entry = MemoryDestination.Records,
        ),
    ) { onBack -> RecordsRoute(onBack = onBack) }
}
```

当应用被固定到导航栏成为顶层根页面时，传给内容槽的 `onBack` 为 `null`（隐藏根级返回按钮）；未固定打开时传入返回首页/目录的回调。需要阻止用户带着未保存草稿切走或返回时，在 Route 或页面中使用 `NavigationLeaveEffect(enabled, onRequestLeave)` 统一拦截全部离开操作。

`ModuleDescriptor.id` 是保存首页与导航排列的稳定标识。`title`、`shortTitle` 和关键词需要中英文资源。`defaultHomeVisible` 表达首页初始可见性。所有注册应用都进入目录与搜索。固定到导航栏使其作为常驻顶层入口显示在底栏和侧栏；任意入口触发的离场行为都统一经由 `NavigationLeaveEffect` 确认。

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

首页只负责排布、顺序与显示，小组件的加载、错误与空状态由提供方自己处理；小组件容器用 `core:ui` 的状态容器展示内容。应用的显示与顺序在首页"更多"格打开的"全部应用"页调整，小组件的顺序与显示在首页底部的"编辑小组件"面板调整，两者都由 `feature:home` 提供。全局搜索由应用外壳持有，页面经 `core:ui` 的 `LocalGlobalSearch` 打开搜索覆盖层。feature 不直接读导航器。

## 4. 施工顺序

1. 在 `core:navigation` 写本区域的 `Destination` 子接口与 NavKey。
2. 本区域用到的 contract 尚未施工时，在 `core:contract` 的领域包中写类型化声明（Api 方法带信封注解；WebSocket、NDJSON、传输与图片端点用 ARCHITECTURE §2 规定的声明）、DTO、Parser 与 fixtures，并在 `EndpointDispositions.kt` 把这些端点标为 `Typed`。
3. 写 `domain/` 的 Repository：经 `core:session` 取得当前会话，调用 contract 声明，把 DTO 映射为领域模型，`ApiResult` 原样向上传递。
4. 写 ViewModel 与 UiState：只依赖 Repository，以 `StateFlow<UiState>` 发布状态。
5. 为每个页面选择 ARCHITECTURE §11.2 的页面模板，写 Route、Screen 与组件：复用 `core:ui` 与 `core:form`；多个 feature 都会用到的界面能力放进 ARCHITECTURE §11.5 指定的归属位置。
6. 写 entry builder 与 Hilt 模块：注册 entry builder，提供 `ModuleDescriptor`；本区域有首页卡片时同时提供 `HomeCard`。
7. 写中英文字符串资源。
8. 写测试（第 7 节），运行质量门。

## 5. 页面清单

1. 页面使用 ARCHITECTURE §11.2 的一个页面模板，状态用 `core:ui` 的状态容器，覆盖加载、空、错误、内容与部分可用。
2. compact、medium 与 expanded 宽度、字号放大下都可用；预览覆盖 ARCHITECTURE §11.10 的矩阵。页面预览里有破坏性操作的确认流程时，用 `core:ui` 的 `PreviewUnlockGate` 提供 `LocalUnlockGate`，预览不需要应用外壳。
3. 写操作按 ARCHITECTURE §11.7 的风险等级确认，风险等级在领域层声明。
4. 数据页面提供"查看原始数据"入口（ARCHITECTURE §7.4）。
5. UiState 中不出现 contract DTO、`Secret` 与网络类型；凭证页面使用 `SecureWindow`（ARCHITECTURE §9.2）。
6. 界面元素只来自设计令牌、`Mai*` 组件、`core:ui` 与 `core:form`，不直接使用 Material3 与图标库（ARCHITECTURE R10）；文案来自字符串资源；不写具体 Core 版本号。
7. 提供首页卡片时，卡片内容自带标题与状态处理，跨度按内容选择占整行或占半行；卡片不读取导航器，点击与跳转经回调交给首页。

## 6. 承载面与主题风格

1. 页面根用机壳承载面：`MaiScaffold` 与 `MaiHomeTemplate` 已经画好底色、厚度与纹理，页面不再各自绘制底色或边框。卡片与浮层用面板承载面（`MaiCard` 已提供），输入类控件用屏幕承载面，可点击控件用键帽承载面；需要自己选承载面时用 `MaiSurface(MaiSurfaceKind.…)`，五种取值是 `Shell`、`Panel`、`Screen`、`Scope`、`Keycap`。厚度、描边、斜面与纹理全部取 token，页面不写这些参数。
2. 页面与组件不判断主题风格。风格由 `MaiThemeStyle` 表达，`MaiTheme` 按风格构造 token 与 Material 方案，页面只读 `MaiColor`、`MaiSpacing`、`MaiShape`、`MaiTypography`、`MaiMotion` 与 `MaiElevation`。需要按风格分支的行为只出现在 `core:designsystem` 的主题装配与外壳的浮层外观参数里。
3. 预览覆盖两套风格：`@MaiPreviews` 分别以原版与千禧组合一次，浅色、深色与动态色彩、三种宽度与中英文按 ARCHITECTURE §11.10 的矩阵选取。像素字体只用于展示文字，按钮、导航与正文使用系统无衬线（ARCHITECTURE §11.4）。
4. 千禧下没有涟漪：反馈方式由 token 的 `MaiFeedbackTokens` 给出，可点击的承载面自带按压位移与方头焦点轮廓。拿不到主题反馈的残留 Material3 组件用 `Modifier.maiFocusRing()` 补绘焦点轮廓。

## 7. 测试

1. Repository 测试：`core:testing` 的 `FakeMaiBotServer` 加 fixtures，覆盖成功、业务失败、422、401、429 与契约不符。
2. ViewModel 测试：`core:testing` 的测试会话与 Store 替身，验证状态序列。
3. 只写纯 JVM 测试。禁止新增 Compose 语义测试、Robolectric 测试、截图测试与 adb 脚本；已有 Robolectric 测试不纳入验收运行。
4. 测试替身只来自 `core:testing`。
5. 界面是否可读、可用由用户在设备上逐项核对，Agent 不驱动模拟器。

## 8. 验收

1. 改动模块的 `pureJvmTest` 和受影响的架构、契约检查通过；执行全树 `lintDebug`，最后分别执行 `spotlessApply` 与 `spotlessCheck`。
2. 本区域在 ARCHITECTURE §7.1 中的全部 `Typed` 端点都有页面或任务流程。
3. 新增的模块与依赖符合 ARCHITECTURE §5.1 与 §5.2。
4. 界面验收由用户在设备上完成，执行记录写明设备、步骤与结果。
