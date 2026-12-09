# MaiPanel 架构

本文档是 MaiPanel 的架构基线：模块划分、依赖方向、硬性规则、契约施工机制、连接与会话、领域映射、安全边界、导航结构和数据格式都以本文档为准。架构变更直接修改本文档，演进过程以本文档的 Git 历史为准；施工依据是代码加本文档。

## 1. 产品边界

MaiPanel 是 MaiBot WebUI Dashboard 的 Android 原生替代品。它覆盖 MaiBot WebUI 服务端全部可适配的 HTTP、WebSocket、文件传输与插件扩展接口，按服务端领域组织。

1. 各领域地位相同。聊天、配置、记忆、插件、日志、统计、系统管理、文件传输等都是平级的能力区域，导航、模块划分和施工顺序都不给任何领域特殊地位。
2. 每个 `Typed` 接口能力都有归宿：一个页面或一个任务流程。归宿的判定规则见 §7。
3. 一个 BackendSession 的全部请求只发往该会话的 MaiBot 端点。服务端代理的外部资源（插件市场、市场图标、头像）经服务端访问；网页链接用系统浏览器（Custom Tabs）打开。
4. Dashboard 前端直接访问的第三方服务（模型配置包市场与问卷使用的统计服务）不属于 MaiBot 服务端契约，不在覆盖范围内。
5. 不变项：Kotlin + Jetpack Compose，minSdk 29，`applicationId` 与 `namespace` 均为 `io.github.chinokou.maipanel`。

## 2. 事实来源与契约施工

`tools:contract-extract` 按发行标签启动专用 Core 实例，从实际注册的路由导出结构化契约，通过产品 API 执行应用用例，并用候选响应执行 JVM 测试。维护命令见 `docs/development/extracting-mai-contract.md`。

```mermaid
flowchart LR
    Instance[指定标签的专用实例] --> Facts[路由、OpenAPI、配置 schema 与协议事实]
    MockLlm[本机回环假模型服务] -->|驱动聊天与推理| Instance
    Instance -->|产品 API 与实时通道| Samples[全领域用例与规范化样本]
    Samples --> Tests[全模块 JVM 用例回放]
    Facts --> Diff[契约差异、协议事实与类型化端点检查]
    Facts -->|接受基线| Endpoints[Endpoints.kt]
    Samples -->|接受样本| Fixture[多领域真实 fixture]
    Dispositions[EndpointDispositions.kt<br/>手写，入 git] --> Coverage[契约覆盖测试]
    Endpoints --> Coverage
    Decl[contract 类型化声明] --> Coverage
```

1. `verifyCore` 导出实例入口及其 FastAPI 子应用的路由、HTTP 方法、WebSocket 入口、OpenAPI、非 OpenAPI 协议事实（`protocolFacts`，涵盖推理上下文项版本、WebSocket 实时域与增量上限、聊天消息序列化器等），并读取 bot 与 model 的配置 schema。验证过程通过本机回环假 OpenAI 服务端驱动模型测试、实时聊天、推理监控、日志尾随、文件传输与统计入库，全部候选契约、全领域脱敏规范化样本和差异报告都保存在本机，并用候选样本回放全部已施工模块的 JVM 测试。
2. `acceptContract` 接受通过验证的单一版本，把结构化契约存入 `.local/api-contract/contract.json`，用其中已分配产品领域的端点生成 `Endpoints.kt`，并把全部已登记领域的脱敏真实响应更新到 `core/testing/fixtures/src/main/resources/fixtures/<domain>/*-real.json`。`generateEndpoints` 可从已接受的 `contract.json` 独立生成。日常构建使用入库的 Kotlin 生成物和 fixture。
3. `EndpointDispositions` 为已判定的端点登记处置，每个端点至多一个；列表按领域放在 `dispositions/` 包内，一个领域一份文件，记忆按施工单元分为四份：
   - `Typed`：由 `core:contract` 中的一个类型化声明实现，业务代码经该声明调用。
   - `Alias`：旧路径别名，指向一个 `Typed` 主端点；客户端统一调用主端点。
   - `Ignored`：客户端显式忽略、不建类型化声明的端点（服务端渲染页、静态资源、SPA 回退、`/maibot_statistics.html`、`/robots.txt`、`/{full_path:path}`，以及暂不接入的旧脚本变体等）。

   没有登记的端点处于 `Pending`（尚未施工）；施工该端点所属的能力时，把它登记为上述三种之一。发布构建中没有 `Pending` 端点（§13）。

类型化声明按传输形态分为五种，每种由固定的执行方使用：

| 声明 | 适用端点 | 执行方 |
|---|---|---|
| Api 方法（Retrofit 注解） | JSON 请求与响应，以及小体积文本响应 | `core:network` 请求管线 |
| `RealtimeEndpoint` | WebSocket | `core:network` 的 `RealtimeChannel`（§6.5） |
| `StreamEndpoint` | NDJSON 流式响应 | `core:network` 的 `StreamReader`（§6.6） |
| `TransferEndpoint` | multipart 上传、原始字节上传、下载、文件传输令牌 | `core:network` 的 `TransferChannel`（§6.6） |
| `ImageEndpoint` | 返回图片或媒体字节的端点 | `app/platform/image`（§6.6、§12） |

Api 方法以注解给出方法与路径；其余四种声明都是实现 `EndpointDeclaration` 的 Kotlin `object`，各自带方法与路径模板。方法的取值与 `Endpoints.kt` 相同（`RealtimeEndpoint` 为 `WEBSOCKET`），路径与 `Endpoints.kt` 的路径模板逐字相同；契约覆盖测试收集全部声明，按方法与路径模板和 `Endpoints.kt` 比对。`TransferEndpoint` 另带 `responseEnvelope`，声明上传响应自身的信封形态，默认 `None`。

4. 契约覆盖测试检查六件事：每个登记条目都在端点索引中且只登记一次；每个 `Typed` 端点恰好对应一个类型化声明（方法与路径一致）；每个类型化声明对应的端点登记为 `Typed`；每个 `Alias` 指向登记为 `Typed` 的端点；每个 Api 方法的返回类型属于 `ApiResult` 家族；每个 Api 方法带响应信封注解（§6.4 第 3 条）。测试同时按领域报告 `Pending` 端点的数量与列表。
5. 快照里没有的领域不能施工契约：为它写的类型化声明找不到索引条目，覆盖测试不通过。先补齐快照，再施工该领域。
6. 旧路径中没有主端点对应的条目按能力判定：提供独有能力的定为 `Typed`，归入所属领域；其余定为 `Ignored`。
7. DTO、Parser 与 fixtures 按快照文档、实例 schema 与脱敏后的真实响应编写；fixtures 统一放在 `core:testing`。

## 3. 服务端版本兼容

产品支持规则由 `core/contract` 的 `compat/CoreCompatibility.kt` 指定。

| 常量 | 含义 | 使用方 |
|---|---|---|
| `MIN_SUPPORTED` | 支持的最低 Core 版本（含） | 会话握手、发布清单导出 |
| `MAX_SUPPORTED` | 已验证的最高 Core 版本（含） | 会话握手、发布清单导出 |
| `EXCLUDED_VERSIONS` | 区间内确认存在已知破坏性不兼容的中间 Core 版本集合 | 会话握手、发布清单导出 |

1. 兼容判定由最低边界、已验证上限与显式排除集合共同构成（`CoreCompatibilityRule`）。版本按 PEP 440 规则排序（含 dev、pre、post 段），比较器 `CoreVersion`、规则模型与常量放在同一文件。
2. 握手读取服务端主程序版本：低于下限或命中 `EXCLUDED_VERSIONS` 时，会话进入 `Incompatible`，界面给出服务端版本、支持范围并建议升级 Core，不进入功能页面；高于上限时，会话照常就绪（`Ready` 携带 `serverVersion`），全局显示“版本未经验证”提示条，外壳同时弹出提示框并自动检查是否有覆盖该 Core 版本的新版 MaiPanel；处于范围内且不在排除集合中为正常状态。
3. `verifyCore` 从任务参数取得目标标签。候选版本可以在两个发布边界之外。
4. 中间发行版本确认不兼容且后续版本恢复时，将其加入 `EXCLUDED_VERSIONS` 即可，无需抬高 `MIN_SUPPORTED` 影响更早版本的正常用户。维护者根据逐版证据更新上下限与排除列表。

## 4. 仓库目录

Gradle 模块与目录一一对应：模块路径 `:a:b` 对应目录 `a/b/`，包名是 `io.github.chinokou.maipanel` 加上模块路径（冒号换成点，去掉连字符）（`:core:designsystem` 对应 `io.github.chinokou.maipanel.core.designsystem`，`:app` 对应 `io.github.chinokou.maipanel`）。每个模块目录含 `build.gradle.kts` 与 `src/`，Kotlin 源码放在 `src/main/kotlin`，测试放在 `src/test/kotlin`。下面是完整的目标目录，模块的创建时机见 §14。

- `settings.gradle.kts`、`build.gradle.kts`、`gradle.properties`：根构建配置
- `gradle/libs.versions.toml`：版本目录（R9）
- `gradle/wrapper/`、`gradlew`、`gradlew.bat`：Gradle Wrapper，禁止手改
- `gradle/gradle-daemon-jvm.properties`：运行 Gradle 的 JDK 版本，由 `updateDaemonJvm` 任务生成，禁止手改
- `build-logic/`：约定插件所在的 included build，由根 `settings.gradle.kts` 的 `pluginManagement` 接入（§5.3）
  - `settings.gradle.kts`：导入根目录的版本目录
  - `convention/`：约定插件模块 `:convention`，包名 `io.github.chinokou.maipanel.convention`
- `app/`：`:app`
  - `src/main/kotlin/io/github/chinokou/maipanel/`
    - `MaiPanelApplication.kt`、`MainActivity.kt`
    - `shell/`：应用外壳，含启动状态机、顶层导航、全局搜索覆盖层、全局提示条
    - `platform/webview/`：沙箱网页宿主，WebView 的唯一位置
    - `platform/network/`：本地网络访问判定、权限状态与网络恢复监听
    - `platform/background/`：用户开启的实例实时监控前台服务（`specialUse`）、统一提醒路由器、前后台通知分发与系统权限引导
    - `platform/transfer/`：长时传输的后台执行与通知
    - `platform/image/`：按会话构建的图片加载器
    - `platform/logging/`：`Logger` 实现与本体日志转发
    - `platform/locale/`：按应用语言的读写
    - `di/`：应用级依赖注入装配
  - `src/main/res/`：应用资源，含 `xml/network_security_config.xml`
- `core/`
  - `common/`、`contract/`、`network/`、`data/`、`session/`、`liveinstance/`：JVM 模块
  - `designsystem/`、`ui/`、`form/`、`navigation/`：Android 模块
  - `testing/`：测试替身与 fixtures
- `feature/`
  - `panel/`：面板自身固定底座，包含 `connection/`、`home/`、`settings/`
  - `apps/`：可挂载、可隐藏的独立应用，包含 `bot-settings/`、`model-manager/`、`chat/`、`logs/`、`reasoning/` 等（按需创建）
- `.local/`：不入 Git 的本机资料。调研与计划、契约快照、上游源码、实例和导出结果各有自己的子目录。只有 `maibot-instance/` 是可清理的运行实例。
- `tools/contract-extract/`：`:tools:contract-extract`
- `tools/gen-icons/`：`:tools:gen-icons`
- `benchmark/`：`:benchmark`
- `docs/ARCHITECTURE.md`：本文档
- `docs/construction/adding-a-feature.md`：新增 feature 模块的施工模板
- `docs/construction/ui-design-guide.md`：移动端界面设计参考、Core 组件选用索引与按需扩展指南
- `docs/development/extracting-mai-contract.md`：契约提取与本机实例工作流的使用说明
- `docs/development/maibot-frontend-display-rules.md`：麦麦设置展示层的规则表、生成过程、前端特例采纳清单与维护流程
- `README.md`、`README.en.md`、`AGENTS.md`、`CLAUDE.md`、`.gitignore`、`.editorconfig`

## 5. 模块

### 5.1 模块职责

| 模块 | 目录 | 类型 | 职责 |
|---|---|---|---|
| `:app` | `app/` | Android 应用 | 应用外壳、平台适配实现（`platform/*`）、依赖注入装配、多 ABI 分包与外部原生库注入、开源许可清单生成（§11.5）；唯一依赖全部 feature 的模块 |
| `:core:common` | `core/common/` | JVM | `ApiResult` 家族、`Logger` 接口、脱敏凭证包装 `Secret`（`security` 包）、协程调度器与 `Clock` 抽象、通用值类型、图标的稳定标识 `MaiIconRef`、单调时钟与应用版本值类型；应用更新领域模型与接口（`update` 包：`AppUpdateChannel`、`UpdateMirror`、`AppUpdateChecker`、`AppUpdateInstaller`、`AppUpdateCoordinator`）；界面使用的平台能力接口（`platform` 包：应用语言、后台保活控制器、实时告警通知器、纯文本文件导出器），由 `:app` 的 `platform/*` 或 `core:ui` 实现；`LinkOpener` 的接口也在这里定义，实现放在 `core:ui` |
| `:core:contract` | `core/contract/` | JVM | 按服务端领域分包的 DTO、Parser 与类型化声明（Api 接口可带 Retrofit 注解；`RealtimeEndpoint`、`StreamEndpoint`、`TransferEndpoint`、`ImageEndpoint`）、WebSocket 帧与事件类型、请求参数的客户端预设（如模型提供商模板）；`generated/Endpoints.kt`、`EndpointDispositions.kt`、`compat/CoreCompatibility.kt`、`update/ReleaseManifest.kt` 与发布清单生成器 `ReleaseManifestGenerator` |
| `:core:network` | `core/network/` | JVM | 连接值类型（`ServerEndpoint`、`TrustPolicy`）、`BackendSession` 与其工厂、请求管线、实时通道 `RealtimeChannel`、NDJSON 流读取 `StreamReader`、文件传输通道 `TransferChannel`、错误建模、`AuthEvents`；独立于实例会话的 GitHub Release 检查与镜像竞速下载客户端（`update/GitHubReleaseUpdateClient`） |
| `:core:data` | `core/data/` | KMP（Android + JVM） | 基于 AndroidX Room 3 与 `BundledSQLiteDriver` 的单文件 SQLite 持久化层 `MaiPanelDatabase`（WAL 读写连接池与 Schema 迁移链）、`panel/` 与 `apps/` 领域仓储（`ProfileStore`、`PreferencesStore`、`UpdateMirrorStore`、`NotificationInboxStore`、`PanelLogStore`、`PanelLogsConfigStore`、`AppLogStore`、`AppLogsConfigStore`、`AppChatMessageStore`、`AppChatConfigStore`、`AppChatObserveEventStore`、`AppReasoningConfigStore`、`AppLearningConfigStore`、`AppMemoryConfigStore`）与 `storage/` 域管理（`StorageDomainHandler`、`StorageDomainRegistry`）（§8） |
| `:core:session` | `core/session/` | JVM | 当前实例、握手、登录与登出、实例切换、会话状态机；`RealtimeCoordinator` 与 `SessionBackgroundCollector` 统一实时连接与后台采集生命周期；向 feature 提供当前 BackendSession |
| `:core:liveinstance` | `core/liveinstance/` | JVM | 本机 MaiBot 实例的统一访问接口 `LiveMaiBot`（端点、凭证、会话、Api 实现），实例目录校验、清理与凭证读写，`startLiveInstance` 与 `stopLiveInstance` 任务（§13 第 3 条） |
| `:core:designsystem` | `core/designsystem/` | Android | 主题装配与设计令牌（颜色、间距、深度、纹理、排版、动效、反馈）、五种承载面与按压反馈、图标集与字体、基础组件（`Mai*`） |
| `:core:ui` | `core/ui/` | Android | 与业务无关的复合界面能力（§11.5）、轻量页面骨架与首页卡片宿主（§11.2）、`MediaSource`（§6.6）；第三方界面库只在本模块内部使用 |
| `:core:form` | `core/form/` | Android | 动态表单引擎，以及服务端两种配置 schema 方言到表单模型的适配 |
| `:core:navigation` | `core/navigation/` | Android | 全部 NavKey、模块描述、导航器、场景策略 |
| `:core:testing` | `core/testing/` | JVM | 测试替身（`FakeClock`、`FakeMaiBotServer`、`TestMaiPanelDatabase`、各 Store 替身）、测试会话构建、契约声明扫描（契约覆盖测试使用）；通过 api 重新导出 fixtures 与本机实例访问接口 |
| `:core:testing:fixtures` | `core/testing/fixtures/` | JVM | 唯一的脱敏 JSON 资源与 `Fixtures` 读取器，不含测试运行库；公开包名保持 `io.github.chinokou.maipanel.core.testing` |
| `:feature:panel:<name>` | `feature/panel/<name>/` | Android | 面板自身固定底座的页面、ViewModel 与领域逻辑（`connection`、`home`、`settings`） |
| `:feature:apps:<name>` | `feature/apps/<name>/` | Android | 一个注册应用的页面、业务数据、双语资源和测试。应用之间互不依赖；共用的保存状态控件与滚动标题由 `core:ui` 的 `editor` 包提供。麦麦设置保留 `io.github.chinokou.maipanel.feature.config` 资源 namespace。 |
| `:tools:contract-extract` | `tools/contract-extract/` | Kotlin JVM 应用 | 实例契约导出、功能验证、样本回放与端点生成 |
| `:tools:gen-icons` | `tools/gen-icons/` | Kotlin JVM 应用 | 从图标源文件生成 `MaiIconsGenerated.kt` |
| `:benchmark` | `benchmark/` | Android 测试 | Baseline Profile 生成与 Macrobenchmark |

JVM 模块不依赖 Android SDK，单元测试直接在 JVM 上运行。Android 平台能力（WebView、权限、前台任务、数据库路径）在 JVM 模块中以接口表达，由 `:app` 的 `platform/*` 与 `MaiPanelApplication` 提供。

### 5.2 依赖方向

```mermaid
flowchart TD
    app[":app"] --> feature[":feature:panel:* / :feature:apps:*"]
    feature --> session[":core:session"]
    feature --> form[":core:form"]
    feature --> navigation[":core:navigation"]
    form --> ui[":core:ui"]
    form --> contract[":core:contract"]
    ui --> designsystem[":core:designsystem"]
    designsystem --> common
    session --> data[":core:data"]
    data --> network[":core:network"]
    network --> contract
    contract --> common[":core:common"]
    ui --> common
    navigation --> common
```

图中省略可由传递关系得出的边；直接依赖以下表为准，表外的依赖一律不允许。任何模块都可以用 `testImplementation` 依赖 `:core:testing`。

| 模块 | 允许的直接依赖 |
|---|---|
| `:core:common` | 无 |
| `:core:contract` | `common` |
| `:core:network` | `common`、`contract` |
| `:core:data` | `common`、`network` |
| `:core:session` | `common`、`contract`、`network`、`data` |
| `:core:liveinstance` | `common`、`network`、`session` |
| `:core:designsystem` | `common` |
| `:core:ui` | `common`、`designsystem` |
| `:core:form` | `common`、`contract`、`designsystem`、`ui` |
| `:core:navigation` | `common` |
| `:core:testing` | `common`、`contract`、`network`、`data`、`session`、`liveinstance`、`testing:fixtures`（api） |
| `:core:testing:fixtures` | 无 |
| `:feature:panel:<name>` / `:feature:apps:<name>` | `common`、`contract`、`network`、`data`、`session`、`designsystem`、`ui`、`form`、`navigation` |
| `:app` | `:core:testing` 以外的全部 `core` 模块与全部 `feature` 模块 |
| `:tools:contract-extract` | `common`、`contract`、`network`、`liveinstance` |
| `:tools:gen-icons` | 无 |
| `:benchmark` | 以测试目标方式依赖 `:app` |

本表只约束项目模块之间的依赖；第三方库的使用范围由 R4、R10 与 §5.1 的模块职责约束。

### 5.3 约定插件

| 插件 | 用途 |
|---|---|
| `maipanel.jvm.library` | JVM 模块：Kotlin JVM、Java 工具链、kotlinx.serialization、单元测试 |
| `maipanel.jvm.tool` | `tools/*` 下的 Kotlin JVM 应用 |
| `maipanel.android.library` | Android 库模块：SDK 级别、Java 版本、由模块路径推出的 namespace |
| `maipanel.android.compose` | 在 Android 模块上启用 Compose 与 Compose BOM |
| `maipanel.android.feature` | feature 模块：Android 库 + Compose + 依赖注入 + §5.2 规定的 core 依赖 |
| `maipanel.android.application` | `:app`：应用配置、Baseline Profile 接入、架构测试的源码输入（§13） |
| `maipanel.hilt` | 依赖注入：Android 库模块应用 KSP 与 Hilt 处理器；Hilt Gradle 插件只由 `:app` 应用，JVM 模块的 Dagger 分支随第一个使用方实现 |

1. SDK 级别与 Java 版本由约定插件统一设置，数值来自版本目录；模块脚本不重复声明。`compileSdk` 与 `minSdk` 在全部 Android 模块生效；`targetSdk` 只由 `maipanel.android.application` 设置，Android 库模块没有这个字段。
2. namespace 由约定插件按 §4 的规则推出；`:app` 的 namespace 保持 `io.github.chinokou.maipanel`。
3. 依赖规则由 module-graph-assert 插件（`com.jraska.module.graph.assertion`）检查：插件应用在根项目上，对全部模块按 §5.2 的允许依赖表检查经 `api`、`implementation`、`compileOnly`、`runtimeOnly`、各构建类型变体及 KMP 源集配置声明的模块依赖，并开启 `assertOnAnyBuild`，检查在构建的配置阶段执行。configuration cache 命中时配置阶段被跳过；模块依赖的任何变化都要修改构建脚本或约定插件，缓存随之失效，检查重新执行。
4. `core` 模块使用的约定插件开启 Kotlin explicit API 模式（R13）；feature 与 `:app` 不开启。
5. 应用的 `versionName` 由 `maipanel.android.application` 从版本目录读取，`versionCode` 在构建期按语义化版本号（主版本、次版本、修订号与预发布段）自动计算；发布与分包构建同时产出四类 ABI 分包（`armeabi-v7a`、`arm64-v8a`、`x86`、`x86_64`）与一份通用 APK（universal），并为每个架构分包附加固定编码偏移。
6. 测试源集的模块依赖单独检查：根构建在配置阶段检查名字含 `test` 的配置（`testImplementation`、`testDebugImplementation`、`androidTestImplementation` 等）中直接声明的项目依赖，只允许 `:core:testing`；`:benchmark` 以测试目标方式依赖 `:app`，不受这条检查限制。
7. `:core:testing:fixtures` 的直接依赖声明由根构建检查，仅允许 `:core:testing` 的 `api`。

### 5.4 硬性规则

| 编号 | 规则 |
|---|---|
| R1 | feature 之间不互相依赖；跨能力区域跳转只经 `core:navigation` 的 NavKey |
| R2 | JVM 模块不依赖 Android 模块 |
| R3 | `core:designsystem`、`core:ui`、`core:navigation` 不依赖 `contract`、`network`、`data`、`session` |
| R4 | contract Api 接口可以带 Retrofit 注解；`Call`、`Response`、`OkHttpClient`、`RequestBody` 等运行时类型不出现在任何业务公开 API 中；Api 方法返回 `ApiResult` 家族 |
| R5 | Token、Cookie 值、设备凭证与网络密钥以 `core:common` 的 `Secret` 表示，`toString()` 输出掩码；凭证不进入日志与普通界面状态（§9.2 规定的凭证页面除外） |
| R6 | API 与网络错误建模为 `ApiResult`；宽容解析只发生在 `core:contract` 的 DTO 与 Parser 层；本机持久化统一经 `core:data` 的单库 SQLite |
| R7 | 401、429、WS 4001 只经 `core:network` 的 `AuthEvents` 发出，由 `core:session` 消费；调用点不自行重试 |
| R8 | WebView 只出现在 `app/platform/webview` |
| R9 | 项目使用的版本号只写在四处：`gradle/libs.versions.toml`（依赖、插件、SDK 级别、Java 版本、应用版本）、`CoreCompatibility.kt`（Core 支持范围）、Gradle 启动配置（Gradle 与运行它的 JDK）、`settings.gradle.kts` 的 plugins 块（settings 插件）；其他代码、测试、注释、文档与默认值都不写这些版本号，§1 的不变项除外 |
| R10 | feature 不直接使用 Material3 与图标库，界面元素只来自 `core:designsystem`、`core:ui` 与 `core:form`；其他第三方界面库（图表、Markdown、编辑器、媒体播放）只在 `core:ui` 内部使用；图片加载库由 `core:ui` 与 `app/platform/image` 使用（§12） |
| R11 | 一个 BackendSession 的请求只发往该会话的端点；请求管线把目标不同源的请求当作编程错误，就地崩溃 |
| R12 | 生成物禁止手改 |
| R13 | `core` 模块开启 Kotlin explicit API 模式，公开声明都显式写出可见性与类型 |
| R14 | 全部 feature 模块均按角色归类在 `feature/panel/<name>`（面板自身固定底座：`connection`、`home`、`settings`）与 `feature/apps/<name>`（独立应用）之下，不在 `feature/` 下直接放平级模块。独立应用不在 `core:navigation` 新建独立导航键 `.kt` 文件，直接在自身模块内经 `panelApplication(id = ..., ...)` 注册统一 `AppDestination(id)`（实现 `ApplicationRoot`）与可选 `storageDomainId`，应用内部二级页面由模块内的 `MaiPageHost` 承载。核心系统区域（连接、首页、设置）各自保留所属导航键包（如 `core.navigation.settings`）。 |

1. R1–R3 由模块依赖检查（§5.3）保证。
2. R4 与 R6 中"Api 方法返回 `ApiResult` 家族"由契约覆盖测试（§2）保证；R4、R5、R6、R7、R8、R14 与 SQLite/Room 隔离另由架构测试检查：架构测试使用 Konsist，放在 `:app` 的单元测试中，随 `pureJvmTest` 运行，检查范围涵盖全部产品源集与 KMP 源集（`commonMain`、`jvmCommonMain`、`androidMain`、`jvmMain`）。R6 的检查对象：kotlinx.serialization 的 `Json` 配置实例只在 `core:contract`（服务端数据）与 `core:data`（本机数据库字段序列化）定义；`androidx.sqlite` 与 `androidx.room3` 类型引用只允许出现在 `core:data` 与 `core:testing`。
3. R5 的类型基础：凭证以 `core:common` 的 `Secret` 表示，`toString()` 输出掩码，序列化器写出原值，阻止凭证意外写入日志或普通界面状态。
4. R9 的 Gradle 启动配置是 `gradle/wrapper/gradle-wrapper.properties` 与 `gradle/gradle-daemon-jvm.properties`：两者在构建脚本执行之前就被读取，无法引用版本目录，只经 `wrapper` 与 `updateDaemonJvm` 任务更新；settings 插件在版本目录可用之前解析，版本只能写在 plugins 块中。描述平台行为适用范围的 Android 版本（如"Android 13 及以上"）不属于 R9 所指的版本号。
5. R10 的结构基础：Material3 与图标库只由 `core:designsystem`、`core:ui`、`core:form`、`core:navigation` 与 `:app` 声明，其他第三方界面库只由 `core:ui` 声明（图片加载库另由 `:app` 声明），一律用 `implementation`；`core:navigation` 可以声明 `material3-adaptive-navigation3`（导航场景策略）与 `navigation3-ui`；`Mai*` 组件与 `core:ui` 组件的公开签名只使用 Compose 基础类型和本项目类型。feature 的编译类路径上因此看不到这些库。
6. R12 的检查：生成物带内容校验值，校验值按端点数据计算，与代码格式无关；契约覆盖测试重新计算并比对，手改即失败。开源许可清单同样是生成物：由 `:app` 的 AboutLibraries 插件在构建期收集传递依赖并合并 `app/config/aboutlibraries/` 下的补充配置输出到构建目录，`:app` 的单元测试检查清单结构有效、关键依赖与自定义条目完整且每条许可均包含非空文本。
7. R13 由编译器保证（§5.3）。

## 6. 连接与会话

### 6.1 实例档案与会话

```mermaid
classDiagram
    class BackendProfile {
        ProfileId id
        String displayName
        ServerEndpoint endpoint
        TrustPolicy trustPolicy
        Boolean cleartextAcknowledged
        Secret? accessToken
        Boolean autoLogin
    }
    class ServerEndpoint {
        Scheme scheme
        String host
        Int port
        String basePath
    }
    class TrustPolicy {
        <<sealed>>
        System
        PinnedCertificate(sha256)
    }
    class BackendSession {
        SessionId id
        ServerEndpoint endpoint
        api(type) T
        RealtimeChannel realtime
        StreamReader streams
        TransferChannel transfers
        close()
    }
    BackendProfile --> ServerEndpoint
    BackendProfile --> TrustPolicy
    BackendSession --> ServerEndpoint
```

1. `BackendProfile`（`core:data`）是持久化的实例档案，存于应用私有目录单库 SQLite 的 `panel_connection_profiles` 表；保存实例必须具备访问凭证，`accessToken` 以 `Secret` 保存（地址直连保存访问令牌，隧道桥接保存宿主机网关签发的 `mpbs1.` AEAD 封装设备会话凭证，不保存宿主机明文令牌），`cleartextAcknowledged` 记录明文确认，`autoLogin` 记录启动时是否自动连接（全局至多一个实例开启 `autoLogin`，通过 `ProfileStore.setAutoLoginProfile` 或保存时单事务清除其余实例的自动登录标记），`connectionType` 与 `bridgeConfig` 区分地址直连与隧道桥接。
2. `BackendSession`（`core:network`）是运行期会话，由 `BackendSessionFactory` 以端点、信任策略和凭证提供者构建，不依赖任何 Store。实例编辑页的“测试连接”与本机实例验证用同一个工厂处理未保存的输入。
3. 一个 BackendSession 持有一套 OkHttp 客户端与 Retrofit 实例：普通请求、流式请求与 WebSocket 共用连接池；`api(type)` 按 contract Api 接口类型提供实现，`realtime`、`streams` 与 `transfers` 分别是 `RealtimeChannel`（§6.5）、`StreamReader` 与 `TransferChannel`（§6.6）；`close()` 在后台 IO 调度器上释放全部连接池、套接字、订阅与关联隧道，避免在主线程执行阻塞或网络清理。
4. `core:session` 持有当前会话，feature 通过它取得 BackendSession。实例切换时旧会话关闭，新会话的 id 改变，界面层据此重建（§10.3）。
5. 保存实例经 `SessionController.saveProfile` 在会话互斥量中完成：将访问令牌同步写入内存凭证与 `BackendProfile.accessToken`，在单个 SQLite 事务内原子写入实例档案并维护单实例自动登录约束，随后按调用方的 `connectImmediately` 选项决定是否立刻发起握手（仅保存时不立即连接，保存并登录时直连握手；编辑其他实例与只改显示名不重新握手）。隧道桥接配对完成后选择保存并登录时，经 `reuseTunnelHandle` 直接复用当前活动的 EasyTier 隧道句柄进入握手。结果按 `ProfileSaveOutcome` 返回档案与会话状态。
6. 服务器维护经 `ConnectionMaintenanceController` 执行，领域动作在 `SessionController` 上：`changeToken`、`regenerateToken`、`resetSetup` 与 `completeSetup`。每次动作先校验目标仍是当前实例，目标已变化时返回 `MaintenanceOutcome.TargetChanged`；会话状态由 `MaintenanceOutcome.Completed` 返回。

### 6.2 会话状态机

```mermaid
stateDiagram-v2
    [*] --> NoProfile
    NoProfile --> Connecting: 添加并选中实例
    Connecting --> NoProfile: 取消连接
    Connecting --> LocalNetworkPermissionRequired: 目标属于本地网络且未授权
    LocalNetworkPermissionRequired --> Connecting: 授权后重试
    Connecting --> Unreachable: 网络失败或超时
    Connecting --> NotMaiBot: health 显示服务身份不符
    Connecting --> Incompatible: 主程序版本低于下限
    Connecting --> NeedsLogin: 无凭证或凭证失效
    Connecting --> SetupRequired: 首次配置未完成
    Connecting --> Ready
    NeedsLogin --> Connecting: 登录成功
    SetupRequired --> Ready: 向导完成
    Ready --> NeedsLogin: AuthEvents 未授权或主动登出
    Ready --> Connecting: 切换实例或重连
    Unreachable --> Connecting: 重试
    NeedsLogin --> NoProfile: 删除当前实例
    SetupRequired --> NoProfile: 删除当前实例
    Ready --> NoProfile: 删除当前实例
```

1. 状态由 `core:session` 以 `StateFlow<SessionState>` 发布，应用外壳按状态显示对应页面（§10.1）。
2. `Ready` 携带兼容结论（范围内或未经验证）；`NeedsLogin` 携带限流信息（429 时为 Retry-After 给出的等待时间）；`Unreachable` 携带网络失败的类别（超时、域名、无法连接、证书不受信任、TLS），HTTP 失败与契约不符没有类别。
3. `SetupRequired` 携带两个条件：是否需要设置自定义访问令牌，以及首次配置是否尚未标记完成。需要自定义令牌时，完成首次配置不改变状态；令牌仍是临时值时实例不能进入 `Ready`。
4. 状态转移只由 `core:session` 执行；feature 通过 `SessionController` 发起登录、登出、切换和重试。
5. `NeedsLogin`、`SetupRequired` 与 `Ready` 保留当前会话；其余状态关闭会话。登录与登出请求需要活动会话。
6. 删除当前实例由 `SessionController.deleteProfile` 执行：有活动会话时先做不发状态事件的内部登出（auth/logout 与清内存凭证），再删除档案（由数据库外键 `ON DELETE CASCADE` 自动级联清理关联日志与通知），随后 `handshake()` 因没有当前档案发布 `NoProfile` 并关闭会话；删除不经过 `NeedsLogin`，不产生要求会话却已没有会话的中间态。

### 6.3 握手与登录

```mermaid
sequenceDiagram
    participant S as core:session
    participant G as LocalNetworkGate
    participant M as MaiBot
    S->>G: 目标地址是否属于本地网络、是否已授权
    S->>M: GET health
    S->>M: GET version-compatibility
    S->>M: GET auth/check（带 Cookie）
    S->>M: GET setup/status
    S-->>S: Ready / NeedsLogin / SetupRequired
```

1. health 确认服务身份；version-compatibility 取得主程序版本并按 §3 判定。
2. 登录由连接页针对选定实例发起，或在新建连接（直连或隧道桥接配对完成）后选择“保存并登录”直接触发：在存在活动会话时将访问令牌提交到 auth/verify，直连档案验证通过后写入提交的令牌并重新握手；隧道桥接档案在配对完成或 auth/verify、auth/update、auth/regenerate、setup/reset(reset_password=true) 成功后只接收并持久化网关下发的 `mpbs1.` 设备会话凭证（缺失时返回契约失败并拒绝落盘），随后重新握手。服务端返回 429 时进入带等待时间的 `NeedsLogin`，等待结束前不允许再次提交。
3. 认证 Cookie 只有 `maibot_session` 一个。直连模式的值按服务端规则编码（Token 含非 ASCII 字符时做百分号编码）；隧道桥接模式携带 `mpbs1.` 密文，由宿主机网关在本地校验设备签名、会话版本与有效期后解封并转发给上游。
4. 登出要求存在活动会话：调用 auth/logout，清空内存凭证，会话回到 `NeedsLogin`；实例档案中的已保存凭证保留，登录页展示全部已保存实例列表并允许一键登录或展开编辑（桥接实例展开编辑仅修改显示名称时保留已有 `mpbs1.` 凭证，更换访问令牌需点击“保存并登录”联网换发新凭证）。
5. 服务器维护：`changeToken`、`regenerateToken`、`resetSetup` 与 `completeSetup` 由实例编辑页的维护区经 `ConnectionMaintenanceController` 发起，动作本身在 `SessionController` 上执行，只在 `Ready` 或 `SetupRequired` 时可用。auth/update 与 auth/regenerate 成功后旧令牌立即失效，直连档案同步更新内存缓存与实例档案，隧道桥接档案仅以响应 `Set-Cookie` 下发的新 `mpbs1.` 凭证更新缓存与档案（缺失时返回契约失败并进入 `NeedsLogin`），随后握手；regenerate 的新令牌在响应体中，由 `CredentialReveal` 展示一次；重置首次配置并换新令牌时，新凭证只在响应的 `Set-Cookie` 中下发，请求期间进入接收状态、结束后取出，没有收到时返回契约失败并进入 `NeedsLogin`。动作执行前校验目标仍是当前实例，目标变化时返回目标已变化而不写入服务器；动作寿命由界面作用域持有，清除 entry ViewModel、更换 session id 后结果仍保留在维护状态中，确认或切换目标后清理。删除当前实例的流程见 §6.2 第 6 条。
6. 首次配置向导当前为施工中占位页面；`SessionController.completeSetup` 前置为 `SetupRequired` 且不需要自定义令牌，成功后调用 setup/complete 并重新握手，服务端返回的首次配置状态决定会话进入 `Ready` 或仍为 `SetupRequired`。

### 6.4 请求管线与错误模型

```mermaid
flowchart LR
    Call[Api 方法] --> Adapter[ApiResult CallAdapter<br/>信封与错误归一]
    Adapter -->|请求| Origin[同源检查]
    Origin --> Base[basePath 拼接]
    Base --> UA[User-Agent]
    UA --> Cookie[maibot_session 注入]
    Cookie --> Http[OkHttp]
    Http -->|响应| Auth[鉴权事件识别]
    Http -->|Set-Cookie| Issued[签发凭证接收]
    Issued --> Auth
    Auth --> Adapter
    Adapter -->|ApiResult| Call
```

1. OkHttp 不使用 CookieJar，Cookie 只由注入环节写入；不跟随重定向，路径按服务端声明逐字使用（含末尾斜杠）。响应中名为 `maibot_session`、持久且未过期的 Cookie 由签发凭证接收环节交给接收方（重置首次配置并换新令牌时使用），其余响应头不做处理。
2. User-Agent 为 `MaiPanel/<应用版本>`，不含 bot、crawler、spider 等字样；本机实例验证的诊断请求使用固定的套件标识，不读取应用版本（R9）。
3. 每个 Api 方法用注解声明响应信封：`success` 标志、`valid` 标志或无信封。CallAdapter 据此把"HTTP 200 + 失败标志"转为业务失败。
4. "运行时未就绪"这类以成功形态返回的状态由 DTO 建模为就绪状态字段，页面显示进度，不按错误处理。
5. 普通请求设连接与读取超时；流式请求与 WebSocket 不设读取超时，由心跳判定存活。会等待服务端调用外部供应商的端点（模型列表、连接测试与模型测试）用契约注解声明更长的整体时限，普通请求保持默认时限。

`ApiResult<T>` 为 `Success(value)` 或 `Failure(error)`。`ApiError` 的分支如下，各分支在界面上的处理见 §11.6：

| 分支 | 来源 |
|---|---|
| `Network` | 连接失败、DNS 失败、超时、TLS 失败 |
| `Http` | 其他非 2xx 状态 |
| `Validation` | 422 字段错误数组 |
| `Business` | 200 + `success:false` 或 `valid:false` |
| `Unauthorized` | 401 |
| `RateLimited` | 429，携带 Retry-After |
| `Contract` | 响应解析失败或形态不符 |

6. `Unauthorized` 同时经 `AuthEvents` 发出，会话进入 `NeedsLogin`。
7. 目标属于本地网络时，`Network` 超时由 `core:session` 重新检查本地网络授权。
8. `Contract` 按错误返回，不导致崩溃。

### 6.5 实时通道

1. 每个会话一条 WebSocket（`/api/webui/ws`，以 `RealtimeEndpoint` 声明），复用于全部实时域；帧信封（`op`、`domain`、`event`、`topic`）的类型定义在 `core:contract`。
2. 鉴权：每次建立连接前向 ws-token 换取一次性 token，以查询参数携带，同时携带 Cookie。关闭码 4001 经 `AuthEvents` 发出，不重连。
3. 生命周期同时支持按需建连与持久会话两种模式：直接订阅未调用 `start()` 时按第一个订阅或调用建连、最后一个订阅结束后经过宽限期关闭；`core:session` 的 `RealtimeCoordinator` 在会话进入 `Ready` 且存在有效实例时调用 `start()` 保持持久连接，并启动已登记的 `SessionBackgroundCollector`。应用位于前台时，各采集器默认跨页面持续接收；应用退入后台时由 `RealtimeCoordinator`（`RealtimeBackgroundPolicy`）按三层递进门控判定：先验证系统后台就绪（通知权限、忽略电池优化、允许后台运行），再验证底层 WebSocket 后台保活开关与前台服务运行态，最后按 `panel_settings_background_subscriptions` 中对应模块的开关决定退入后台后是否继续订阅。任一前置条件未满足时退入后台自动挂起连接或取消对应模块订阅，回到前台自动恢复并提示曾出现后台数据缺口。系统网络恢复可用或用户点击重连操作时通过 `reconnectNow()` 解除退避或暂停状态立即重连。
4. 服务端不主动发心跳。客户端定时发送 ping，超时未收到 pong 即判定断开，按有上限的退避重连；重连后自动恢复全部订阅，并向订阅方发出"已重连"事件。通道对外暴露 `StateFlow<RealtimeConnectionState>`（包含连接阶段、重连次数、建立时刻与暂停标记），并能正确消化 `subscribe` / `unsubscribe` 控制应答帧。
5. 对外 API 是 `RealtimeChannel` 的 `subscribe(domain, topic, data): Flow<Event>`、`call(domain, method, payload, session): ApiResult<Response>` 以及生命周期控制方法 `start()`、`reconnectNow()`、`suspendConnection()`、`resumeConnection()`；`session` 是帧顶层字段，`chat` 域必需。`Event` 包含 contract 定义的域事件、"已重连"事件与 `Undecodable` 事件；应答是 contract 类型。`logs` 域取消订阅时向服务端发送 `op=unsubscribe`。
6. 订阅域先收到快照，再收到增量事件。`maisaka_monitor` 的增量编码由 `core:network` 的域解码器还原为完整快照，feature 只接收完整状态。
7. 断线后服务端清理该连接下的全部聊天逻辑会话。`feature:apps:chat` 收到“已重连”事件后重新打开会话。通道负责连接与订阅。
8. 单个帧解码失败时，订阅方收到携带原始帧的 `Undecodable` 事件，订阅继续；feature 把它显示为可查看原始内容的条目，原始帧不写入日志。增量编码损坏时服务端主动关闭连接，按断线重连处理。

### 6.6 流、传输与轮询

1. NDJSON 响应（自更新检查流、AI 文档搜索）以 `StreamEndpoint` 声明，声明给出方法、路径模板、请求类型与元素类型。`StreamReader` 执行它：`read(endpoint, request): Flow<ApiResult<T>>`，每行一个 JSON 对象，解码成功发出 `Success`；单行解码失败发出一次 `Failure(Contract)` 后继续读取；连接或 HTTP 错误发出 `Failure` 并结束流。
2. 上传与下载以 `TransferEndpoint` 声明。上传：multipart（表情包、头像、用户表情、数据导入、插件包、扩展页面上传）与原始字节请求体（文件上传、聊天附件、桌宠皮肤压缩包）。下载：导出包与文件。两类都经 `TransferChannel`：上传从 `Source` 读取，下载向 `Sink` 写入；进度以 `Flow` 发布，结果以 `ApiResult` 返回，可取消。上传响应自身的信封由声明的 `responseEnvelope` 给出，成功应答里的 `success:false`/`valid:false` 转成业务失败；下载不解析响应体。
3. 文件传输令牌（`/api/files/transfers/{token}`）是短时有效、处于 Cookie 鉴权之外的凭证，只由 `TransferChannel` 使用。下载令牌在有效期内可重复使用，支持单段 Range，过期后重新调用下载准备端点换取新地址；上传令牌只能使用一次。
4. 续传：下载从本机已写入数据的长度继续，并以开始时记录的 ETag 确认服务端文件未变，不一致时从头下载；不支持 Range 的下载（导出包）与全部上传在中断后从头开始。
5. 图片与媒体端点以 `ImageEndpoint` 声明。`core:ui` 的 `MediaSource` 有两种形式：会话路径形式（相对当前会话端点的路径与查询）由 feature 从 `ImageEndpoint` 生成，`app/platform/image` 经当前会话加载（§12）；内联形式（字节或 data URI，附内容类型）承载消息内嵌的图片与语音，直接解码。两种形式都交给媒体组件。
6. 服务端长任务（数据迁移、记忆导入、检索调优、插件安装、远程电脑操作）的任务列表与进度显示在所属能力区域的页面中，由该 feature 轮询任务状态或订阅对应实时域，随页面生命周期启停。本机发起的长时传输交给后台执行（§12），进度显示在 `feature:apps:transfer` 的页面与系统通知中。

### 6.7 可达性与连接方式

1. 本地网络访问：应用以 Android 17 及以上为目标平台时，访问局域网地址需要运行时权限 `ACCESS_LOCAL_NETWORK`，未授权的 TCP 连接表现为超时。`LocalNetworkGate`（接口在 `core:session`，实现在 `app/platform/network`）依据系统网络信息判定目标地址是否属于本地网络、是否已授权；系统版本没有该权限时恒为已授权。目标属于本地网络且未授权时，会话进入 `LocalNetworkPermissionRequired`，由应用外壳请求系统授权后重试；隧道桥接在开始配对前同样按系统版本请求 `ACCESS_LOCAL_NETWORK`（无论是否授权均继续配对，已授权时支持同局域网 P2P 直连）。
2. 明文 HTTP：网络安全配置在 base-config 允许明文，是否使用由实例档案决定。`http://` 端点必须在实例编辑页或连接页经用户确认，确认结果存为 `cleartextAcknowledged`；`BackendSessionFactory` 拒绝为未确认的明文端点构建会话，视为编程错误。连接页在输入框失焦或停止输入 5 秒后检测非回环 `http://` 地址，地址框统一通过黄色边框与单句提示呈现明文提醒，提交即视为确认；新建连接弹窗的地址直连页在提示行下方附带单行文字链接引导切换至隧道桥接模式；隧道桥接页简洁说明免暴露端口的虚拟局域网远程连接方式并以可点击链接指向 `MaiPanel-Bridge` 插件仓库（`https://github.com/ChinoKou/MaiPanel-Bridge`）；`localhost` 与 `127.0.0.0/8` 是本机回环地址，不显示提示，也不要求确认。
3. TLS：`TrustPolicy.System` 使用系统证书；`PinnedCertificate` 只信任指定证书指纹。首次连接自签名证书时显示指纹，用户确认后写入实例档案。
4. 连接方式：直连时，目标连接信息就是实例档案的端点。隧道桥接方式通过 `BackendProfile` 的 `connectionType = Bridge` 与 `bridgeConfig` 描述，借助 EasyTier 原生库建立加密隧道与本地转发端口，请求头附带设备密钥签名，认证凭证为宿主机网关按 `(device_id, session_version)` 派生的 `mpbs1.` AEAD 封装设备会话凭证；同时采集节点与链路遥测（路由模式、往返时延、丢包率、本机与对端虚拟地址、UDP/TCP NAT 类型、收发流量与中转节点列表）。`libeasytier_android_jni.so` 不提交至仓库源码树，构建时经 Gradle 属性 `-Pmaipanel.easytierJniLibsDir`、环境变量 `MAIPANEL_EASYTIER_JNILIBS_DIR` 或本机 `local.properties` 指向预编译的多 ABI 目录，由 `:app` 的 `stageEasytierJniLibs*` 任务按架构编入对应分包与通用 APK。`core:session` 负责隧道生命周期与配对后隧道句柄交接，向会话提供本机转发连接信息。

## 7. 服务端领域

### 7.1 领域表

能力归宿决定页面与任务流程放在哪个模块。feature 可以调用任何领域的 contract 声明：跨领域展示数据时直接调用，不依赖另一个 feature。路径模式中的 `**` 匹配零个或多个路径段；端点索引的每个条目只属于表中一行，每个端点的处置以 `EndpointDispositions` 为准。

| 服务端领域（路径） | contract 包 | 通道 | 能力归宿 |
|---|---|---|---|
| 认证与初始化（`/api/webui/` 下的 `auth/**`、`setup/**`、`health`、`version-compatibility`、`ws-token`） | `auth` | HTTP | 握手：`core:session`；ws-token：`core:network`；登录、首次配置向导（施工中占位）、访问令牌管理：`feature:panel:connection` |
| 实时（`/api/webui/ws`） | `realtime` | WebSocket | 通道：`core:network`；各实时域见 §7.2 |
| 本地聊天与聊天流（`/api/chat/**`，适配器策略除外） | `chat` | HTTP、WebSocket `chat` 域 | `feature:apps:chat` |
| 适配器策略（`/api/chat/adapters/**`） | `chat` | HTTP | `feature:apps:plugins`（适配器管理） |
| 表情包与头像（`/api/webui/emoji/**`、`/api/webui/avatar/**`、`/api/webui/user-emojis/**`） | `emoji` | HTTP、multipart、图片 | 表情包库归 `feature:apps:learning`，用户表情与 WebUI 用户头像归 `feature:apps:chat`，头像图片加载归 `app/platform/image` |
| 远程电脑（`/api/webui/computer/**`） | `computer` | HTTP、画面轮询、任务轮询 | `feature:apps:agent` |
| Agent（`/api/webui/agent/**`） | `agent` | HTTP、事件轮询 | `feature:apps:agent` |
| 配置（`/api/webui/config/**`、`/api/webui/mcp/**`） | `config` | HTTP | 主配置归 `feature:apps:bot-settings`，模型配置归 `feature:apps:model-manager`，MaiSaka Prompt 预览归 `feature:apps:reasoning` |
| 模型（`/api/webui/models/**`） | `models` | HTTP | `feature:apps:model-manager` |
| 语料（`/api/webui/` 下的 `expression/**`、`jargon/**`、`person/**`、`learning/**`） | `corpus` | HTTP、multipart | 表达方式、黑话与文本学习归 `feature:apps:learning`，人物基础档案（`person/**`）归 `feature:apps:memory` |
| 数据迁移（`/api/webui/data-transfer/**`） | `datatransfer` | HTTP、multipart、下载、任务轮询 | `feature:apps:transfer` |
| 桌宠皮肤（`/api/webui/desktop-pet/**`） | `desktoppet` | HTTP、原始字节上传 | `feature:apps:resources` |
| 文件（`/api/webui/files/**`、`/api/files/transfers/{token}`） | `files` | HTTP、原始字节、传输令牌 | `feature:apps:transfer`，聊天附件归 `feature:apps:chat` |
| 记忆（`/api/webui/memory/**`） | `memory` | HTTP、multipart、任务轮询、带请求体的 DELETE | `feature:apps:memory` |
| 推理过程（`/api/webui/reasoning-process/**`） | `reasoning` | HTTP | 推理阶段目录、记录检查、工具调用追踪与重放归 `feature:apps:reasoning`；实时活跃上下文快照（`active-context`）归 `feature:apps:chat` |
| 统计（`/api/webui/statistics/**`） | `statistics` | HTTP | 首页 8 张统计卡片归 `feature:panel:home`；待建独立统计看板应用归 `feature:apps:statistics`（按需创建） |
| 系统（`/api/webui/system/**`、`/api/webui/news`、`/api/webui/search/ai/stream`） | `system` | HTTP、NDJSON | 首页服务端存储卡片（`system/local-cache`）、公告（`/api/webui/news`）、实例状态（`system/status`）与更新提示（`system/update-notice/**`）归 `feature:panel:home`；待建重启、重载配置、自更新、缓存清理与 AI 文档搜索归 `feature:apps:system`（按需创建）；聊天流实时观察媒体（`system/maisaka-monitor/media/**`）归 `feature:apps:chat` |
| Bot 账号（`/api/webui/bot-accounts/**`） | `system` | HTTP | 账号管理页面待建，归 `feature:apps:system` |
| 插件（`/api/webui/plugins/**`） | `plugins` | HTTP、multipart、WebSocket 进度 | `feature:apps:plugins`，首页卡片由 `feature:panel:home` 承载 |
| 记忆旧前缀兼容族（`/api/` 下的 `config`、`config/auto_save`、`edge/**`、`episodes/**`、`graph/**`、`import/**`、`memory/**`、`node/**`、`person_profile/**`、`query/**`、`retrieval_tuning/**`、`runtime/**`、`save/**`、`source/**`、`timeline/**`） | 无 | 无 | `Alias`，主端点在 `/api/webui/memory/**`；没有主端点对应的条目按 §2 判定 |
| 配置兼容族（`/api/config/raw`、`/api/config/schema`、`/api/config/schema/bot`） | 无 | 无 | `Alias`，主端点在 `/api/webui/config/**` |
| 非 API 路由（`/maibot_statistics.html`、`/robots.txt`、SPA 回退） | 无 | 无 | `Ignored` |

配置领域包含主配置、模型、Prompt、适配器配置、MCP 与 Bot 账号。`feature:apps:bot-settings` 承载 Bot 主配置，`feature:apps:model-manager` 承载模型配置，插件管理归 `feature:apps:plugins`。MCP、Prompt、适配器配置文件与 Bot 账号按所属领域施工。

麦麦设置的导航是概览一级行、组、页签、页面。三个组的文案为「常用」「全部」「特殊」。概览是与三个组同级的一级可选中行，初始选中概览；点击概览时若当前编辑域有草稿，先走丢失确认并销毁当前域，随后显示只读概览；概览不显示保存胶囊与保存按钮，面包屑只有「概览」。常用组面向日常使用，页签为身份与人格、聊天与回复、记忆与学习、消息与显示、共享组；全部组是一个页签，收纳 schema 中除 `mcp` 外的全部顶层分区；特殊组的页签为源文件编辑，调试、实验性功能、插件只在全部组出现。侧栏按手风琴展开，同时只展开一个组；组行只负责展开与收起，不切换编辑域。只有一个页签的组且该页签有页面行时，组行直接展开页面行，不显示中间的页签行；只有一个页签且该页签没有页面行时，保留该页签行作为可选中入口。多页页签点击只展开与收起页面行，不切换编辑域、不自动选中第一页；单页页签点击直接进入编辑域；页面行点击切换编辑域并选中页面。缩进按概览行与组 0、页签 24dp、页面 48dp 逐层增加，分支子页继续加 24dp；图标只显示在侧栏视觉第二层（depth 1）：常用组与特殊组是页签行，全部组隐藏页签行后直接展开的分区行也属于这一层，概览一级行、组行与更深的页面、分支子页不显示图标；组行、多页页签与分支页面显示展开与收起图标，概览与单页页签没有箭头；选中底色只给概览、当前页签与当前页面，对勾只出现在实际打开的概览、页面与没有页面行的页签上。面包屑从页签或页面路径开始，不再显示一级组文案：常用组显示页签名，全部组显示页面路径，特殊组显示「源文件编辑」，概览显示「概览」。每个页签是一个编辑域，概览不构成编辑域。页面标题取 `uiLabel`、`uiSubLabel`、`uiRootSubLabel` 与 `classDoc`；`uiParent` 生成子分区页面，`uiUseSubTabs` 的对象字段生成子页；有子页的分区在导航里是只负责展开与收起的分支节点，根页面是展开后的第一个子项；页签只有一个顶层分区且该分区是分支时，它的子项提升为页签页面。常用组的身份与人格、聊天与回复、记忆与学习、消息与显示四个页签是组合编辑域：每个页签在目录里只有一个固定页面，页内块、字段组、字段表面与排除表由页面规格声明，不使用 schema 页面树；页面从第一个块直接开始，不渲染页面级标题与说明，页内导航由块标题、折叠块与块状态圆点承担。记忆与学习页只保留启用记忆系统、启用人物画像、启用启发式记忆、启用图片记忆四个记忆开关，其余 `a_memorix` 字段只在全部组编辑；表达与黑话各自保留学习配置，表情包合并为一个卡片并保留六个高频项，其余表情包与清理周期参数只在全部组编辑。聊天与回复页保留回复行为、上下文、回复频率、防抖与引用频率；对话提示词移至身份与人格页，私聊暂停、动态发言、快速反应、状态摘要字符上限与空闲退避只在全部组编辑。身份与人格页保留昵称与别名、人格与表达与对话提示词，人设库与备用表达只在全部组编辑。消息与显示页按「消息过滤与语音」「视觉与图片」「回复加工」组织高频开关与参数（纳入 `voice.enable_asr`、违禁词与正则、画质与大图处理及缓存清理开关、回复后处理开关、分割高频项及错别字开关与纠正引用）；多模态图片数、识图等待时间、图片清理周期与保留天数、打字速度、错别字概率调参、其余分段参数、关键词反应与桌宠只在全部组编辑。因此常用组没有页面行。特例只在 `feature:apps:bot-settings` 的目录规则表声明：全局隐藏字段与分区、标题覆写、按页签的隐藏字段与标题覆写；隐藏字段只影响所属页签，共享组三个字段在记忆组合页的排除表里写明，只在共享组页签编辑。规则、生成过程与前端对照见 `docs/development/maibot-frontend-display-rules.md`。树中不使用横向页签。

### 7.2 实时域

| 域 | 形式 | 能力归宿 |
|---|---|---|
| `system` | 连接建立时下发 `ready` | `core:network`（诊断事件；连接就绪以 WebSocket 建立为准） |
| `chat` | 打开与关闭会话、发送消息、修改昵称的 `call` 和事件推送 | `feature:apps:chat` |
| `logs` | 订阅：快照 + 日志条目 | `feature:apps:logs` |
| `plugin_progress` | 订阅安装与更新进度 | `feature:apps:plugins` |
| `plugin_runtime` | 订阅插件装载状态变更信号 | `feature:apps:plugins`（刷新运行时信息与扩展页面注册表） |
| `maisaka_monitor` | 订阅 + `call`（历史加载），增量编码 | `feature:apps:chat` |

日志页提供跟随、筛选、清屏和回放。通知设置由应用设置管理。日志页的本机管理入口携带实例和筛选条件，存储空间页面提供导出和删除。

### 7.3 插件扩展

1. `feature:apps:plugins` 读取扩展页面注册表，收到 `plugin_runtime` 信号时刷新。每个扩展页面作为动态模块进入首页与“全部应用”页（§10.2）。注册表声明的协议版本或能力超出客户端支持范围时，该页面显示不可用及原因。
2. 服务端下发声明式 WebUINode 树（布局、文本、统计、进度、图片、表格、图表、分页与输入控件），附带 query 与 action 绑定、确认与轮询设置。插件应用用 `core:ui` 与 `core:form` 原生渲染并执行绑定。
3. 自定义页面的 HTML 文档由会话原生获取，放进沙箱网页宿主（§9.3）。页面与原生之间只有一条消息通道，插件应用在该通道上实现扩展 SDK 的 query、action、upload、navigate，遵守服务端规定的并发、超时与上传类型限制。
4. 插件应用渲染配置页运行时组件（二维码、状态、动作），并向 `feature:panel:home` 的卡片宿主提供首页卡片内容（文本、对象或对象数组）。

### 7.4 接口能力归宿

1. `Typed` 端点的归宿是 §7.1 指定 feature 中的页面或任务流程。
2. `Alias` 端点在客户端统一调用对应的 `Typed` 主端点；`Ignored` 端点不建立类型化声明。

## 8. 本地数据

全部本机持久化统一收口到应用私有目录下的单个 SQLite 数据库 `maipanel.db`（`Context.getDatabasePath("maipanel.db")`），由 `:core:data` 基于 AndroidX Room 3 与 `androidx.sqlite:sqlite-bundled` 统一管理；`:core:data` 以 KMP 双目标（Android 与 JVM，共用 `jvmCommonMain` 源码）分别对接各自平台的 `RoomDatabase.Builder` 与原生 SQLite 运行时。`AndroidManifest.xml` 关闭自动云备份（`android:allowBackup="false"`）。

### 8.1 数据库引擎与并发模型

1. **连接池与 WAL**：生产文件库通过 Room 3 配置 `WRITE_AHEAD_LOGGING` 与多连接池（单写连接加有界只读连接池），并经包装驱动为每条底层连接统一开启 `PRAGMA foreign_keys = ON`、`PRAGMA busy_timeout = 5000` 与 `PRAGMA temp_store = MEMORY`。由多条查询组成的读取（例如总数加分页）包裹在 `withReadTransaction` 内以保持快照一致。纯 JVM 内存库使用单连接池运行，并发与 WAL 测试使用临时文件库。
2. **响应式更新**：Room `InvalidationTracker` 驱动各仓储的 `Flow` 订阅；面板日志与实时日志另维护修订号或内存快照以配合异步批量写入。
3. **崩溃写库保护**：未捕获异常回调通过 `tryInsertCrashBlocking` 以短超时（200ms）写入 `panel_logs_entries`（`is_crash = 1`）。数据库已完成首次建库并打开时，使用独立短连接设置 `PRAGMA busy_timeout = 200` 与 `BEGIN IMMEDIATE` 直接写入，写锁被占用时立刻放弃写库、不阻塞进程退出；数据库尚未首次打开时，在同超时窗口内经 Room 完成初始化并写入。
4. **空间整理**：`vacuum()` 在独占写连接上执行 `PRAGMA wal_checkpoint(TRUNCATE)`、`VACUUM` 与检查点截断以回收物理存储空间。

### 8.2 数据表与仓储

所有数据表采用 `<domain>_<module>_<content>` 三段式命名，与 `:core:data` 的 `panel/`、`apps/`、`storage/` 目录结构一致；模块配置采用各自独立的强类型列配置表。

| 表名 | 所属仓储 | 作用域 | 说明 |
|---|---|---|---|
| `panel_connection_profiles` | `ProfileStore` | 设备全局 | 实例档案、`ServerEndpoint`、证书指纹与可选 `access_token` |
| `panel_settings_general` | `PreferencesStore` | 设备全局 | 单行表（`singleton_id = 1`），保存当前实例外键（`ON DELETE SET NULL`）、主题模式、主题风格、动态色彩、后台保活、应用内通知横幅开关以及自动更新偏好（自动检查开关、订阅通道、忽略版本号与上次检查时间戳） |
| `panel_home_layout` | `PreferencesStore` | 设备全局 | 单行表（`singleton_id = 1`），保存首页应用顺序、隐藏应用、小组件顺序、隐藏小组件、底栏挂载清单与自定义标记 |
| `panel_settings_storage_policies` | `PreferencesStore` | 设备全局 | 按 `domain_id` 存储各存储域开关、保留天数与最大条数（初始为空表，读侧按调用方默认值回退） |
| `panel_settings_notification_channels` | `PreferencesStore` | 设备全局 | 按 `channel_id` 存储通知渠道开关（初始为空表，读侧按调用方 `defaultEnabled` 回退） |
| `panel_settings_background_subscriptions` | `PreferencesStore` | 设备全局 | 按 `subscription_id` 存储各应用模块的后台持续事件订阅开关（初始为空表，读侧按调用方 `defaultEnabled` 回退） |
| `panel_settings_update_mirrors` | `UpdateMirrorStore` | 设备全局 | 存储 GitHub Release 更新检查与下载源（建库与迁移时预置官方直连与内建 HTTPS 镜像目录，支持自定义增删改、启停、排序与重置默认） |
| `panel_home_notifications` | `NotificationInboxStore` | 设备全局 / 实例可选 | 统一本地通知收件箱（含 `target_args_json` 启动参数快照）；绑定 `profile_id` 的行随实例外键 `ON DELETE CASCADE` 自动清理 |
| `panel_logs_entries` | `PanelLogStore` | 设备全局 | 脱敏面板运行日志与未捕获异常（`is_crash = 1`），常规日志经有界异步队列批量落盘 |
| `panel_logs_config` | `PanelLogsConfigStore` | 设备全局 | 单行强类型配置表（`singleton_id = 1`），保存面板日志最低等级、折行方式、字号与行距 |
| `app_logs_entries` | `AppLogStore` | 按实例隔离 | 麦麦实例实时推送与回放快照日志；高频实时推送先更新内存流并经短时间窗（50ms / 64 条）批量落盘；绑定 `profile_id` 外键 `ON DELETE CASCADE` |
| `app_logs_config` | `AppLogsConfigStore` | 设备全局 | 单行强类型配置表（`singleton_id = 1`），保存实时日志筛选、隐藏模块、排版、回放条数与时间范围筛选参数（`Custom` 固定区间仅驻留当前页面会话，不写入配置表） |
| `app_chat_messages` | `AppChatMessageStore` | 按实例隔离 | 麦麦聊天消息与富媒体段 JSON（超过 32 KB 的图片、表情与语音字节存放在实例私有目录 `filesDir/app_media/<profileId>/`，表内仅保存本地引用键）；经短时间窗合批落盘；绑定 `profile_id` 外键 `ON DELETE CASCADE` |
| `app_chat_virtual_tabs` | `AppChatConfigStore` | 按实例隔离 | 麦麦聊天创建的虚拟身份会话标签页配置（平台、人物 ID、群组信息与名称）；绑定 `profile_id` 外键 `ON DELETE CASCADE` |
| `app_chat_config` | `AppChatConfigStore` | 设备全局 | 单行强类型配置表（`singleton_id = 1`），保存聊天默认昵称、通知隐藏预览开关、头像加载开关、用户头像版本号、聊天与实时观察后台缺口提示隐藏状态，以及观察规划卡片默认展开、观察历史分页大小与隐藏观察徽章集合 |
| `app_chat_observe_events` | `AppChatObserveEventStore` | 按实例隔离 | 麦麦聊天流实时观察与分页历史事件；同一 `(session_id, run_id, cycle_id)` 的 `planner.progress` / `planner.finalized` 按 `dedup_key` 原地覆盖更新且防止旧进度回滚；绑定 `profile_id` 外键 `ON DELETE CASCADE` |
| `app_reasoning_config` | `AppReasoningConfigStore` | 设备全局 | 单行强类型配置表（`singleton_id = 1`），保存推理记录导出昵称匿名化开关 |
| `app_learning_config` | `AppLearningConfigStore` | 设备全局 | 单行强类型配置表（`singleton_id = 1`），保存学习应用上次所在分域以及表达、黑话与表情包的排序、筛选与分页偏好 |
| `app_memory_config` | `AppMemoryConfigStore` | 设备全局 | 单行强类型配置表（`singleton_id = 1`），保存长期记忆应用上次所在视角、记录检索条数与非活跃开关、时间线范围与分页大小、图谱节点上限与视图模式、搜图阈值及调优 TOML 展示偏好 |

1. 界面语言由系统的按应用语言设置保存，不进入 `PreferencesStore`。
2. `StorageDomainRegistry` 统一管理已注册的结构化存储域（`panel_logs`、`panel_notifications`、`app_logs`、`app_chat`、`app_chat_observe` 及后续按需新增的存储域），共享 `MaiPanelDatabase` 提供整库占用字节数统计、分页检索、按序号删除、保留策略裁剪、纯文本导出、单域清空与全库 `VACUUM`。
3. 删除实例档案时在单个数据库事务内删除 `panel_connection_profiles` 行，由外键自动级联清理 `app_logs_entries`、`app_chat_messages`、`app_chat_virtual_tabs`、`app_chat_observe_events` 与 `panel_home_notifications` 中该实例的数据并将 `panel_settings_general.current_profile_id` 置空，同时通知内存缓存、聊天私有媒体文件目录与各后台采集器释放状态。

### 8.3 Schema 版本与迁移协议

1. Schema 定义以 Room `@Entity` 声明与 `core/data/schemas/` 下导出的 JSON 快照为准，当前期望版本定义在 `MaiPanelMigrations.CURRENT_VERSION`。
2. **版本判定与快速失败**：
   - Room 仅按 `MaiPanelMigrations.ALL_MIGRATIONS` 中的连续顺序迁移链升级，禁止启用任何破坏性重建（`fallbackToDestructiveMigration`）。
   - 版本号高于当前代码或缺少迁移路径时立即抛出异常终止打开，不做静默降级或自动重建。
   - 底层 SQLite 文件损坏直接透传异常，不提供自动删库自愈。
3. **迁移防线**：`MaiPanelMigrations.validateChain` 在打开数据库时校验迁移链连续无断层；`:core:data:pureJvmTest` 验证全部十九张表初始化、连续顺序迁移链、外键级联、WAL 并发读写与取消归还、崩溃短超时保护、降级版本拒绝以及 `VACUUM`。

## 9. 安全边界

### 9.1 凭证

1. `Secret`（`core:common` 的 `security` 包）表示一切凭证，`toString()` 输出掩码，序列化器写出原值，防止凭证写入日志或普通界面状态（R5）。
2. 保存实例必须提供访问凭证，凭证保存在应用私有目录数据库 `panel_connection_profiles.access_token` 中：地址直连保存访问令牌，编辑已有直连实例时留空令牌输入框保持原有已保存令牌不变；隧道桥接仅保存宿主机网关签发的 `mpbs1.` AEAD 封装设备会话凭证，禁止将宿主机明文令牌直接写入本机数据库。
3. 日志一律经 `core:common` 的 `Logger`：不写 Token、Cookie 与消息正文；请求日志只记录方法、路径模板、状态码与耗时；未捕获异常记录仅保留异常类型链路与调用帧，剥离异常消息原文。

### 9.2 界面中的凭证

1. 两类页面允许凭证出现在界面状态中：连接输入（新建或更新令牌时支持明文切换，已保存的令牌只以“已保存”摘要提示而不回显原文，连接成功后清理输入缓冲）与凭证展示（`CredentialReveal`，如新生成的访问令牌）。凭证展示由 `ConnectionMaintenanceHost` 挂在实例编辑页之上，关闭或确认后清理。复制凭证时剪贴板内容标记为敏感（Android 13 及以上）。
2. 麦麦设置读取整棵配置树（`BotConfigDto.config`），其中包含 MCP 与插件分区的凭证字段。这些值只随响应进入内存：不写入日志、不写入普通界面状态、不落本地存储；界面按 schema 的密码控件呈现，保存时按用户输入替换。
3. 配置编辑页允许在界面中输入新密钥，已保存的密钥不得显示原值；密码输入留在 ViewModel，界面状态、表单投影与日志不含密钥。提供商摘要、模型摘要、任务摘要与联网服务摘要只给出“有密钥/无密钥”。源文件编辑整页替换页面内容并显示整份 TOML 原文，保存前展示整份差异并要求风险确认，它是删除配置键的唯一通道。

### 9.3 网页宿主

1. 沙箱网页宿主（`app/platform/webview`）使用独立的 WebView profile，不与其他网页共享 Cookie 与存储。
2. 禁止 file、content、intent scheme；JS bridge 只有白名单内的一条消息通道。
3. 页面没有网络访问：宿主拦截并拒绝全部网络请求，页面所需的数据只经消息通道获得。
4. 永不注入 `maibot_session` 或任何 WebUI 凭证。

## 10. 导航与应用外壳

### 10.1 应用状态

应用外壳按 `SessionState` 显示页面：未连接时显示连接页；`Connecting` 在连接页内以目标实例卡片外框环绕高亮表达进度，并将该卡片右侧操作切换为可随时点击的「取消」按钮（通过 `SessionController.cancelConnection` 立即中止在途网络请求与远程隧道等待并回到空闲态）；`LocalNetworkPermissionRequired`、`Unreachable`、`NotMaiBot`、`Incompatible` 与 `NeedsLogin` 的说明和可执行操作都以紧凑下沉子卡片显示在连接页对应实例卡片内（整卡保持红色外框，能明确归类到地址或令牌的失败在对应输入框边缘附加红色呼吸动效；无需用户操作的常规失败在 5 秒后自动收起，证书确认、本地网络授权与限流倒计时保持显示直至处理完成）；`SetupRequired` 显示首次配置向导（当前为施工中占位页面）；`Ready` 显示主界面。登录成功与退出登录使用对称的浮现与收起转场，让主界面内容和导航栏平滑覆盖或退回连接页。冷启动时查询全局唯一的 `autoLogin` 实例，存在且具备访问令牌时自动连接，否则停留在连接页。未登录状态下，连接页顶栏提供应用菜单及带未读角标的通知中心入口，用户可访问面板设置、本机存储、通知中心与关于页；此时左侧应用菜单隐藏实例管理条目。连接页顶部居中展示静态麦麦形象与「连接到 MaiBot」标题，下方依次为固定高度的单槽「自动登录」凹槽接纳区与「实例列表」区（标题旁显示实例数量，右上角提供「多选」与「新建」按钮，多选态切换为「完成」与所选计数/危险删除操作）：点击「新建」弹出对话框配置地址直连或隧道桥接参数（直连与桥接均要求填写访问令牌方可保存，底部提供「保存」与「保存并登录」两项操作；隧道桥接提供扫码主操作与同行粘贴配对码输入，展示配对视觉卡片并在「保存并登录」时复用已建立的隧道）；已保存实例卡片支持整卡长按拖拽实现列表内排序持久化（写入 `panel_connection_profiles.sort_order`）及跨区拖入或移出自动登录槽位，支持左滑露出右侧删除按钮，收起态右侧提供「登录」按钮与折叠箭头，点击主体原地展开编辑并在展开区右下角统一提供「保存」与「保存并登录」。连接失败停留在连接页并显示对应错误。

设置读取有明确的三态：`Loading`、`Ready` 与 `Failed`。`Loading` 时只显示 `MaiStartupTheme` 提供的中性启动外观，主题风格取默认值、明暗跟随系统，不显示看似已完成初始化的主界面；读取完成后才按读到的设置创建内容主题，因此保存原版或千禧设置时第一帧业务内容即使用对应风格。读取失败显示可重试的启动错误页，重试成功后进入主界面。

### 10.2 主界面与模块目录

首页（`feature:panel:home`）是主界面的起始目的地。顶层目的地由首页与已固定到导航栏的应用组成：首页固定在最前，其他入口按保存顺序排列在后。未挂载的应用按普通页面打开，系统返回与顶部返回遵循同一离场确认流程；已挂载的应用作为顶层根页面切换，根部不显示顶栏返回箭头，只在内部二级页显示页内返回。首页提供应用菜单、全局搜索与通知入口。

首页的顶部行（菜单、标题、隧道桥接状态胶囊、搜索、通知）在网格之外：当当前实例采用隧道桥接时，顶栏标题旁展示紧凑的 EasyTier 胶囊（呈现路由类型与往返时延，适配 360dp 窄屏），点击弹出 `EasyTierNetworkDialog` 展示本机与对端虚拟地址、UDP/TCP NAT 类型、信号强度、丢包率、收发流量与中转节点列表。网格里依次是顶部实例总览卡、固定抽屉卡、可动小组件与底部的"编辑小组件"入口，随该网格滚动；内容区在宽窗口居中，单列时最宽 840dp、双列时最宽 1200dp。底部的"编辑小组件"入口是内容区居中一行文字，文字前有一个小图标，没有卡片外框与说明文字，可点击区域不小于 48dp。顶部实例总览卡整合实例身份、Core 版本、兼容结论、实时运行状态与链路遥测：头部展示实例名称、Core 版本、兼容结论以及运行状态呼吸灯与标签，点击主体打开实例切换（版本与兼容结论没有二级页面、没有下拉图标，也不新增返回记录）；中段凹槽仪表块按秒推进运行时长与启动时间并在下方呈现记忆与视觉子系统的开关状态（停止运行时状态灯退回静态，系统关闭动画时直接呈现终态）；底部以两行紧凑遥测展示 HTTP 健康探测脉冲与统一 WebSocket 通道状态（直连与桥接模式均呈现双轨道），两条胶囊轨道左右起止宽度一致：第一行 HTTP 在首页可见且会话就绪时每 3 秒用 `health` 探测一次，单次超时上限 3 秒，任意一次失败即判定不可达并清除旧时延，失败按 1、2、3 秒快速重试，身份不是 MaiBot WebUI 时单独标明；可达时在轨道起点闪烁并发出向右衰减的脉冲光带与往返时延读数，不可达与身份不符时停止脉冲并分别以红、黄色静止标记提示。第二行 WebSocket 展示 `RealtimeCoordinator` 的连接阶段（已连接、连接中、重连中、已暂停、未授权或未连接）：已连接时整条轨道常亮并呈现去程与返程两道相反方向的连续循环光束，收到推送入站帧时轨道亮度轻微上浮，握手或重连时转为往返扫描光带，并在断开、重连或暂停时提供独立的键帽重连按钮。小组件在网格之外准备，由宿主统一外框，详见本节末尾的小组件注册表。抽屉卡是固定卡片，内部用非惰性的行与列排布应用格：可见应用取容量内的前若干项，末尾是"更多"格；抽屉卡不进入小组件顺序与显示配置，不能隐藏或移动。容量是"列数乘二减一"，只计应用格，"更多"格不计入容量；5 列时 9 个应用加"更多"正好两行，4 列时 7 个应用加"更多"正好两行。列数按窗口宽度与字号缩放（宽度不小于 360dp 且字号缩放不超过 1.3 时 5 列，否则 4 列）。列数装不下的应用在"全部应用"页标为"未显示在首页"，"更多"格打开该页。

各 feature 通过 Hilt 提供 `PanelApplication`。`panelApplication` 将带有稳定标识、标题、图标、关键词、默认排序、`defaultNavPinned` 标记以及可选关联存储域标识（`storageDomainId`）的 `ModuleDescriptor` 与页面内容一起注册，并统一绑定 `AppDestination(id)` 入口，无需在 `core:navigation` 新增应用 `.kt` 文件；应用内部多子页通过 `MaiPageHost` 承接。应用外壳据此安装统一分发器并向首页、目录、导航和搜索提供同一集合，并根据当前入口是否属于顶层目的地决定向应用根页面传入可空 `onBack` 回调（顶层根页面传入空值，未挂载打开时传入 `goBack`）；当目标应用因模块裁剪或 KSP 丢失未注册时，宿主呈现兜底不可用页而不崩溃。应用标识与入口均须唯一。首页由 `HomeModule` 描述。

应用注册、分组与默认顺序归 `core.navigation.apps`。`AppDestination(appId, args)` 支持在跨应用跳转或点击通知时携带初始定位参数，宿主在组合树中通过 `LocalAppLaunchArgs` 向下透传，应用页通过 `ConsumeAppLaunchArgsEffect` 消费并经 `MaiNavigator.clearLaunchArgs` 清理一次性启动参数。系统状态栏通知、应用内顶部横幅与首页通知中心共用 `LocalNotificationTargetHandler` 与 `ApplicationNotificationTarget`（含应用标识、来源实例标识、可选 `args` 与可选 `systemRoute`）：来源为当前实例且会话处于 `Ready` 时经 `resolveNotification` 立即直达目标应用并透传参数；来源实例已删除时弹窗提示；来源为其他实例或当前会话未就绪时弹出包含「取消」与「切换并打开」两个操作的确认框，确认后先通过活跃页面离场守卫，登记待跳转目标并经 `SessionController.selectProfile` 切往来源实例，自动登录进入 `Ready` 后自动直达目标页面，需要手动登录则在连接页顶部展示待跳转提示条并在登录成功后自动直达。`feature:panel:settings` 统一汇总所有已注册存储域与面板日志，并负责全部保留策略、按条删除、导出、清空与空间整理（`VACUUM`）；`feature:apps:chat` 注册 `app_chat` 与 `app_chat_observe` 两个存储域与两个独立后台订阅开关，`feature:apps:logs` 注册 `app_logs` 存储域，均可直达统一存储页中的对应 `domainId`；`feature:apps:memory` 注册 `app_memory_tasks` 通知渠道用于导入与检索调优任务的终态提醒，不注册本机存储域与后台持续订阅；`feature:apps:reasoning` 与 `feature:apps:learning` 不注册本机存储域、后台采集器与通知渠道。

导航快捷入口按稳定应用标识保存，首页固定，其他入口最多四项。未自定义时按模块声明顺序（`ModuleDescriptor.defaultOrder` 与 `core:navigation` 的 `AppDefaultOrder`）自动挂载 `defaultNavPinned = true` 的可固定应用（当前默认顺序为 `maibot-settings`、`model-config`、`chat`、`logs`、`reasoning`、`learning`、`memory`，其中 `chat` 与 `logs` 默认固定在导航栏，依次位于第 2 位与第 3 位，其余项默认不固定），自定义后按保存顺序读取有效标识并去重。手机底栏在顶层根页面常驻，展示首页与固定应用并高亮当前顶层；宽屏侧栏在内容区左侧常驻，依次列出首页、固定应用与“全部应用”入口，普通二级页面在右侧内容区切换、侧栏保持原位。首页全局搜索汇总已装配 `ModuleDescriptor`、各模块登记的 `GlobalSearchSource` 与已保存实例档案 `BackendProfile`。

首页小组件以 Hilt multibinding 提供：每张小组件有稳定标识、标题、可选的图标、默认顺序、默认添加状态与一个准备函数，准备函数接收首页可交互状态与该卡片是否在视口内，返回是否可见、标题行动作槽、状态槽与正文槽（`HomeCard`、`HomeCardScope`、`HomeCardPresentation`）。外框、标题行与内边距由 `core:ui` 的 `HomeCardHost` 统一创建，提供方只给内容槽；单列时小组件占内容区整行，双列时按保存顺序流入两列，宽度由宿主统一。首页在惰性网格之外逐张执行准备函数（`rememberPreparedHomeCards`），只有可见的项目成为网格项，条件不满足时没有空外框与额外行距。注册表固定为更新提示、统计总览（内置总览与 Prompt 缓存切换）、模型用量（内置分布与明细切换）、用量趋势（内置请求折线图、Token 柱状图与费用柱状图切换，共用 24 小时、7 天与 30 天时间范围）、服务端存储与公告，共六项；默认添加前五项（更新提示无可用更新时自动隐去），公告可在"编辑小组件"面板按需加入。顺序与添加状态在"编辑小组件"面板调整，写入立即生效，面板不出现应用条目。应用的管理入口是"全部应用"页，由首页"更多"格与 wide 宽度侧导航的末行打开；两类入口互不复用。顶部实例总览卡已承载实例身份、运行态与链路遥测，实例主体打开实例切换；兼容说明不注册为独立小组件。

首页支持下拉刷新：网格在 `MaiHomeTemplate` 的刷新容器里，手势到达触发距离后松手，页面把刷新计数加一并重新读取运行信息与更新提示，已添加的小组件按住 `HomeCardScope.refreshToken` 的变化重新取数。各卡片的 ViewModel 按刷新计数只处理一次，跳过一次性的内存缓存；同一份共享来源的并发读取仍由来源合并成一次请求。刷新期间标题区以外不显示额外页面，指示器由设计系统的 `MaiPullToRefresh` 以旋转指示器呈现。

| 分组 | 能力区域 | 主要页面 |
|---|---|---|
| 运行 | `feature:apps:system` | 运行状态、重启与重载配置、自更新与更新历史、本地缓存清理、AI 文档搜索（按需创建） |
| 运行 | `feature:apps:reasoning` | 推理过程记录检查、工具调用正反追踪、HTML 沙箱快照与推理重放工作台 |
| 运行 | `feature:apps:logs` | 实时日志、筛选与跟随、本地历史回看与导出 |
| 运行 | `feature:apps:statistics` | 统计看板、详细统计、模型用量、任务用量（按需创建） |
| 配置 | `feature:apps:bot-settings` | Bot 配置、共享组与源文件编辑 |
| 配置 | `feature:apps:model-manager` | 模型提供商与模型、任务模型分配、模型配置版本与联网服务 |
| 扩展 | `feature:apps:plugins` | 已安装插件、插件市场、安装更新卸载与进度、插件配置、运行时组件与命令、适配器管理、市场来源、扩展页面 |
| 数据 | `feature:apps:learning` | 表达方式管理、滑动快速审核与 AI 审核日志、表达聚类与向量库、旧库迁移、黑话管理与导入导出、长文自动学习、表情包库与缩略图缓存 |
| 数据 | `feature:apps:memory` | 记录检索、聚合查询与结构化事实账本、人物画像与基础人物档案、记忆流时间线、图片记忆、交互式知识图谱、记忆导入与记忆包、内容修正、状态维护与 V5 生命周期、情景记忆、自动反馈纠错、检索调优、两阶段抹除与运行态诊断 |
| 数据 | `feature:apps:resources` | 桌宠皮肤（按需创建） |
| 数据 | `feature:apps:transfer` | 文件管理、文件传输、数据导出与导入 |
| 交互 | `feature:apps:chat` | 互动聊天室（默认内联实时思考与工具反馈）、外部聊天流实时观察（统计、活跃上下文与子代理）、聊天流管理（发言频率、私聊回复暂停、学习开关、会话提示词、适配器策略）、用户表情 |
| 交互 | `feature:apps:agent` | Agent 对话、远程电脑桌面 |

“全部应用”提供全部、首页排序与导航排序三个页签，共享同一份草稿与右上角保存状态胶囊。全部应用页默认顺序、未自定义首页抽屉顺序与默认导航栏候选顺序统一由 `AppDefaultOrder` 给出（当前顺序为麦麦设置、模型管理、麦麦聊天、实时日志、推理过程、学习、长期记忆），其中 `defaultNavPinned = true` 的条目（麦麦聊天与实时日志）构成默认底栏固定集合，未列入该表的后续新应用按分组与本地化标题接续。在全部页点击条目卡片打开对应应用，卡片开关直接调整首页显示与导航栏固定，调整与排序均在点击右上角保存后生效，切换页签不触发保存提示，离开应用目录前对未保存改动走统一离场确认。

面板固定底座位于 `feature/panel/`：`feature:panel:home` 提供首页、服务端存储与统计卡片、应用目录、小组件管理与双页签通知中心（本机通知收件箱与官方公告/更新提示）；`feature:panel:settings` 提供外观、语言、实时连接与后台保活、通知、本机存储、关于、开源许可及关于页下的开发者工具（面板日志、诊断测试与异常触发二级页）；`feature:panel:connection` 提供连接、登录、配置向导与服务器维护。麦麦设置、模型管理、麦麦聊天、实时日志、推理过程、学习与长期记忆位于 `feature/apps/`，各自注册 `PanelApplication`，应用标识分别为 `maibot-settings`、`model-config`、`chat`、`logs`、`reasoning`、`learning` 与 `memory`。

应用菜单由外壳的左侧抽屉提供，主界面包含面板设置、实例管理（实例列表）、存储空间与关于 MaiPanel 四项，并在底部提供退出登录；未登录状态下隐藏实例管理条目，保留面板设置、存储空间与关于 MaiPanel。面板日志与崩溃与异常触发收敛于关于页中的「开发者工具」入口。抽屉从内容区左侧推入，宽度取 `min(280dp, 窗口宽度的 3/4)`，外部遮罩区域始终保留并可点击关闭；菜单打开时系统返回只关闭菜单。抽屉不响应滑动手势，只能经根页面顶部行的菜单按钮打开；首页顶部行最左是菜单按钮，连接流程根页面的顶栏同样提供菜单入口与通知中心入口。面板设置页以统一平铺列表呈现外观、语言、实时连接与后台保活、通知设置四项配置入口，不设分区标题，也不重复存储空间、实例管理与关于入口。compact 宽度的普通二级页面占满内容区域，只提供返回，不显示底栏与抽屉；wide 宽度侧导航常驻，二级页面在右侧内容区切换。顶层根页面显示主导航。未经验证提示条在兼容结论为未经验证时出现在内容区上方并消费状态栏间距，结论恢复后消失。

### 10.3 导航实现

1. 导航使用 Navigation 3。系统区、连接、首页、设置等区域键通过 `Destination` 定义在 `core:navigation`，独立应用复用共享的 `AppDestination(appId)`，并在模块 DI 中通过 `panelApplication(...)` 登记元数据与条目安装器；模块不可用或缺少构建产物时，壳层渲染 `UnavailableModuleScreen` 保护现场。应用内二级页面在内部使用 `MaiPageHost` 配合状态键与 `BackHandler` 管理。全部顶层键通过 kotlinx.serialization 保存和恢复。
2. 每个 feature 以 Hilt multibinding 提供 entry builder，类型是 `core:navigation` 定义的 `EntryInstaller`（`fun interface`，唯一方法接收 `EntryProviderScope<NavKey>`），`:app` 汇总后交给 `NavDisplay`。feature 用 `core:navigation` 的注册函数声明条目与窗格、浮层 metadata，不直接构造 metadata。
3. 主界面以首页为起点，每个顶层目的地持有各自独立的 back stack；顶层清单由首页与固定快捷入口组成，卸载顶层时从当前顶层列表移除并在需要时退回首页。`NavigationLeaveEffect` 向当前导航器（`TopLevelNavigation` 或 `SimpleNavigation`）注册活跃条目的离场守卫：`goBack`（底层无浮层时）、`popToStart`、`select`、`selectRoot`、跳转到非浮层目标的 `navigate` 以及宿主发起的离开动作（如退出登录）都会先询问守卫；存在未保存草稿或进行中提交时保留在当前界面等待用户确认放弃后再执行原定导航目标。`currentEntry` 标识当前页面，浮层使用 `OverlayDestination` 与 `BottomSheetDestination`，相同的底部面板在收起动画期间不接受重复打开。底部面板的场景策略位于 `core:navigation`（`MaiOverlays.bottomSheet`）；外壳经 `BottomSheetAppearance` 与 `SidePanelAppearance` 提供主题外观，窄窗口使用底部面板，宽窗口使用右侧面板。
4. ViewModel 经 ViewModelStore entry decorator 绑定到 NavEntry。
5. 导航状态以实例档案 id 为 key 保存，切换实例时全部 back stack 重建，同一实例在进程重建后恢复导航位置；entry 级 ViewModel 的存储由会话作用域持有，会话 id 改变时清除，旧会话的状态不会进入新会话；存储由 Activity 级持有者按会话 id 提供，跨 Activity 重建存活。连接流程例外：登录页的导航与 ViewModel 使用固定作用域，不随当前实例或会话 id 重建，避免首次保存实例与登录握手期间清除进行中的提交。
6. `MaiNavDisplay` 统一承载连接与主界面导航。compact 宽度的二级页面占满内容区，wide 宽度的导航常驻。菜单、对话框和面板优先关闭，顶部返回与系统返回遵循同一离场确认。转场策略见 §11.4 第 7 条。

## 11. 界面架构

### 11.1 页面结构

```mermaid
flowchart LR
    Route["XxxRoute<br/>取得 ViewModel，收集状态"] --> Screen["XxxScreen<br/>无状态：UiState + 回调"]
    Screen --> Components[组件]
    Route --> ViewModel["XxxViewModel<br/>StateFlow&lt;XxxUiState&gt;"]
    ViewModel --> Repository["Repository<br/>feature 领域层"]
    Repository --> Session["core:session<br/>BackendSession.api()"]
```

1. Route 用 `hiltViewModel()` 取得 ViewModel，按生命周期收集 `StateFlow<UiState>`。Screen 不持有 ViewModel，预览与测试直接传入 UiState。
2. 一次性结果（导航、提示）写入 UiState，页面处理后通知 ViewModel 清除。
3. Repository 调用 contract 声明，把 DTO 映射为领域模型；ViewModel 只依赖 Repository，用可测试的纯函数把领域模型映射为页面显示数据。
4. UiState 中不出现 contract DTO、`Secret` 与网络类型。
5. 页面先呈现用户当前要做的事，再呈现服务端的字段结构；复杂数据按摘要、列表、详情逐级展开。

### 11.2 页面骨架

页面直接组合 `MaiScaffold` 与下表的轻量骨架组件。骨架组件由 `core:ui` 提供，只负责布局与通用交互；内容与业务文案由 feature 提供。移动端界面设计原则与按意图选用组件的完整索引见 `docs/construction/ui-design-guide.md`。

| 骨架组件 | 结构 | 宽窗口 | 典型页面 |
|---|---|---|---|
| `MaiHomeTemplate` | 顶部行在网格之外（含桥接态 EasyTier 胶囊）；顶部实例总览卡、固定抽屉卡、小组件与居中文字的"编辑小组件"入口的单个惰性网格，宽内容区为双列瀑布流 | 内容居中，单列最宽 840dp、双列最宽 1200dp | 首页 |
| `MaiMonitorTemplate` | 顶栏、可选筛选条与实时流主内容区 | 页面按需在内容槽内组织宽屏分栏 | 通用实时监控、聊天观察、聊天侧栏 |
| `MaiLogMonitorScaffold` | 示波屏日志列表、被动跟底与回底浮钮、顶部更早记录加载锚点保持、详情浮层或右侧栏 | 示波屏与详情双栏并排 | 实时日志、面板日志 |
| `MaiDetailTemplate` | 对象摘要、分组内容、主要操作 | 作为详情窗格 | 对象详情 |
| `MaiEditorContent` / `MaiEditorTemplate` | 字段或文本编辑、草稿、与服务端基线的差异、保存状态 | 编辑区与差异或预览并排 | 麦麦设置、文本配置编辑 |
| `MaiEditorSheet` | 自适应编辑与筛选浮层，支持未保存脏态放弃确认与键盘避让 | 从右侧滑入，窄窗口为可拖拽底部面板 | 日志筛选排版、任务详情、观察辅助面板、联网服务编辑 |

1. 每个页面有一个主要操作，放在底部可达区域或固定操作栏；次要操作进入上下文菜单或详情窗格。
2. 编辑页面的保存、应用、取消位置固定。
3. 筛选、排序与搜索栏可以随内容滚动，当前筛选状态始终可见。
4. 底部面板有半展开与全展开两种状态，切换时不丢失选择。
5. 重要操作不只通过滑动手势提供。
6. 麦麦设置页使用 `core:ui` 的 `MaiEditorContent`：编辑内容只提供编辑区、差异与提交反馈，标题栏、概览一级行、组与页签导航、保存与刷新由页面提供一份。高级设置开关只对图形编辑域显示，放在页内顶部，开关组按内容宽度排在行末，与导航入口之间是可伸缩的间距；开关组不撑满整行，也不与顶栏的保存按钮贴在一起。组合编辑域不显示全局高级开关，规格声明的字段全部渲染，低频参数用折叠块表达，本地校验包含高级字段；组合页从第一个块直接开始，不渲染页面级标题与说明，块状态用圆点表示：未保存为黄色呼吸圆点、保存失败为红色圆点、待修正为橙色圆点，状态文字只进入无障碍描述。源文件编辑是特殊组的页签，顶栏常驻，不叠加第二套标题栏，页签内不再自带侧栏入口。保存胶囊读取当前编辑域的状态，按“失败、提交中、未保存、已同步”的优先级取一个状态：失败时显示红色与失败原因短标题，保存按钮变为重试；概览一级行不显示胶囊与保存按钮，刷新保留。模型管理模块使用单导航入口内的两级页面结构与页面级内存草稿模式：全部配置编辑先停留在 ViewModel 内存变量中（不持久化，离开或刷新前若存在未保存修改则确认放弃），一级主页面顶部直接展示厂商与模型概要入口卡片，中间呈现全部功能分配列表，列表底部按失效引用与可选未分配项分级收纳默认折叠的紧凑提醒栏；二级管理页以厂商为单位提供可折叠展开的卡片管理提供商与旗下模型，联网搜索服务与失效厂商归属模型独立折叠于下方；顶栏使用共用的保存状态胶囊统一提交整份模型配置与 `web` 分节，长按顶栏保存胶囊弹出统一的配置副本管理弹窗，提供商与模型在页内全屏独立二级编辑页中按分页直填（高频率与高级设置分标签页展示，按模板锁定对应地址与协议），联网服务与任务详情使用页面内浮层，宽窗口从右侧进入，compact 宽度用底部面板，均不增加页面级导航记录。
7. 首页模板的网格容量与结构：内容区宽度不到 720dp 时是单列网格，可见应用数不超过列数乘二减一（"更多"格不计入容量，5 列时 9 个应用加"更多"、4 列时 7 个应用加"更多"都正好两行），顶部实例总览卡、固定抽屉卡与编辑入口占整行；内容区宽度达到 720dp 时改成双列瀑布流，顶部实例总览卡与编辑入口占整行，小组件按保存顺序流入两列，固定抽屉卡不出现（wide 宽度的侧导航已经列出全部功能）。外框宽度由卡片宿主统一；准备函数在惰性容器之外执行，可见条件不满足的卡片不创建网格项。注册表包含六项，标识与默认顺序唯一，默认添加前五项；顺序与添加状态写入应用设置，编辑小组件面板与全部应用页是仅有的两个管理入口。
8. `MaiMonitorTemplate` 与 `MaiLogMonitorScaffold` 作为普通页面时顶部提供返回，作为顶层页面时不显示返回。
9. `feature:panel:settings` 各页面（面板设置、外观、语言、后台保活、通知、存储空间、面板日志、关于与开源许可）直接组合 `MaiScaffold`、分组 `MaiCard` 与底部固定主操作栏，选用 `MaiSegmentedBar`、`MaiChoiceGroup`、`MaiInlineSelect` 与 `MaiSettingSwitch` 呈现各项选择与开关配置，保持与麦麦设置、模型管理一致的视觉层次，页面内不再使用弹出式下拉菜单。

### 11.3 自适应布局

1. 应用以 Android 17 及以上为目标平台时，系统在大屏（sw ≥ 600dp）上忽略方向、可调整大小与宽高比限制，每个页面都必须适配全部窗口尺寸。
2. 页面内的单窗格、双窗格与局部布局用 `core:ui` 的自适应框架，按窗口宽度类别、内容最小宽度与可用高度选择，不靠缩小字号适配。窗口高度为 compact 时（如手机横屏）减少顶部留白，主要操作保持可见。
3. 界面采用 edge-to-edge，内边距一律来自 `WindowInsets`。背景画到屏幕底边，可读、可点的内容用 `WindowInsets.safeDrawing` 或 `navigationBars` 抬起；滚动列表把底部内边距放在滚动容器的 `contentPadding` 上，最后一项能停在手势条上方，滚动过程中内容从手势条下方穿过。固定操作区与键盘的底部内边距取 `navigationBars` 与 `ime` 的并集，同边取最大值，不相加；`MaiScaffold` 下发的 `PaddingValues` 由内容区应用并 consume 一次。横屏时系统导航栏位于左右侧，相关界面使用 `safeDrawing` 的横向边。应用菜单的抽屉面板铺满窗口高度，内容列按 `safeDrawing` 留白，遮罩层铺满窗口并承接点击关闭；面板底部不留露出下层页面的缝隙。不使用固定的导航栏高度，手势条、三键导航栏与横屏侧边导航栏都来自系统 inset，系统手势条由系统绘制，应用不另铺色带。

### 11.4 设计系统

1. 设计令牌分六组，由 `MaiThemeTokens` 汇总：`MaiColorTokens`（语义颜色与材质色）、`MaiSpacingTokens`（页面、分组、卡片、字段、列表行与行内间距）、`MaiDepthTokens`（线宽、四档圆角、键帽与浮层厚度、屏幕外沿、阴影高度）、可选的 `MaiTextureTokens`（点阵与网格）、`MaiMotionTokens`（三段时长与曲线）、`MaiFeedbackTokens`（反馈方式与涟漪开关）；排版由 `MaiTypeTokens` 给出十个样式与字体族，其中 `input` 用于输入控件、比正文略大。访问对象 `MaiColor`、`MaiSpacing`、`MaiShape`、`MaiTypography` 与 `MaiMotion` 只读 `LocalMaiThemeTokens`；控件尺寸 `MaiSize` 是普通对象，控件高度与触摸目标不随主题变化。`core:designsystem` 的 `theme` 包以外的代码与 `core:ui` 不引用 `MaterialTheme` 的三组方案，由架构测试检查。组件的固有几何（状态标签图标的边长、进度环的直径与线宽、导航键帽与容器内边距、开关轨道与滑块、复选框方框、分段进度的色段、滑块轨道、底部面板的散热栅格、通知角标圆点的直径）集中放在内部常量对象里，随主题变化的颜色、间距、线宽与动效仍取自 token。
2. 主题支持浅色、深色、Android 12 及以上的动态色彩、品牌色板，以及跟随系统对比度设置的高对比度方案。`MaiTheme` 接收主题风格（`MaiThemeStyle`），按风格构造 token，并向下提供 token、完整的 `MaterialTheme` 方案、`LocalMaiIconSet`、`LocalIndication` 与 `LocalRippleConfiguration`；Material 的配色按风格解析后进入颜色令牌，形状由深度令牌派生，文字样式由排版令牌映射到 Material 的排版角色。动态色彩只在原版风格生效；千禧使用固定色板、无涟漪与方头焦点轮廓。主题风格切换立即生效，只更换 token 与 Material 方案，不重建内容子树，也不做整树交叉淡入。正文、次要文字、危险文字、强调文字与状态文字对机壳、面板与屏幕三种承载面达到 4.5:1；焦点轮廓与状态图标达到 3:1，系统对比度加强时只调整对比度相关角色。状态在颜色之外还以图标、文字或形状表达。
3. 承载面原语 `MaiSurface` 有五种：机壳、面板、屏幕、示波屏、键帽；面板通过 `MaiSurfaceDock` 区分悬浮（`Floating`）与贴边停靠（`Bottom`、`Start`、`End`）。页面根（`MaiScaffold` 与首页模板）是机壳，卡片、对话框与弹出菜单是悬浮面板，底栏、底部面板、侧栏与抽屉是对应方向的停靠面板，输入类控件是屏幕，可点击控件是键帽。厚度参与布局：键帽厚度记入控件高度，悬浮面板的厚度作为底部内边距，贴边停靠面板不计底部浮层厚度并把背景与点阵铺满至屏幕边缘，只在与内容区相接的单边绘制结构线与斜面，屏幕的外沿与内容内边距作为四周留白；底色与内斜面画在内容之下，面板与键帽的外沿结构线画在内容之上以防通栏子元素切破外框，背景、裁剪与外沿描边使用同一 `Shape` 与 `Outline`，屏幕与机壳的外沿按实际形状绘制，原版为连续圆角、千禧为方角。导航键帽在带物理厚度的主题下为选中项叠加额外底座厚度并在可见顶面内补偿顶部线宽居中，平面原版主题不叠加额外底座厚度，标签行高与字体盒紧密收敛。`MaiListRow` 保持纯粹的行内容与交互语义，不自绘底部分隔线；行间分隔统一由容器经 `MaiDivider` 控制，默认提供 `1.dp` 轻量分隔线与可选水平缩进，头部、脚部与大区块分界使用 `engraved = true`（千禧下绘制 `1.dp` 暗线加 `1.dp` 亮线刻槽）。错误与焦点状态共用一个描边入口：`MaiTextField` 系列经同一函数按状态取描边色，原版只描错误与焦点，千禧按 token 线宽与边框色常驻一圈。`MaiSwitch` 的整行修饰符在尺寸与最小触摸区域确定后依次是 `clip(MaiShape.field)`、`toggleable(...)`，裁剪包含指示反馈，原版涟漪遵守圆角、千禧保持方角，整行只有唯一的 `Role.Switch`。`MaiDropdownMenu` 是面板材质的工具栏溢出菜单浮层，按窗口边界自动避让，选项的焦点与按压反馈取当前主题。点阵与网格纹理各有暗、亮两层，由承载面各自绘制，瓦片按密度与颜色缓存，相位以窗口原点为基准，相邻承载面的纹理连续；无纹理主题不安装用于纹理相位的窗口位置写入。亮层圆点在格角，瓦片四边的圆点按边界复制。可点击承载面驱动按压状态，厚度与位移按短时长令牌做动画，并在原版使用 Material 涟漪、在千禧使用方头焦点轮廓；残留的 Material3 组件拿不到主题反馈时，调用方用 `Modifier.maiFocusRing()` 补绘。
4. 图标以 `core:common` 的 `MaiIconRef` 表示。源文件在 `core/designsystem/src/main/icons/`，是 24×24 视口、只含 `path` 元素的 SVG，来自 Lucide（ISC 许可），文件头注释写明上游文件与授权。`:tools:gen-icons` 读取源文件生成 `MaiIconsGenerated.kt`：`Round` 与 `Square` 两套变体，生成物带内容校验值，禁止手改。`MaiIconSet` 按标识给出矢量，`LocalMaiIconSet` 由主题提供，`MaiIcon` 从图标集取图；缺标识就地抛出。新增图标按同一流程加源文件与标识。进入下一层页面的行尾用 `Navigation.forward`；`expand` 与 `collapse` 只表达展开与收起，不用作跳转提示。
5. 随包字体两款：Departure Mono（像素拉丁）与 JetBrains Mono Medium（等宽），都是 OFL 授权，放在 `res/font`；`MaiFonts.pixelLatin` 与 `MaiFonts.mono` 给出字体族。像素字体只用于展示文字（`display`、`title` 与底栏标签以外的展示场景），按钮、导航与正文使用系统无衬线；像素字体的字号按最终像素取整，行高随字号，字号放大时不重复乘缩放比例；中文不指定字体族，由系统字体回退。字体、图标集、EasyTier 原生库与「麦麦形象」（注明来自 MaiBot 项目团队）的许可与版权声明在 `app/config/aboutlibraries/` 中登记，与全部第三方依赖一并由 AboutLibraries 汇总并在开源许可页展示。`MaiMascot` 以静态矢量原样绘制麦麦形象。
6. `Mai*` 组件对 Material3 做项目级封装，按类别有框架与导航（`MaiScaffold`、`MaiTopBar`、`MaiNavigationSuite`、`MaiNavigationEntry`、`MaiAppDrawer`）、容器与分割线（`MaiCard` 支持副标题、图标、左侧识别色带、右侧扩展与底部区；`MaiFoldCard` 与 `MaiExpandablePanel` 支持可折叠面板；`MaiRecessedCard` 表达下沉子区块；`MaiSection` 支持前置图标、副标题与右侧扩展；`MaiDivider`、`MaiScopePanel`、`MaiScreenMetricRow`、`MaiScreenSpecGrid`、`MaiCodePreviewBox`、`MaiBanner`、`MaiInlineFeedbackStrip`、`MaiModuleCard`、`MaiSummaryRow`、`MaiCompactStatusGrid`、`MaiCompactMetricStrip` 与 `MaiKeyValueRow`）、按钮与操作（`MaiButton`、`MaiIconButton`、`MaiRefreshIconButton`、`MaiCompactActionButton`、`MaiInlineIconButton`、`MaiScrollToBottomButton`、`MaiScrollToTopButton`）、标签与指示（`MaiSplitStatusCapsule`、`MaiStatusPill`、`MaiBadge`、`MaiIconBadge`、`MaiTag`、`MaiKeyValueTag`、`MaiFilterChip`、`MaiStatusDot`、`MaiStatusLed`、`MaiMeter`）、选择与开关输入（`MaiTextField`、`MaiNumberField`、`MaiSecretField`、`MaiInlineSearchField`、`MaiCheckbox`、`MaiSwitch`、`MaiSettingSwitch`、`MaiInlineSwitch`、`MaiSlider`、`MaiInlineSelect`、`MaiChoiceCard`、`MaiChoiceGroup`、`MaiSegmentedBar`、`MaiDropdownMenu`）、浮层（`MaiBottomSheet`、`MaiDialog`、`MaiDialogContent`、`MaiInfoDialog`、`MaiConfirmPanel`、`MaiSheetHeatGrille`）、列表与状态（`MaiListRow`、`MaiFilterBar`、`MaiFilterKeycap`、`MaiEmptyState`、`MaiErrorState`、`MaiLoadingState`、`MaiProgress`、`MaiPullToRefresh`）、文字与图标（`MaiText` 含 `ScreenContent`、`ScreenSecondary`、`ScopeContent` 角色、`MaiIcon`、`MaiIcons`、`MaiDomain` 与 `MaiColor.domain(...)`）、承载面（`MaiSurface`）。`core:form` 复用设计系统的 `MaiSettingSwitch`、`MaiInfoDialog`、`MaiExpandablePanel` 与 `MaiInlineSelect` 提供高级表单字段控件。按钮、开关、筛选芯片、进度、刻度条与导航条目自绘，形状与厚度取 token；输入类、行内展开框、分段切换槽与下沉指标条采用下沉屏幕材质，遥测仪表盘采用示波屏材质，对话框与导航底部面板采用面板材质；每个组件提供语义属性、最小触摸尺寸与预览样本。
7. 导航目的地通过 `MaiNavDisplay` 接入转场，页内整页切换使用 `MaiPageHost`，以稳定的页面标识和切换方向调用 `PageTransitionPolicy`。默认即时呈现。预测式返回由 Navigation 3 驱动，取消恢复原页，确认只返回一层。控件反馈由控件负责，数据刷新保留当前页面。
8. 中性启动外观由 `MaiStartupTheme` 提供：中性灰底色与内容色、跟随系统明暗、不使用尚未读出的主题风格与纹理。设置读取完成后由 `MaiTheme` 接管，第一帧业务内容即使用保存的风格。
9. feature 的界面元素只来自设计令牌、`Mai*` 组件、`core:ui` 与 `core:form`（R10），不写字面颜色与尺寸。

### 11.5 共享界面能力

| 能力 | 归属 | 主要使用方 |
|---|---|---|
| 设计令牌与基础组件 | `core:designsystem` 的 `token` 包与 `component` 包 | 全部界面模块 |
| 承载面与触控反馈 | `core:designsystem` 的 `material` 包（`MaiSurface`、`MaiIndication`、`MaiTexture`） | 全部界面模块 |
| 图标与字体 | `core:designsystem` 的 `icon` 包与 `font` 包；图标源文件在 `core/designsystem/src/main/icons/`，生成物由 `:tools:gen-icons` 产出 | 全部界面模块 |
| 开源许可清单 | 由 `:app` 的 AboutLibraries 插件在构建期扫描依赖并合并 `app/config/aboutlibraries/` 下的字体、图标、原生库与麦麦形象声明生成到 `res/raw/aboutlibraries.json`；加载器与展示页在 `feature:panel:settings` 的 `legal` 与 `ui/licenses` 包 | `feature:panel:settings`（开源许可页） |
| 页面状态容器与定位高亮 | `core:ui` 的 `state` 包（`MaiStateContainer`、`MaiSubmitFeedback`、`rememberTimedHighlight`） | 全部 feature |
| 页面骨架与自适应框架 | `core:ui` 的 `template` 包（`MaiMonitorTemplate`、`MaiDetailTemplate`、`MaiEditorContent`、`MaiEditorTemplate`、`MaiEditorSheet`、`MaiWindowClass`） | 全部 feature；配置页使用 `MaiEditorContent` |
| 顶栏下可折叠工具抽屉 | `core:ui` 的 `chrome` 包（`MaiUtilityDrawer`） | `logs`、`settings`、`chat`、`reasoning` |
| 页面内左侧抽屉 | `core:ui` 的 `drawer` 包（`MaiSideDrawer`） | `bot-settings` |
| 首页模板与小组件宿主 | `core:ui` 的 `home` 包（`MaiHomeTemplate`、`HomeCard`、`HomeCardHost`、`rememberPreparedHomeCards`、`homeCards`、`LocalGlobalSearch`） | `feature:panel:home` 与各卡片提供方 |
| 首页抽屉卡与编辑小组件面板 | `feature:panel:home` 的 `ui/home` 与 `ui/cards`（`HomeDrawerCard`、`HomeCardsSheet`）；只由首页使用，不向其他模块开放 | `feature:panel:home` |
| 列表分页、左滑与排序 | `core:ui` 的 `list` 包（`MaiPaginationBar`、`rememberScrollToBottomMetrics`）与 `reorder` 包（`MaiSwipeRevealCard`、`MaiReorderableColumn`、`MaiReorderableLazyColumn`） | `home`、`connection`、`model-manager`、`reasoning`、`logs`、`settings` |
| 日志监控与查看器 | `core:ui` 的 `log` 包（`MaiLogMonitorScaffold`、`MaiLogViewer`、`MaiLogTypographySettingsCard`、`MaiLogDetailBlock`、`LogContrastColor`、`LogDisplayModel`） | `logs`、`settings`、`plugins` |
| 文本导出、后台就绪引导、缺口提示与后台订阅声明 | `core:ui` 的 `export` 包（`rememberTextDocumentExporter`、`LocalTextDocumentExporter`）与 `platform` 包（`BackgroundReadinessChecklist`、`BackgroundGapCard`、`BackgroundSubscriptionUiSpec`、`LocalBackgroundKeepAliveController`） | `chat`、`logs`、`reasoning`、`settings` |
| 图表与时间范围选择 | `core:ui` 的 `chart` 包（`MaiTimeSeriesChart`、`MaiRankedBarChart`）与 `time` 包（`MaiTimeRangeField`）；Vico 是唯一图表库，只在 `core:ui` 内部使用，feature 不接触第三方图表类型；坐标轴文字取 `MaiColor` 的次要文字色，轴线、刻度与辅助线取分隔色，不依赖图表库默认配色；纵轴刻度小于一千保留最多两位小数，小于十万按整数显示，更大的取值用 K、M、B 缩写；请求趋势用折线，Token 趋势与按日统计用柱状，Token 的输入与输出在同一根柱上堆叠 | `home`、`logs`、`statistics`、`memory`、`plugins` |
| 关系图 | `core:ui` 的 `graph` 包（`MaiGraphCanvas`、`MaiGraphLayoutEngine`、`MaiGraphData`） | `memory` |
| 文本、代码编辑器与 JSON 视图 | `core:ui` 的 `editor` 包（`MaiCodeEditor`、`MaiCodeSearchToolbar`、`ConfigSaveCapsule`、`ConfigSectionHubHeaderContent`）与 `json` 包（`MaiJsonView`） | `bot-settings`、`model-manager`、`reasoning`、`plugins`、`memory` |
| 时间线与过程折叠 | `core:ui` 的 `timeline` 包（`MaiTimelineRailBlock`、`MaiDisclosureChip`、`rememberBulkExpandState`、`MaiExpandableText`、`MaiOverflowFlowRow`） | `chat`、`reasoning`、`memory`、`agent`、`system` |
| 通用格式化 | `core:ui` 的 `format` 包（`MaiFormatters`） | `home`、`chat`、`reasoning`、`model-manager` |
| Markdown 与链接打开 | `core:ui` 的 `markdown` 包；链接打开的接口 `LinkOpener` 在 `core:common` 的 `platform` 包，实现入口 `rememberLinkOpener` 与 `LocalLinkOpener` 在 `core:ui` 的 `link` 包 | `plugins`、`system`、`home`、`chat`、`reasoning` |
| 媒体、`MediaSource`、文件选择与扫码 | `core:ui` 的 `media` 包（`MaiAvatarImage`、`MaiMediaThumbnail`、`MaiImageLightboxDialog`、`MaiVoicePlayer`、`LocalMediaPicker`）与 `scanner` 包（`MaiQrScannerOverlay`、`QrScannerHost`、`LocalQrScannerHost`） | `connection`、`system`、`resources`、`chat`、`memory`、`agent`、`reasoning`、`plugins` |
| 聊天消息气泡与引用块 | `core:ui` 的 `conversation` 包（`MaiMessageBubble`、`MaiReplyQuoteBlock`） | `chat` |
| 风险确认 | 确认流程在 `core:ui` 的 `risk` 包；等级类型 `MaiRiskLevel` 与确认面板在 `core:designsystem` | 全部写操作 |
| 敏感剪贴板 | `core:ui` 的 `secure` 包（`SensitiveClipboard`） | `connection`、`reasoning` |
| 网页宿主接口 | `core:ui` 的 `webhost` 包（`MaiSandboxedHtmlView`、`LocalSandboxedHtmlRenderer`），`app/platform/webview` 实现 | `reasoning`、`plugins` |
| 动态表单与差异确认 | `core:form`（`MaiForm`、`MaiFieldDiff`、`MaiFieldDiffDialog`、`MaiExpandableField`、`MaiExpandableSelect`、`MaiStringListEditor`、对象列表、键值对、字段覆盖入口、多行文本与 JSON 代码编辑器） | `bot-settings`、`plugins`、`memory`、`connection` |

### 11.6 复杂能力的行为约束

1. 页面状态容器：表达加载、内容、空、部分可用与错误；提交中与写入结果独立于已显示的内容。`ApiError` 到提示文案与恢复操作的映射只在 `core:ui` 的状态容器中，按下表处理：

| 分支 | 界面处理 |
|---|---|
| `Network` | 显示连接错误与重试操作 |
| `Http` | 显示状态码与服务端消息 |
| `Validation` | 表单页面把字段错误显示在对应字段上（§11.8），容器显示错误数量；非表单页面显示错误列表 |
| `Business` | 显示服务端消息 |
| `Unauthorized` | 容器不显示错误；会话进入 `NeedsLogin`，应用外壳显示登录页（§10.1） |
| `RateLimited` | 显示等待时间的倒计时，结束后重试操作可用 |
| `Contract` | 显示“服务端响应与契约不符”，附端点信息 |

2. 集合：分页加载、选择与批量操作、筛选排序栏；表格在 compact 宽度下变为卡片。
3. 日志：容量受限的环形缓冲，接收与渲染分离；按级别、模块、关键词与时间范围过滤，过滤在后台调度器运行；用户滚动离开尾部时暂停跟随，显示新增条目数。快照与实时条目的 id 格式不同，重连后的回放快照按时间范围替换缓冲中同一时段的条目；快照条数达到回放上限时，在衔接处标出可能缺失的区间。解码失败的条目显示为可查看原始内容的条目，订阅不中断。
4. 图表：输入是稳定的 `ChartSpec`（折线、柱状、饼图），数据由调用方提供；每个图表提供数据表格替代视图。
5. 关系图：力导向布局与空间索引在后台调度器计算；只绘制当前视口与缩放级别需要的对象；支持缩放平移与节点、边选中，详情进入抽屉或侧窗格；搜索结果以列表提供，选择后定位画布；提供文本列表替代视图；大数据量按查询与邻域逐步载入，页面显示当前数据范围。
6. 编辑器：TOML、JSON、纯文本高亮；编辑内容、服务端基线、语法错误、光标与选择范围分开保存；语法解析在后台调度器运行；保存前显示统一差异；版本列表、默认内容与当前草稿可以互相比较；超出手机处理能力的大文件进入只读分块模式并说明原因。
7. 草稿：麦麦设置、模型管理与全部应用目录的编辑修改仅保存在内存中，并接入统一导航离场守卫（`NavigationLeaveEffect`）与宿主前后台确认（`AppBackgroundEffect`）：离开、切换底栏/侧栏顶层、跳转搜索或菜单、触发退出登录或宿主退入后台前先校验草稿状态；有未保存修改时保留原画面弹出放弃确认，确认放弃并清理内存草稿后才完成原定导航目标。麦麦设置按编辑域组织内存草稿，每个编辑域有自己的草稿、服务端基线、失败集合与保存胶囊。页内切换页面、单页页签、概览跳转、进入概览都先看当前编辑域是否脏：脏则弹确认，确认后丢弃当前域草稿并销毁域状态，目标域重新从服务端加载；取消则留在当前域，草稿不变。组行点击只改变展开状态，不切换编辑域，也不触发确认；折叠当前组后当前编辑域与页签保持不变。非活动域的草稿为空，同一分区出现在多个编辑域时互不合并。图形域内换页不弹确认并保留草稿，组合编辑域内没有换页概念；提交进行中时切换请求排队，提交结束后执行。保存只在当前域内按提交单元串行提交，某个单元失败不停止后续单元。
8. 时间线：按时间分组，长内容默认收起，增量加载。
9. Markdown：外部图片不自动加载，链接用系统浏览器打开。
10. 媒体：会话路径形式的 `MediaSource` 经当前会话加载鉴权图片，内联形式直接解码；服务端"无内容"与"生成中"状态显示占位；图片支持缩放查看，音频提供播放与进度控制。
11. 网页宿主接口：只承载文档与一条消息通道；实现的安全规则见 §9.3。

### 11.7 写操作风险等级

| 等级 | 适用 | 确认形式 |
|---|---|---|
| 只读 | 查询、预览 | 无 |
| 可撤销写入 | 普通保存、开关切换 | 无确认，操作后提示 |
| 不可撤销写入 | 删除单项、覆盖配置、停用账号 | 确认对话框 |
| 破坏性或影响运行 | 重启、自更新、清空数据、重置配置、批量删除 | 列出后果并要求输入确认文字 |

1. 每个写操作的风险等级由所属 feature 的领域层声明；风险确认组件只接收等级、变更摘要与文案资源，页面不自行编写确认规则。
2. 由多个端点组成的操作，逐步显示每一步的结果与未确认状态；服务端没有事务语义，界面不提供服务端不支持的整体回滚。

### 11.8 动态表单

1. 表单值模型是服务端返回的原始 JSON 对象，由 contract DTO 以 `JsonObject` 携带；提交时保留客户端不识别的字段，提交形状与读取到的形状一致。
2. 控件按 schema 的控件建议选择；不识别的控件建议按字段类型选择默认控件；schema 为空时页面提示后提供原始文本编辑。
3. 每个字段的状态包含当前值、服务端基线值、是否修改、本地校验错误、服务端校验错误与可编辑性。校验错误与服务端 422 字段错误显示在对应字段上。
4. 保存流程：重新读取服务端当前值并与基线比较，基线已变化时经 `MaiFieldDiffDialog` 显示差异由用户决定；按 §11.7 确认；服务端提供分区写入端点时只提交修改过的分区；多个分区按导航顺序串行提交，某个分区失败不停止后续，全部结束后汇总失败；提交后读取验证结果。
5. 表单基线按 schema 的默认值补齐缺失字段；没有默认值的字段保持缺失，由字段的必填校验提示。分区、提供商与模型的对象表单把对象包一层固定根键，字段路径从根键开始，不使用空路径。
6. 密码字段的已存值不进入表单基线：未修改时提交里省略该字段，服务端的对象合并保留原值；界面状态只持有不含密码值的表单投影，密码输入留在 ViewModel。
7. 页面可以按字段路径注册专用编辑器；编辑器接收只读的 `FormEditorContext`，按 `FormEditorKey<T>` 读取页面准备的数据，默认空上下文，`MaiForm` 与递归元素表单传递同一份上下文。对象列表按元素 schema 生成子表单并支持增删与排序，默认折叠成摘要行，展开后才显示字段，条目在页内编辑浮层中编辑，不增加页面级导航记录；字符串键值对按行编辑，未注册的字段走通用控件。字符串数组使用芯片编辑，不直接显示 JSON 原文。平台列表在图形域与组合域激活时从 `bot.platform` 与 `bot.platforms` 解析，`platform:账号` 取冒号前，去空、去重，只读且不进入草稿与提交。表达与黑话的学习规则复用 `core:form` 的 `MaiExpandableField`：收起时在标题行显示字段标签、单行截断说明与当前开关/额外规则摘要，长按标题行弹出 `MaiInfoDialog` 展示字段说明与规则优先级提示；展开后展示「全局默认」开关卡片（包含「使用」与「学习」两个开关）及「额外的学习规则」列表，点击额外规则或添加后在 `MaiEditorSheet` 中用 `MaiForm` 编辑单条规则；平台字段在浮层里用行内选择，没有列表时退回文本输入，当前值不在列表时补「当前值」；新增指定聊天流规则要求平台与聊天流 ID 都非空，平台默认范围不能清空平台，非全局规则不会变成全局规则；规则数组整体写回，只覆盖变化的键。后端已有标签但文案有误时用 `ConfigOverrides.correctedLabels` 校正，当前 `expression.expression_groups` 校正为「表达共享组」。组合页里的表达学习、黑话学习两个块分别绘制各自的 `MaiCard`。侧栏使用概览一级行、组、页签与页面导航；组行只负责展开与收起；多页页签点击只展开与收起页面行，单页页签点击进入编辑域，页面行点击切换编辑域；有子页的页面节点只负责展开与收起，根页面与其它子页一样是可选中的页面。页面按写出范围渲染字段，隐藏字段不渲染也不提交空值。客户端不识别的键随对象原样保留。
8. 麦麦设置的展示页由页面树给出，一个页签一棵树：分区根页面、`uiUseSubTabs` 的对象子页与 `uiParent` 子分区页来自 schema 页面，源文件编辑、共享组与四个常用组合页是固定页面；有子页的分区在导航里是分支节点，根页面是它的第一个子项。字段按最长写出范围归属唯一页面；页面脏状态由本域分区的修改路径投影得到，失败单元下只有有修改的页面标红，保存结束后只跳转到第一个失败单元的主页面并定位一个修改项。
9. 概览是组之上的一级可选中行，不构成编辑域，也没有页面树；进入概览时销毁当前编辑域，显示只读的概览内容与跳转入口。常用组的身份与人格、聊天与回复、记忆与学习、消息与显示四个页签是组合编辑域：每页一份纯数据规格声明分区、块、块内字段组、字段表面（表单、页内多行文本）与排除表，页面按规格排版，字段仍按 `(section, path)` 写入顶层分区；页面从第一个块直接开始，不渲染页面级标题与说明。记忆与学习页只声明 `a_memorix.plugin.enabled`、`a_memorix.person_profile.enabled`、`a_memorix.integration.heuristic_memory_recall_enabled` 与 `a_memorix.image_memory.enabled` 四个记忆开关，`a_memorix` 的其余字段全部进入页面排除表、只在全部组编辑；表达与黑话各自保留学习配置，表情包合并为一个「表情包」块并只保留收集聊天表情、启用内容过滤、采用新表情包发送逻辑、最大注册数量、满额后替换旧表情与启用缓存自动清理六个高频设置，表情包发送候选数、检查间隔、大小上限与缓存清理周期、保留天数进入页面排除表、只在全部组编辑。聊天与回复页保留回复行为、上下文、回复频率、防抖与引用频率，对话提示词移到身份与人格页编辑，私聊暂停、动态发言、快速反应、状态摘要字符上限与空闲退避进入页面排除表、只在全部组编辑。身份与人格页保留昵称与别名、人格与表达以及来自 `chat` 分区的对话提示词（`chat.reply_style.group_chat_prompt`、`chat.reply_style.private_chat_prompts`、`chat.reply_style.chat_prompts`），人设库与备用表达进入页面排除表、只在全部组编辑。消息与显示页按「消息过滤与语音」「视觉与图片」「回复加工」三个块组织高频设置：纳入 `voice.enable_asr`、违禁词与正则、`visual.image_quality`、`visual.handle_oversized_images`、`visual.max_image_size_mb`、`visual.oversized_image_handle_method`、`visual.image_cache_cleanup.enabled`、`response_post_process.enable_response_post_process`、`response_splitter` 的开关/模式/单条长度/最多分割条数，以及 `chinese_typo` 的启用与纠正引用开关；多模态最大图片数、识图等待上限、图片清理周期与保留天数、打字速度、错别字概率与字频调参、其余分段参数、关键词反应与桌宠只在全部组编辑。草稿按分区组织，提交单元是顶层分区，单元顺序即规格的分区顺序；块状态由分区修改路径与失败单元派生，块内有失败或待校验字段时折叠块自动展开，块状态以圆点表示（未保存黄色呼吸圆点、保存失败红色圆点、待修正橙色圆点），状态文字只进入无障碍描述；保存结束只定位一次第一个失败块，概览卡片可以带块标识直达指定块。声明 ∪ 排除 ∪ 全局隐藏等于该页分区经表单字段展开得到的全部字段，由覆盖测试保证。概览一级行按常用组五个页签组织布局：顶部展示身份总览卡片（昵称、别名、平台计数、`MaiScopePanel` 指标与 12 项常用能力启用进度条，以及昵称与别名、人格与表达、对话提示词三栏直达入口），紧凑宽度下将侧栏目录入口融入卡片头部；下方分模块展示聊天与回复、记忆与学习、消息与显示、共享组四个常用模块卡片（宽屏分两列排布，并在页签存在未保存修改或保存失败时显示状态标签），复用 `core:designsystem` 的 `MaiModuleCard`、`MaiSummaryRow`、`MaiCompactStatusGrid` 与 `MaiCompactMetricStrip` 呈现各区块配置摘要；底部保留全部分区与 TOML 源码快捷入口。点击模块头部、行条目或分栏时直达对应组合页或共享组，传入目标块标识后自动展开折叠块、滚动定位并触发边框高亮；概览的分区行索引按专用度去重，共用分区的索引指向主要归属页签。

### 11.9 本地化与无障碍

1. 界面文案中英双语，放在各模块的字符串资源中。服务端返回的多语言字段按当前界面语言、`zh_CN`、`en_US`、字段键的顺序取值。
2. 时间、数量与文件大小使用本地化格式。
3. 触摸目标不小于 48dp；纯图标控件有内容描述；自定义控件提供 role、stateDescription 与可执行动作。首页应用区的顺序在"全部应用"页、首页小组件的顺序在"编辑小组件"底部面板均复用 `core:ui` 的 `MaiReorderableColumn` 通过右侧拖拽手柄调整，并同步提供无障碍自定义上移、下移动作；首页应用显示与小组件添加/移除由对应开关与操作按钮调整。触摸目标只由 `MaiSize.touchTarget` 定义一次，组件经 `heightIn(min = ...)` 与 `minimumInteractiveComponentSize()` 取用。
4. 动态错误、保存结果与连接状态以 live region 播报；颜色之外另有文字、图标或形状表达。
5. 字号放大到 2.0 时不遮挡主要操作、不截断内容；像素字体的最终像素按字号取整、行高随字号，中英混排由系统字体回退；正文、次要文字、危险文字、强调文字与状态文字对三种承载面达到 4.5:1，焦点轮廓与状态图标达到 3:1，系统高对比度开启时相关角色加强且材质色不变。图谱、图表、日志与复杂编辑器提供可读的替代视图。

### 11.10 预览与界面验证

1. 每个公共组件与页面的预览覆盖：原版与千禧两种主题风格、浅色、深色与动态色彩；compact、medium、expanded 宽度；中文、英文与长文本；字号放大；状态容器的全部状态；大数据量、无数据与极端错误文案。
2. 页面在没有应用外壳与平台实现时也能组合：预览环境由 `LocalInspectionMode` 表示，页面不依赖应用外壳、Activity 与平台实现。
3. 界面验证包含应用菜单与导航：主界面与未登录态菜单条目的显示与选中状态、二级页面隐藏主导航、浮层打开时下方顶层页面的主导航保留、重复打开浮层只留一条记录、收起动画期间忽略重新打开、浮层关闭优先于返回、系统边缘间距只保留一次、键盘出现时固定操作区不被遮挡、未经验证提示条的出现与消失，以及 compact、medium、expanded 下根页面与二级页面的首帧。首页卡片验证包含六项注册表与默认添加状态、卡片宿主的准备与可见性规则、顶部实例总览卡的运行态、心跳时延与不可达文案，以及桥接态顶栏 EasyTier 胶囊与网络详情弹窗；图表验证纵轴刻度的缩写规则。菜单另测 360dp、320dp 与字号 2.0 的宽度公式、可见外部区域与可点击目标。

## 12. 平台适配

| 位置 | 内容 |
|---|---|
| `MainActivity` | 唯一的 Activity，继承 `AppCompatActivity`：Android 12 及以下的按应用语言支持需要它 |
| `platform/webview` | 沙箱网页宿主（§9.3） |
| `platform/network` | `LocalNetworkGate` 与网络可用回调实现（§6.7） |
| `platform/background` | `RealtimeKeepAliveService`（`specialUse`、`START_STICKY`，用户开启的实时监控并在系统内存回收重建后核对保活偏好与自动重连会话）、`UnifiedAlertRouter` 统一告警路由（写入 `NotificationInboxStore`，前台触发可关闭的顶部轻提示横幅，后台派发 `NotificationChannelUiSpec` 系统通知）、`StartupCrashReportArchiver`（冷启动归档新增未捕获崩溃记录至通知收件箱）与系统权限引导（通知权限、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 一键电池优化豁免确认框及 `ActivityManager.isBackgroundRestricted` 检测） |
| `platform/transfer` | 长时传输的后台执行：Android 14 及以上用 JobScheduler 的用户发起数据传输作业，Android 13 及以下用 WorkManager 长时 Worker（前台服务类型 `dataSync`）；进度在内存中发布并以通知显示 |
| `platform/image` | 按会话构建的 Coil ImageLoader：执行 `ImageEndpoint`，把会话路径形式的 `MediaSource` 解析为当前会话端点上的地址，网络请求使用当前会话的 HTTP 客户端；处理服务端"无头像"与"缩略图生成中"响应；磁盘缓存按实例档案分目录 |
| `platform/logging` | `Logger` 实现，脱敏写入 Logcat 并投递至 `PanelLogStore` |
| `platform/locale` | 按应用语言的读写：清单的 `localeConfig` 与 `AppCompatDelegate.setApplicationLocales` |
| `platform/update` | 应用内更新安装桥接（`AndroidAppUpdateInstaller`，`FileProvider` 仅暴露 `cacheDir/updates` 与 `REQUEST_INSTALL_PACKAGES` 权限检查）与应用级更新协调器（`DefaultAppUpdateCoordinator`） |

1. `core:network` 经 `@PlatformAdapterApi` 准入的入口向 `app/platform/image` 提供当前会话的 HTTP 调用工厂；该入口不属于业务 API，准入只出现在 `app/platform`，由架构测试检查。
2. 语言切换用 `AppCompatDelegate.setApplicationLocales`；清单声明 `android:localeConfig`，Android 12 及以下由 AndroidX 自动保存语言设置。
3. 清单权限随使用它的能力一起声明，运行时权限在第一次需要时请求。

## 13. 测试与质量

| 层级 | 对象 | 运行方式 |
|---|---|---|
| JVM 单元测试 | contract 解析（fixtures）、请求管线、实时通道、流读取与传输通道（`FakeMaiBotServer`）、会话状态机、Room 3 单库 SQLite 与迁移链、Store、Repository 与 ViewModel | `pureJvmTest` |
| 契约覆盖测试 | §2 的六项检查、生成物校验值与 `Pending` 端点报告 | `:core:contract:pureJvmTest` |
| 架构测试 | §5.4 中由 Konsist 检查的规则（含 `feature/panel/*` / `feature/apps/*` 目录约束与 `androidx.sqlite`、`androidx.room3` 边界） | `:app:pureJvmTest`，以全部模块的 Kotlin 源码为输入 |
| 开源许可与依赖清单 | 生成清单的格式、上游真实版权声明、自定义条目与许可文本非空 | `:app:pureJvmTest`，清单由 AboutLibraries 插件生成到构建目录并随资源打包 |
| 模块依赖检查 | §5.2 的允许依赖表 | 构建的配置阶段（§5.3） |
| 界面核对 | 用户在设备上逐项核对页面行为；不进入自动门禁，不由脚本或模拟器驱动 | 用户设备 |
| 实机测试 | 连接指定版本的专用 MaiBot 实例执行产品操作，回放真实响应 | `verifyCore` |
| 外部性能驱动 | Baseline Profile、Macrobenchmark、真实系统手势与冷启动 | `:benchmark`，按设备与驱动可用情况记录 |
| 发布构建检查 | 多 ABI 分包与通用 APK、外部原生库注入校验、语言配置、R8 与混淆规则 | `:app:verifyReleaseConfig`、`:app:verifyReleaseArtifact` |

1. 按改动范围执行模块 `pureJvmTest`，随后执行全树 `lintDebug`，最后分别调用 `spotlessApply` 与 `spotlessCheck`。Android 的 `pureJvmTest` 运行 debug 单元测试，JVM 模块的 `pureJvmTest` 执行 `test`。Spotless 支持模块任务与根任务。
2. 测试替身只来自 `core:testing`；fixtures 按服务端领域分目录放在 `core/testing/fixtures/src/main/resources/fixtures/<领域>/`，各模块的测试经 `core:testing` 重新导出的 `Fixtures` 读取。
3. `verifyCore` 为每个选定标签建立专用实例，验证实际注册的端点、非 OpenAPI 协议事实与类型化声明，并通过 `LiveMaiBot`、`RealtimeChannel`、`TransferChannel` 与本机回环假 OpenAI 服务执行全部已施工面板底座与独立应用的业务用例。样本回放直接复用 `prepareCoreReplay` 登记的全模块 JVM 测试类；`SampleRegistryGuardTest` 与 `ReplayCoverageGuardTest` 在 `:tools:contract-extract:pureJvmTest` 中保护样本清单双向一致且所有消费服务端契约的业务模块均已接入回放。每个版本都有独立报告，环境故障和功能断言失败分别记录。
4. 开源许可清单由 `:app` 的 AboutLibraries 插件从各变体的传递依赖与 `app/config/aboutlibraries/` 下的补充配置共同生成，保留上游真实的版权与许可声明（包含字体、图标集、EasyTier 原生库与注明来自 MaiBot 项目团队的麦麦形象）；`:app` 的单元测试读取构建期导出的 `aboutlibraries.json`，核对清单格式、关键库条目与自定义条目完整且被引用的许可文本非空。
5. 发布构建面向 GitHub Releases 直接分发，仅保留 `debug` 与 `release` 变体。`release` 与 `debug` 均开启全量 R8、资源优化、`dex`/`jniLibs` 压缩以及多 ABI 分包与通用包产出，其中 `debug` 附加 `proguard-debug.pro`（关闭混淆并保留源码行号以保持调用链可读）。正式发版（`.github/workflows/release.yml`）由 `workflow_dispatch` 手动按已推送 Git tag 检出触发、默认从源码全新编译 EasyTier JNI 并创建 Draft Release；每日预发布（`.github/workflows/nightly.yml`）定时检测 `main` 变更并复用 EasyTier 缓存更新固定滚动 `nightly` Pre-release；两条发布流均自动导出携带 `CoreCompatibility` 规则与各 ABI SHA-256 的 `release-manifest.json` 并附带构建溯源证明。
6. 发布质量检查要求契约覆盖测试报告的 `Pending` 端点数为零。

## 14. 按需创建

模块、包与平台设施在第一个真实使用方的施工任务中创建；§4 的目录是目标形态，§7.1 的领域表是能力归宿，两者都不是一次建齐的指令。

| 对象 | 创建时机 |
|---|---|
| `core` 模块 | 第一个使用它的施工任务 |
| `feature` 模块 | 该能力区域的第一个页面，按 `docs/construction/adding-a-feature.md` |
| `:core:form` | 第一个由 schema 驱动的表单页面 |
| 结构化端点生成与契约覆盖测试 | 维护者接受通过验证的实例契约时执行 |
| `app/platform/*` 的各个包 | 第一个需要该平台能力的功能 |
| `:benchmark` | 发布质量工作开始时 |
| 新的连接方式 | 第一个需要它的真实任务（§6.7） |

1. 共享能力从第一次使用起就放在 §11.5 指定的归属位置。
2. 新建模块时在同一次改动里完成：在 `settings.gradle.kts` 注册；目录与 namespace 按 §4 的规则；应用 §5.3 的约定插件；依赖符合 §5.2 的允许依赖表。
3. 新增的模块或依赖关系不在 §5.2 时，先修改本文档的 §5.1、§5.2 与模块依赖检查配置，再施工。

## 15. 架构变更

1. 模块集合、依赖方向、领域映射、数据格式、认证边界或导航结构发生变化时，在同一次改动里修改本文档。
2. 本文档描述目标架构与规则，不记录日期、状态与审批信息；变更经过由 Git 历史呈现。

