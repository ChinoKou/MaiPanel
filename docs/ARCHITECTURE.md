# MaiPanel 架构

本文档是 MaiPanel 的架构基线：模块划分、依赖方向、硬性规则、契约施工机制、连接与会话、领域映射、安全边界、导航结构和数据格式都以本文档为准。架构变更直接修改本文档，演进过程以本文档的 Git 历史为准；施工依据是代码加本文档。

## 1. 产品边界

MaiPanel 是 MaiBot WebUI Dashboard 的 Android 原生替代品。它覆盖 MaiBot WebUI 服务端全部可适配的 HTTP、WebSocket、文件传输与插件扩展接口，按服务端领域组织。

1. 各领域地位相同。聊天、配置、记忆、插件、日志、统计、系统管理、文件传输等都是平级的能力区域，导航、模块划分和施工顺序都不给任何领域特殊地位。
2. 每个接口能力都有归宿：一个页面、一个任务流程，或专家模式里的一个入口。归宿的判定规则见 §7。
3. 一个 BackendSession 的全部请求只发往该会话的 MaiBot 端点。服务端代理的外部资源（插件市场、市场图标、头像）经服务端访问；网页链接用系统浏览器（Custom Tabs）打开。
4. Dashboard 前端直接访问的第三方服务（模型配置包市场与问卷使用的统计服务）不属于 MaiBot 服务端契约，不在覆盖范围内。
5. 不变项：Kotlin + Jetpack Compose，minSdk 29，`applicationId` 与 `namespace` 均为 `io.github.chinokou.maipanel`。

## 2. 事实来源与契约施工

服务端行为的事实来源是锚定 commit 的 MaiBot 源码克隆。`tools:contract-extract` 对克隆静态分析，导出路由、配置类与配置字段的声明事实，并据事实生成端点索引；工具同时与本机托管实例比对，捕获实例下发的配置 schema。克隆、事实产物、实例与比对结果都是维护者本机的施工输入，不入 git：位置由 `local.properties` 的 `maipanel.contractSnapshot`、`maipanel.liveTest.instance`、`maipanel.liveTest.source` 三个键给出，使用说明见 `docs/development/extracting-mai-contract.md`。

```mermaid
flowchart LR
    Clone[锚定 commit 的源码克隆<br/>本机，不入 git] -->|tools:contract-extract| Facts[声明事实与端点索引<br/>本机，不入 git]
    Facts -->|tools:gen-endpoints| Endpoints[Endpoints.kt<br/>生成物，入 git]
    Instance[本机托管实例] -->|tools:contract-extract compareContract| Fixture[bot-schema-real.json<br/>脱敏 fixture，入 git]
    Facts -.->|维护者对照| Decl[contract 类型化声明]
    Instance -.->|维护者对照| Decl
    Dispositions[EndpointDispositions.kt<br/>手写，入 git] --> Coverage[契约覆盖测试]
    Endpoints --> Coverage
    Decl --> Coverage
```

1. `tools:contract-extract` 从锚定克隆静态导出声明事实：路由（来源文件、前缀链、方法、路径模板、鉴权依赖）、配置类（类名、父类、docstring、`__ui_*__`、嵌套关系）与配置字段（名称、注解、默认值、`json_schema_extra`、字段 docstring、`type` 与 `items`）。解析不了的形式输出 `unresolved` 记录，不是零时提取不成立；工具不做过滤与取舍，也不猜测服务端最终下发的形状。
2. 契约快照的端点索引来自上述事实，也可以由维护者整理补齐：`tools:gen-endpoints` 读取快照的端点索引，生成 `core/contract` 的 `Endpoints.kt`：全部端点的方法、路径模板与所属领域。方法取端点索引中的值：HTTP 端点为 HTTP 方法名，WebSocket 端点为 `WEBSOCKET`；所属领域取该条目所在的快照领域文档。生成物入 git，禁止手改，格式符合 spotless 规则；快照更新后由维护者重新生成。构建和测试只读取生成物，不读取快照。
3. `EndpointDispositions` 为已判定的端点登记处置，每个端点至多一个；列表按领域放在 `dispositions/` 包内，一个领域一份文件，记忆按施工单元拆成四份：
   - `Typed`：由 `core:contract` 中的一个类型化声明实现，业务代码经该声明调用。
   - `Alias`：旧路径别名，指向一个 `Typed` 主端点；客户端统一调用主端点。
   - `Raw`：不建类型化声明（服务端渲染页、静态资源、SPA 回退），只经专家模式的原始请求访问。

   没有登记的端点处于 `Pending`（尚未施工），与 `Raw` 一样只经专家模式访问；施工该端点所属的能力时，把它登记为上述三种之一。发布构建中没有 `Pending` 端点（§13）。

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
6. 旧路径中没有主端点对应的条目按能力判定：提供独有能力的定为 `Typed`，归入所属领域；其余定为 `Raw`。
7. DTO、Parser 与 fixtures 按快照文档、实例 schema 与脱敏后的真实响应编写；fixtures 统一放在 `core:testing`。

## 3. 服务端版本兼容

兼容配置只有一处：`core/contract` 的 `compat/CoreCompatibility.kt`，含三个常量。

| 常量 | 含义 | 使用方 |
|---|---|---|
| `LIVE_TEST_TARGET` | 实机测试针对的 Core 版本 | liveTest 套件开始前核对实例版本，不一致即终止并给出两边版本 |
| `MIN_SUPPORTED` | 支持的最低 Core 版本（含） | 会话握手 |
| `MAX_SUPPORTED` | 已验证的最高 Core 版本（含） | 会话握手 |

1. 兼容判定只用下限与上限两个边界。版本按 PEP 440 规则排序（含 dev、pre、post 段），比较器 `CoreVersion` 与常量放在同一文件。
2. 握手读取服务端主程序版本：低于下限，会话进入 `Incompatible`，界面给出服务端版本与支持范围，不进入功能页面；高于上限，会话照常就绪，全局显示"版本未经验证"提示；处于范围内为正常状态。
3. Core 的具体版本号只出现在这三个常量里。架构文档、测试注释、默认值和界面文案都不写 Core 的具体版本号，需要展示时读取常量。比较器的单元测试可以使用任意构造的版本字符串，它们只验证排序规则。
4. 支持范围变化时只修改这三个常量，并在同一次改动里更新受影响的契约与 fixtures。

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
    - `shell/`：应用外壳，含启动状态机、顶层导航、全局搜索覆盖层、应用锁界面、全局提示条
    - `platform/security/`：基于 Android Keystore 的 TokenVault 实现
    - `platform/lock/`：应用锁的解锁对话与可用性探测（生物识别与设备凭据）
    - `platform/webview/`：沙箱网页宿主，WebView 的唯一位置
    - `platform/network/`：本地网络访问判定与权限状态
    - `platform/transfer/`：长时传输的后台执行与通知
    - `platform/image/`：按会话构建的图片加载器
    - `platform/logging/`：`Logger` 实现
    - `platform/locale/`：按应用语言的读写
    - `platform/storage/`：DataStore 文件位置
    - `di/`：应用级依赖注入装配
  - `src/main/res/`：应用资源，含 `xml/network_security_config.xml`、`xml/backup_rules.xml`、`xml/data_extraction_rules.xml`
- `core/`
  - `common/`、`contract/`、`security/`、`network/`、`data/`、`session/`、`liveinstance/`：JVM 模块
  - `designsystem/`、`ui/`、`form/`、`navigation/`：Android 模块
  - `testing/`：测试替身与 fixtures
- `feature/`：`connection/`、`home/`、`statistics/`、`config/`、`plugins/`、`resources/`、`memory/`、`chat/`、`journal/`、`agent/`、`monitor/`、`transfer/`、`system/`、`expert/`、`settings/`
- `tools/contract-extract/`：`:tools:contract-extract`
- `tools/gen-endpoints/`：`:tools:gen-endpoints`
- `tools/gen-icons/`：`:tools:gen-icons`
- `benchmark/`：`:benchmark`
- `docs/ARCHITECTURE.md`：本文档
- `docs/construction/adding-a-feature.md`：新增 feature 模块的施工模板
- `docs/development/extracting-mai-contract.md`：契约提取与本机实例工作流的使用说明
- `docs/development/maibot-frontend-display-rules.md`：麦麦设置展示层的规则表、生成过程、前端特例采纳清单与维护流程
- `README.md`、`README.en.md`、`AGENTS.md`、`CLAUDE.md`、`.gitignore`、`.editorconfig`

## 5. 模块

### 5.1 模块职责

| 模块 | 目录 | 类型 | 职责 |
|---|---|---|---|
| `:app` | `app/` | Android 应用 | 应用外壳、平台适配实现（`platform/*`）、依赖注入装配、运行时依赖清单生成（§11.5）；唯一依赖全部 feature 的模块 |
| `:core:common` | `core/common/` | JVM | `ApiResult` 家族、`Logger` 接口、协程调度器与 `Clock` 抽象、通用值类型、图标的稳定标识 `MaiIconRef`、应用锁的锁定判定、单调时钟与应用版本值类型；界面使用的平台能力接口（`platform` 包：解锁、应用锁可用性、应用语言），由 `:app` 的 `platform/*` 实现；`LinkOpener` 的接口也在这里定义，实现放在 `core:ui`；`diagnostics` 定义基准场景、事件、报告与控制接口 |
| `:core:contract` | `core/contract/` | JVM | 按服务端领域分包的 DTO、Parser 与类型化声明（Api 接口可带 Retrofit 注解；`RealtimeEndpoint`、`StreamEndpoint`、`TransferEndpoint`、`ImageEndpoint`）、WebSocket 帧与事件类型、请求参数的客户端预设（如模型提供商模板）；`generated/Endpoints.kt`、`EndpointDispositions.kt`、`compat/CoreCompatibility.kt` |
| `:core:security` | `core/security/` | JVM | `Secret`（含 `@ExposedSecretApi` 准入注解与 JSON 序列化器）、`CredentialRef`、`TokenVault` 接口、`VaultKeyProvider`（密钥来源的可注入接口） |
| `:core:network` | `core/network/` | JVM | 连接值类型（`ServerEndpoint`、`TrustPolicy`）、`BackendSession` 与其工厂、请求管线、实时通道 `RealtimeChannel`、NDJSON 流读取 `StreamReader`、文件传输通道 `TransferChannel`、原始请求 `RawRequests`、错误建模、`AuthEvents` |
| `:core:data` | `core/data/` | JVM | 本机持久化：实例档案、应用设置、编辑器草稿、传输记录；DataStore + kotlinx.serialization（§8） |
| `:core:session` | `core/session/` | JVM | 当前实例、握手、登录与登出、实例切换、会话状态机；向 feature 提供当前 BackendSession |
| `:core:liveinstance` | `core/liveinstance/` | JVM | 本机 MaiBot 实例的统一访问接口 `LiveMaiBot`（端点、凭证、会话、Api 实现），实例目录校验、清理与凭证读写，`startLiveInstance` 与 `stopLiveInstance` 任务（§13 第 3 条） |
| `:core:designsystem` | `core/designsystem/` | Android | 主题装配与设计令牌（颜色、间距、深度、纹理、排版、动效、反馈）、五种承载面与按压反馈、图标集与字体、字体与图标的许可数据、基础组件（`Mai*`） |
| `:core:ui` | `core/ui/` | Android | 与业务无关的复合界面能力（§11.5）、页面模板与首页卡片宿主（§11.2）、`MediaSource`（§6.6）；第三方界面库只在本模块内部使用 |
| `:core:form` | `core/form/` | Android | 动态表单引擎，以及服务端两种配置 schema 方言到表单模型的适配 |
| `:core:navigation` | `core/navigation/` | Android | 全部 NavKey、模块描述、导航器、场景策略 |
| `:core:testing` | `core/testing/` | JVM | 测试替身（`FakeClock`、`FakeMaiBotServer`、各 Store 与 `TokenVault` 的替身）、测试会话构建、契约声明扫描（契约覆盖测试与 liveTest 共用）；通过 api 重新导出 fixtures 与本机实例访问接口 |
| `:core:testing:fixtures` | `core/testing/fixtures/` | JVM | 唯一的脱敏 JSON 资源与 `Fixtures` 读取器，不含测试运行库；公开包名保持 `io.github.chinokou.maipanel.core.testing` |
| `:feature:<name>` | `feature/<name>/` | Android | 一个能力区域的页面、ViewModel 与领域逻辑（§7.1） |
| `:tools:contract-extract` | `tools/contract-extract/` | Kotlin JVM 应用 | 从锚定 commit 的源码克隆静态导出契约事实，与 `local.properties` 指定的本机实例比对并捕获 schema（§2、§13 第 3 条） |
| `:tools:gen-endpoints` | `tools/gen-endpoints/` | Kotlin JVM 应用 | 从契约快照生成 `Endpoints.kt` |
| `:tools:gen-icons` | `tools/gen-icons/` | Kotlin JVM 应用 | 从图标源文件生成 `MaiIconsGenerated.kt` |
| `:benchmark` | `benchmark/` | Android 测试 | Baseline Profile 生成与 Macrobenchmark |

JVM 模块不依赖 Android SDK，单元测试直接在 JVM 上运行。Android 平台能力（Keystore、WebView、权限、前台任务、文件位置）在 JVM 模块中以接口表达，由 `:app` 的 `platform/*` 实现。

### 5.2 依赖方向

```mermaid
flowchart TD
    app[":app"] --> feature[":feature:*"]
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
    network --> security[":core:security"]
    contract --> common[":core:common"]
    security --> common
    ui --> common
    navigation --> common
```

图中省略可由传递关系得出的边；直接依赖以下表为准，表外的依赖一律不允许。任何模块都可以用 `testImplementation` 依赖 `:core:testing`。

| 模块 | 允许的直接依赖 |
|---|---|
| `:core:common` | 无 |
| `:core:contract` | `common`、`security` |
| `:core:security` | `common` |
| `:core:network` | `common`、`contract`、`security` |
| `:core:data` | `common`、`security`、`network` |
| `:core:session` | `common`、`contract`、`security`、`network`、`data` |
| `:core:liveinstance` | `common`、`security`、`network`、`session` |
| `:core:designsystem` | `common` |
| `:core:ui` | `common`、`designsystem` |
| `:core:form` | `common`、`contract`、`security`、`designsystem`、`ui` |
| `:core:navigation` | `common` |
| `:core:testing` | `common`、`contract`、`security`、`network`、`data`、`session`、`liveinstance`、`testing:fixtures`（api） |
| `:core:testing:fixtures` | 无 |
| `:feature:<name>` | `common`、`contract`、`network`、`data`、`session`、`designsystem`、`ui`、`form`、`navigation`；`:feature:connection` 另可依赖 `security` |
| `:app` | `:core:testing` 以外的全部 `core` 模块与全部 `feature` 模块；`testing:fixtures` 仅允许 debugImplementation 与 diagnosticImplementation |
| `:tools:contract-extract` | `liveinstance` |
| `:tools:gen-endpoints` | 无 |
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
3. 依赖规则由 module-graph-assert 插件（`com.jraska.module.graph.assertion`）检查：插件应用在根项目上，对全部模块按 §5.2 的允许依赖表检查经 `api`、`implementation`、`compileOnly`、`runtimeOnly` 及其构建类型变体声明的模块依赖，并开启 `assertOnAnyBuild`，检查在构建的配置阶段执行。configuration cache 命中时配置阶段被跳过；模块依赖的任何变化都要修改构建脚本或约定插件，缓存随之失效，检查重新执行。
4. `core` 模块使用的约定插件开启 Kotlin explicit API 模式（R13）；feature 与 `:app` 不开启。
5. 应用的 `versionCode` 与 `versionName` 由 `maipanel.android.application` 从版本目录读取。
6. 测试源集的模块依赖单独检查：根构建在配置阶段检查名字含 `test` 的配置（`testImplementation`、`testDebugImplementation`、`androidTestImplementation` 等）中直接声明的项目依赖，只允许 `:core:testing`；`:benchmark` 以测试目标方式依赖 `:app`，不受这条检查限制。
7. Android 模块的 Robolectric 沙箱 SDK 与图形模式由约定插件生成为单元测试的 `robolectric.properties`，SDK 取值来自版本目录；模块不手写该文件，单个测试类可用 `@Config` 覆盖。
8. `:core:testing:fixtures` 的直接依赖声明由根构建检查，仅允许 `:core:testing` 的 api 与 `:app` 的 debugImplementation、diagnosticImplementation。module-graph-assert 同时检查 diagnosticApi、diagnosticImplementation、diagnosticCompileOnly、diagnosticRuntimeOnly。

### 5.4 硬性规则

| 编号 | 规则 |
|---|---|
| R1 | feature 之间不互相依赖；跨能力区域跳转只经 `core:navigation` 的 NavKey |
| R2 | JVM 模块不依赖 Android 模块 |
| R3 | `core:designsystem`、`core:ui`、`core:navigation` 不依赖 `contract`、`network`、`data`、`session` |
| R4 | contract Api 接口可以带 Retrofit 注解；`Call`、`Response`、`OkHttpClient`、`RequestBody` 等运行时类型不出现在任何业务公开 API 中；Api 方法返回 `ApiResult` 家族 |
| R5 | Token、Cookie 值、设备凭证与网络密钥只以 `Secret` 表示，原值只在 `core:security` 的 `Secret` 内部可读；读取原值的 `@ExposedSecretApi` 准入只出现在 `core:security`、`core:network`、`core:session`、`app/platform/security` 与 §9.2 的凭证页面；凭证不进入日志、普通界面状态和业务持久化 |
| R6 | API 与网络错误建模为 `ApiResult`；宽容解析只发生在 `core:contract` 的 DTO 与 Parser 层 |
| R7 | 401、429、WS 4001 只经 `core:network` 的 `AuthEvents` 发出，由 `core:session` 消费；调用点不自行重试 |
| R8 | WebView 只出现在 `app/platform/webview` |
| R9 | 项目使用的版本号只写在四处：`gradle/libs.versions.toml`（依赖、插件、SDK 级别、Java 版本、应用版本）、`CoreCompatibility.kt`（Core 支持范围）、Gradle 启动配置（Gradle 与运行它的 JDK）、`settings.gradle.kts` 的 plugins 块（settings 插件）；其他代码、测试、注释、文档与默认值都不写这些版本号，§1 的不变项除外 |
| R10 | feature 不直接使用 Material3 与图标库，界面元素只来自 `core:designsystem`、`core:ui` 与 `core:form`；其他第三方界面库（图表、Markdown、编辑器、媒体播放）只在 `core:ui` 内部使用；图片加载库由 `core:ui` 与 `app/platform/image` 使用（§12） |
| R11 | 一个 BackendSession 的请求只发往该会话的端点；请求管线把目标不同源的请求当作编程错误，就地崩溃 |
| R12 | 生成物禁止手改 |
| R13 | `core` 模块开启 Kotlin explicit API 模式，公开声明都显式写出可见性与类型 |

1. R1–R3 由模块依赖检查（§5.3）保证。
2. R4 与 R6 中"Api 方法返回 `ApiResult` 家族"由契约覆盖测试（§2）保证；R4、R5、R6、R7、R8 另由架构测试检查：架构测试使用 Konsist，放在 `:app` 的单元测试中，随 `testDebugUnitTest` 运行。R6 的检查对象：kotlinx.serialization 的 `Json` 配置实例只在 `core:contract`（服务端数据）与 `core:data`（本机文件）定义。
3. R5 的类型基础：凭证只以 `Secret` 表示，`toString` 输出掩码，读取原值的 API 需要 `@ExposedSecretApi` 准入；准入只出现在 `core:security`、`core:network`、`core:session`、`app/platform/security` 与 §9.2 的凭证页面。请求体以 `Secret` 为字段类型，由 `core:security` 的序列化器写出原值，调用方不需要准入。
4. R9 的 Gradle 启动配置是 `gradle/wrapper/gradle-wrapper.properties` 与 `gradle/gradle-daemon-jvm.properties`：两者在构建脚本执行之前就被读取，无法引用版本目录，只经 `wrapper` 与 `updateDaemonJvm` 任务更新；settings 插件在版本目录可用之前解析，版本只能写在 plugins 块中。描述平台行为适用范围的 Android 版本（如"Android 13 及以上"）不属于 R9 所指的版本号。
5. R10 的结构基础：Material3 与图标库只由 `core:designsystem`、`core:ui`、`core:form`、`core:navigation` 与 `:app` 声明，其他第三方界面库只由 `core:ui` 声明（图片加载库另由 `:app` 声明），一律用 `implementation`；`core:navigation` 可以声明 `material3-adaptive-navigation3`（导航场景策略）与 `navigation3-ui`；`Mai*` 组件与 `core:ui` 组件的公开签名只使用 Compose 基础类型和本项目类型。feature 的编译类路径上因此看不到这些库。
6. R12 的检查：生成物带内容校验值，校验值按端点数据计算，与代码格式无关；契约覆盖测试重新计算并比对，手改即失败。运行时依赖清单同样是生成物：由 `:app` 的构建任务从运行时类路径生成，`:app` 的单元测试检查每个构件都有许可映射、被引用的许可文本非空。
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
        CredentialRef credential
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
        RawRequests raw
        close()
    }
    BackendProfile --> ServerEndpoint
    BackendProfile --> TrustPolicy
    BackendSession --> ServerEndpoint
```

1. `BackendProfile`（`core:data`）是持久化的实例档案，只保存非敏感信息；凭证以 `CredentialRef` 引用 TokenVault 中的条目，`cleartextAcknowledged` 记录明文确认，`autoLogin` 记录启动时是否自动连接。访问令牌是否写入 TokenVault 由保存时的“记住令牌”选项决定：关闭时令牌只存在于内存缓存，握手保留缓存，进程结束后需要重新输入；不在档案中保存令牌原文与这个选项。
2. `BackendSession`（`core:network`）是运行期会话，由 `BackendSessionFactory` 以端点、信任策略和凭证提供者构建，不依赖任何 Store。实例编辑页的"测试连接"与 liveTest 用同一个工厂处理未保存的输入。
3. 一个 BackendSession 持有一套 OkHttp 客户端与 Retrofit 实例：普通请求、流式请求与 WebSocket 共用连接池；`api(type)` 按 contract Api 接口类型提供实现，`realtime`、`streams`、`transfers` 与 `raw` 分别是 `RealtimeChannel`（§6.5）、`StreamReader`、`TransferChannel` 与 `RawRequests`（§6.6）；`close()` 释放全部连接与订阅。
4. `core:session` 持有当前会话，feature 通过它取得 BackendSession。实例切换时旧会话关闭，新会话的 id 改变，界面层据此重建（§10.3）。
5. 保存实例经 `SessionController.saveProfile` 在会话互斥量中完成：先写入实例档案，再按“记住令牌”写入内存凭证与 TokenVault，最后按结果决定是否重新握手。不记住令牌时删除已有条目，令牌只留在内存缓存，握手保留缓存。重新握手的条件是新实例、当前实例的连接参数或凭证发生变化、当前会话尚未就绪；编辑其他实例与只改显示名不重新握手。结果按 `ProfileSaveOutcome` 返回档案、凭证写入是否失败与会话状态；凭证写入失败时内存中保留用户输入的令牌，`saveCachedCredential` 据此重试保存且不发送服务器请求。
6. 服务器维护经 `ConnectionMaintenanceController` 执行，领域动作在 `SessionController` 上：`changeToken`、`regenerateToken`、`resetSetup`、`completeSetup` 与 `saveCachedCredential`。每次动作先校验目标仍是当前实例，目标已变化时返回 `MaintenanceOutcome.TargetChanged`；本地保存失败与会话未就绪分别由 `MaintenanceOutcome.Completed` 的 `localSaveFailed` 与会话状态表达，不折叠成单一失败。

### 6.2 会话状态机

```mermaid
stateDiagram-v2
    [*] --> NoProfile
    NoProfile --> Connecting: 添加并选中实例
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
6. 删除当前实例由 `SessionController.deleteProfile` 执行：有活动会话时先做不发状态事件的内部登出（auth/logout 与清凭证），再删除凭证与档案，随后 `handshake()` 因没有当前档案发布 `NoProfile` 并关闭会话；删除不经过 `NeedsLogin`，不产生要求会话却已没有会话的中间态。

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
2. 登录在 `NeedsLogin` 且存在活动会话时发起：把用户输入的原始 Token 提交到 auth/verify；成功后按“记住令牌”写入 TokenVault 或只保留内存缓存，再重新握手。服务端返回 429 时进入带等待时间的 `NeedsLogin`，等待结束前不允许再次提交。
3. 认证 Cookie 只有 `maibot_session` 一个。值按服务端规则编码：Token 含非 ASCII 字符时做百分号编码。
4. 登出要求存在活动会话：调用 auth/logout，清空内存凭证，会话回到 `NeedsLogin`；TokenVault 条目保留，登录页回填已保存的令牌；会话保留，登录页继续使用它。
5. 服务器维护：`changeToken`、`regenerateToken`、`resetSetup` 与 `completeSetup` 由实例编辑页的维护区经 `ConnectionMaintenanceController` 发起，动作本身在 `SessionController` 上执行，只在 `Ready` 或 `SetupRequired` 时可用。auth/update 与 auth/regenerate 成功后旧令牌立即失效，客户端先写内存缓存再写本机存储，随后握手；握手失败只改变会话状态，本地写入失败按业务失败返回并保留内存中的新令牌供重试保存。regenerate 的新令牌在响应体中，由 `CredentialReveal` 在 `SecureWindow` 中显示一次；重置首次配置并换新令牌时，新临时令牌只在响应的 `Set-Cookie` 中下发，请求期间进入接收状态、结束后取出，没有收到时返回契约失败并进入 `NeedsLogin`。动作执行前校验目标仍是当前实例，目标变化时返回目标已变化而不写入服务器；动作寿命由界面作用域持有，清除 entry ViewModel、更换 session id 后结果仍保留在维护状态中，确认或切换目标后清理。删除当前实例的流程见 §6.2 第 6 条。
6. 首次配置的最后一步调用 `SessionController.completeSetup`：前置为 `SetupRequired` 且不需要自定义令牌，成功后调用 setup/complete 并重新握手；服务端返回的首次配置状态决定会话进入 `Ready` 或仍为 `SetupRequired`。模型配置写入返回 500 且提示热重载失败时，客户端重新读取模型配置，本次提交的提供商名称、基础地址与 `client_type`，以及提交的全部模型项都与重新读取结果一致时，先向用户显示"已保存、运行时未生效"提示，用户确认后才调用 setup/complete；不一致时按失败处理。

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
2. User-Agent 为 `MaiPanel/<应用版本>`，不含 bot、crawler、spider 等字样；`liveTest` 的诊断请求使用固定的套件标识，不读取应用版本（R9）。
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
3. 生命周期按订阅计数：第一个订阅或调用时建立连接，最后一个订阅结束后经过宽限期关闭。页面按生命周期收集，应用进入后台时连接随之关闭。
4. 服务端不主动发心跳。客户端定时发送 ping，超时未收到 pong 即判定断开，按有上限的退避重连；重连后自动恢复全部订阅，并向订阅方发出"已重连"事件。
5. 对外 API 是 `RealtimeChannel` 的 `subscribe(domain, topic): Flow<Event>` 与 `call(domain, method, payload, session): ApiResult<Response>`；`session` 是帧顶层字段，`chat` 域必需。`Event` 包含 contract 定义的域事件、"已重连"事件与 `Undecodable` 事件；应答是 contract 类型。
6. 订阅域先收到快照，再收到增量事件。`maisaka_monitor` 的增量编码由 `core:network` 的域解码器还原为完整快照，feature 只接收完整状态。
7. 断线后服务端清理该连接下的全部聊天逻辑会话；`feature:chat` 收到"已重连"事件后重新打开会话。语义恢复属于领域，通道只负责连接与订阅。
8. 单个帧解码失败时，订阅方收到携带原始帧的 `Undecodable` 事件，订阅继续；feature 把它显示为可查看原始内容的条目，原始帧不写入日志。增量编码损坏时服务端主动关闭连接，按断线重连处理。

### 6.6 流、传输、轮询与原始请求

1. NDJSON 响应（自更新检查流、AI 文档搜索）以 `StreamEndpoint` 声明，声明给出方法、路径模板、请求类型与元素类型。`StreamReader` 执行它：`read(endpoint, request): Flow<ApiResult<T>>`，每行一个 JSON 对象，解码成功发出 `Success`；单行解码失败发出一次 `Failure(Contract)` 后继续读取；连接或 HTTP 错误发出 `Failure` 并结束流。
2. 上传与下载以 `TransferEndpoint` 声明。上传：multipart（表情包、头像、用户表情、数据导入、插件包、扩展页面上传）与原始字节请求体（文件上传、聊天附件、桌宠皮肤压缩包）。下载：导出包与文件。两类都经 `TransferChannel`：上传从 `Source` 读取，下载向 `Sink` 写入；进度以 `Flow` 发布，结果以 `ApiResult` 返回，可取消。上传响应自身的信封由声明的 `responseEnvelope` 给出，成功应答里的 `success:false`/`valid:false` 转成业务失败；下载不解析响应体。
3. 文件传输令牌（`/api/files/transfers/{token}`）是短时有效、处于 Cookie 鉴权之外的凭证，只由 `TransferChannel` 使用。下载令牌在有效期内可重复使用，支持单段 Range，过期后重新调用下载准备端点换取新地址；上传令牌只能使用一次。原始请求不允许访问这个路径：检查在请求管线拼接 `basePath` 之后对最终 URL 做，包含编码形式的分隔符与点段（§6.4）。
4. 续传：下载从本机已写入数据的长度继续，并以开始时记录的 ETag 确认服务端文件未变，不一致时从头下载；不支持 Range 的下载（导出包）与全部上传在中断后从头开始。
5. 图片与媒体端点以 `ImageEndpoint` 声明。`core:ui` 的 `MediaSource` 有两种形式：会话路径形式（相对当前会话端点的路径与查询）由 feature 从 `ImageEndpoint` 生成，`app/platform/image` 经当前会话加载（§12）；内联形式（字节或 data URI，附内容类型）承载消息内嵌的图片与语音、专家模式的响应字节，直接解码。两种形式都交给媒体组件。
6. 服务端长任务（数据迁移、记忆导入、检索调优、插件安装、远程电脑操作）的任务列表与进度显示在所属能力区域的页面中，由该 feature 轮询任务状态或订阅对应实时域，随页面生命周期启停。本机发起的长时传输交给后台执行（§12），进度显示在 `feature:transfer` 的页面与系统通知中。
7. 原始请求 `RawRequests`：对当前会话端点执行任意方法、路径、查询与请求体，供专家模式使用；不允许设置 `Cookie` 与 `Authorization` 头；响应以状态、头、原始字节和内容类型返回。

### 6.7 可达性与连接方式

1. 本地网络访问：应用以 Android 17 及以上为目标平台时，访问局域网地址需要运行时权限 `ACCESS_LOCAL_NETWORK`，未授权的 TCP 连接表现为超时。`LocalNetworkGate`（接口在 `core:session`，实现在 `app/platform/network`）依据系统网络信息判定目标地址是否属于本地网络、是否已授权；系统版本没有该权限时恒为已授权。目标属于本地网络且未授权时，会话进入 `LocalNetworkPermissionRequired`，由应用外壳请求系统授权后重试。
2. 明文 HTTP：网络安全配置在 base-config 允许明文，是否使用由实例档案决定。`http://` 端点必须在实例编辑页或连接页经用户确认，确认结果存为 `cleartextAcknowledged`；`BackendSessionFactory` 拒绝为未确认的明文端点构建会话，视为编程错误。连接页对非回环 `http://` 地址显示风险提示，提交即视为确认；`localhost` 与 `127.0.0.0/8` 是本机回环地址，不显示提示，也不要求确认。
3. TLS：`TrustPolicy.System` 使用系统证书；`PinnedCertificate` 只信任指定证书指纹。首次连接自签名证书时显示指纹，用户确认后写入实例档案。
4. 连接方式：直连时，目标连接信息就是实例档案的端点。其他连接方式（如 EasyTier）属于 BackendProfile 的连接方式与连接生命周期，解决的是 MaiBot 端点的可达性。新增一种连接方式时：BackendProfile 增加连接方式字段，默认值为直连；`core:session` 负责建立、观察和关闭这段网络连接，并向会话提供可用的目标连接信息；`core:network` 只接收目标连接信息，不感知连接方式。该连接方式的模块、配置字段、导航入口与页面随第一个真实任务一起创建。

## 7. 服务端领域

### 7.1 领域表

能力归宿决定页面与任务流程放在哪个模块。feature 可以调用任何领域的 contract 声明：跨领域展示数据时直接调用，不依赖另一个 feature。路径模式中的 `**` 匹配零个或多个路径段；端点索引的每个条目只属于表中一行，每个端点的处置以 `EndpointDispositions` 为准。

| 服务端领域（路径） | contract 包 | 通道 | 能力归宿 |
|---|---|---|---|
| 认证与初始化（`/api/webui/` 下的 `auth/**`、`setup/**`、`health`、`version-compatibility`、`ws-token`） | `auth` | HTTP | 握手：`core:session`；ws-token：`core:network`；登录、首次配置向导（设置令牌、资料与模型步骤、标记完成）、访问令牌管理：`feature:connection` |
| 实时（`/api/webui/ws`） | `realtime` | WebSocket | 通道：`core:network`；各实时域见 §7.2 |
| 本地聊天与聊天流（`/api/chat/**`，适配器策略除外） | `chat` | HTTP、WebSocket `chat` 域 | `feature:chat` |
| 适配器策略（`/api/chat/adapters/**`） | `chat` | HTTP | `feature:plugins`（适配器管理） |
| 表情包与头像（`/api/webui/emoji/**`、`/api/webui/avatar/**`、`/api/webui/user-emojis/**`） | `emoji` | HTTP、multipart、图片 | 表情包库：`feature:resources`；用户表情与 WebUI 用户头像：`feature:chat`；头像图片加载：`app/platform/image` |
| 远程电脑（`/api/webui/computer/**`） | `computer` | HTTP、画面轮询、任务轮询 | `feature:agent` |
| Agent（`/api/webui/agent/**`） | `agent` | HTTP、事件轮询 | `feature:agent` |
| 配置（`/api/webui/config/**`、`/api/webui/mcp/**`） | `config` | HTTP | `feature:config`；首次配置向导读取 schema 与 bot、personality 分区并整份写入模型配置：`feature:connection`；MaiSaka Prompt 预览（`config/maisaka-prompt-preview`）：`feature:monitor` |
| 模型（`/api/webui/models/**`） | `models` | HTTP | `feature:config`；首次配置向导按地址拉取模型列表：`feature:connection` |
| 语料（`/api/webui/` 下的 `expression/**`、`jargon/**`、`person/**`、`learning/**`） | `corpus` | HTTP、multipart | `feature:resources` |
| 数据迁移（`/api/webui/data-transfer/**`） | `datatransfer` | HTTP、multipart、下载、任务轮询 | `feature:transfer` |
| 桌宠皮肤（`/api/webui/desktop-pet/**`） | `desktoppet` | HTTP、原始字节上传 | `feature:resources` |
| 文件（`/api/webui/files/**`、`/api/files/transfers/{token}`） | `files` | HTTP、原始字节、传输令牌 | `feature:transfer`；聊天附件：`feature:chat` |
| 记忆（`/api/webui/memory/**`） | `memory` | HTTP、multipart、任务轮询、带请求体的 DELETE | `feature:memory` |
| 推理过程（`/api/webui/reasoning-process/**`） | `reasoning` | HTTP | `feature:monitor` |
| 统计（`/api/webui/statistics/**`） | `statistics` | HTTP | `feature:statistics`；首页统计卡片经 `HomeCard` multibinding 注册，由 `:app` 汇总 |
| 系统（`/api/webui/system/**`、`/api/webui/news`、`/api/webui/search/ai/stream`） | `system` | HTTP、NDJSON | `feature:system`；本地存储卡片经 `HomeCard` multibinding 注册；公告（`/api/webui/news`）、实例状态（`system/status`）与更新提示（`system/update-notice/**`）：`feature:home`；推理监控媒体（`system/maisaka-monitor/media/**`）：`feature:monitor` |
| Bot 账号（`/api/webui/bot-accounts/**`） | `system` | HTTP | `feature:config` |
| 插件（`/api/webui/plugins/**`） | `plugins` | HTTP、multipart、WebSocket 进度 | `feature:plugins`；首页卡片：`feature:home` 的卡片宿主 |
| 记忆旧前缀兼容族（`/api/` 下的 `config`、`config/auto_save`、`edge/**`、`episodes/**`、`graph/**`、`import/**`、`memory/**`、`node/**`、`person_profile/**`、`query/**`、`retrieval_tuning/**`、`runtime/**`、`save/**`、`source/**`、`timeline/**`） | 无 | 无 | `Alias`，主端点在 `/api/webui/memory/**`；没有主端点对应的条目按 §2 判定 |
| 配置兼容族（`/api/config/raw`、`/api/config/schema`、`/api/config/schema/bot`） | 无 | 无 | `Alias`，主端点在 `/api/webui/config/**` |
| 非 API 路由（`/maibot_statistics.html`、`/robots.txt`、SPA 回退） | 无 | 无 | `Raw`，经专家模式访问 |

配置领域的数据面包含主配置、模型、Prompt、适配器配置、MCP 与 Bot 账号，但当前 `feature:config` 提供的“麦麦设置”与“模型管理”两个模块只承载 Bot 主配置与模型配置的页面。MCP 与插件管理接口的页面属于后续页面，端点归宿见上表（MCP 归 `feature:config`，插件管理归 `feature:plugins`）；Prompt、适配器配置文件与 Bot 账号页面同样由后续页面承载，不由这两个模块承载。麦麦设置的导航是概览一级行、组、页签、页面。三个组的文案为「常用」「全部」「特殊」。概览是与三个组同级的一级可选中行，初始选中概览；点击概览时若当前编辑域有草稿，先走丢失确认并销毁当前域，随后显示只读概览；概览不显示保存胶囊与保存按钮，面包屑只有「概览」。常用组面向日常使用，页签为身份与人格、聊天与回复、记忆与学习、消息与显示、共享组；全部组是一个页签，收纳 schema 中除 `mcp` 外的全部顶层分区；特殊组的页签为源文件编辑，调试、实验性功能、插件只在全部组出现。侧栏按手风琴展开，同时只展开一个组；组行只负责展开与收起，不切换编辑域。只有一个页签的组且该页签有页面行时，组行直接展开页面行，不显示中间的页签行；只有一个页签且该页签没有页面行时，保留该页签行作为可选中入口。多页页签点击只展开与收起页面行，不切换编辑域、不自动选中第一页；单页页签点击直接进入编辑域；页面行点击切换编辑域并选中页面。缩进按概览行与组 0、页签 24dp、页面 48dp 逐层增加，分支子页继续加 24dp；图标只显示在侧栏视觉第二层（depth 1）：常用组与特殊组是页签行，全部组隐藏页签行后直接展开的分区行也属于这一层，概览一级行、组行与更深的页面、分支子页不显示图标；组行、多页页签与分支页面显示展开与收起图标，概览与单页页签没有箭头；选中底色只给概览、当前页签与当前页面，对勾只出现在实际打开的概览、页面与没有页面行的页签上。面包屑从页签或页面路径开始，不再显示一级组文案：常用组显示页签名，全部组显示页面路径，特殊组显示「源文件编辑」，概览显示「概览」。每个页签是一个编辑域，概览不构成编辑域。页面标题取 `uiLabel`、`uiSubLabel`、`uiRootSubLabel` 与 `classDoc`；`uiParent` 生成子分区页面，`uiUseSubTabs` 的对象字段生成子页；有子页的分区在导航里是只负责展开与收起的分支节点，根页面是展开后的第一个子项；页签只有一个顶层分区且该分区是分支时，它的子项提升为页签页面。常用组的身份与人格、聊天与回复、记忆与学习、消息与显示四个页签是组合编辑域：每个页签在目录里只有一个固定页面，页内块、字段组、字段表面与排除表由页面规格声明，不使用 schema 页面树；页面从第一个块直接开始，不渲染页面级标题与说明，页内导航由块标题、折叠块与块状态圆点承担。记忆与学习页只保留启用记忆系统、启用人物画像、启用启发式记忆、启用图片记忆四个记忆开关，其余 `a_memorix` 字段只在全部组编辑；表达与黑话各自保留学习配置，表情包合并为一个卡片并保留六个高频项，其余表情包与清理周期参数只在全部组编辑。聊天与回复页保留回复行为、上下文、回复频率、防抖与引用频率；对话提示词移至身份与人格页，私聊暂停、动态发言、快速反应、状态摘要字符上限与空闲退避只在全部组编辑。身份与人格页保留昵称与别名、人格与表达与对话提示词，人设库与备用表达只在全部组编辑。消息与显示页按「消息过滤与语音」「视觉与图片」「回复加工」组织高频开关与参数（纳入 `voice.enable_asr`、违禁词与正则、画质与大图处理及缓存清理开关、回复后处理开关、分割高频项及错别字开关与纠正引用）；多模态图片数、识图等待时间、图片清理周期与保留天数、打字速度、错别字概率调参、其余分段参数、关键词反应与桌宠只在全部组编辑。因此常用组没有页面行。特例只在 `feature:config` 的目录规则表声明：全局隐藏字段与分区、标题覆写、按页签的隐藏字段与标题覆写；隐藏字段只影响所属页签，共享组三个字段在记忆组合页的排除表里写明，只在共享组页签编辑。规则、生成过程与前端对照见 `docs/development/maibot-frontend-display-rules.md`。树中不使用横向页签。

### 7.2 实时域

| 域 | 形式 | 能力归宿 |
|---|---|---|
| `system` | 连接建立时下发 `ready` | `core:network`（诊断事件；连接就绪以 WebSocket 建立为准） |
| `chat` | `call`：打开与关闭会话、发送消息、修改昵称；事件推送 | `feature:chat` |
| `logs` | 订阅：快照 + 日志条目 | `feature:journal` |
| `plugin_progress` | 订阅：安装与更新进度 | `feature:plugins` |
| `plugin_runtime` | 订阅：插件装载状态变更信号 | `feature:plugins`（刷新运行时信息与扩展页面注册表） |
| `maisaka_monitor` | 订阅 + `call`（历史加载），增量编码 | `feature:monitor` |

监控页保留运行过程视图（推理过程与回放、推理监控），日志页展示原始输出（实时日志、筛选与跟随）。

### 7.3 插件扩展

1. 扩展页面注册表由 `feature:plugins` 读取，收到 `plugin_runtime` 信号时刷新；每个扩展页面作为动态模块进入首页与"全部应用"页（§10.2）。注册表声明的协议版本或能力超出客户端支持范围时，该页面显示不可用及原因。
2. 声明式页面：服务端下发 WebUINode 树（布局、文本、统计、进度、图片、表格、图表、分页与输入控件），附带 query 与 action 绑定、确认与轮询设置。`feature:plugins` 用 `core:ui` 与 `core:form` 原生渲染并执行绑定。
3. 自定义页面：HTML 文档由会话原生获取，放进沙箱网页宿主（§9.3）。页面与原生之间只有一条消息通道；`feature:plugins` 在这条通道上实现扩展 SDK 的 query、action、upload、navigate，遵守服务端规定的并发、超时与上传类型限制。
4. 配置页运行时组件（二维码、状态、动作）由 `feature:plugins` 渲染；插件首页卡片的内容（文本、对象或对象数组）由 `feature:home` 的卡片宿主注册，内容仍由 `feature:plugins` 提供。

### 7.4 接口能力归宿

1. `Typed` 端点的归宿是 §7.1 指定 feature 中的页面或任务流程。
2. 全部端点（含 `Alias`、`Raw` 与 `Pending`）都可在端点目录（`feature:expert`，从设置的开发者工具进入）访问：端点目录来自 `Endpoints.kt`，按领域分组、可搜索；请求编辑器填写路径参数、查询与请求体，经 `RawRequests` 执行；响应以 JSON 树、文本、十六进制、图片或 NDJSON 逐条显示；实时域控制台订阅任意域并显示原始帧。
3. 每个数据页面提供"查看原始数据"入口，打开专家模式并预填该页面使用的请求。
4. 专家模式按 HTTP 方法确认：GET 直接执行；POST、PUT、PATCH 执行前确认；DELETE 需要输入路径确认。

## 8. 本地数据

`core:data` 的每个 Store 对应一个 DataStore 文件，内容是带版本字段的 kotlinx.serialization JSON，版本变化时按迁移函数升级。DataStore 每次写入都重写整个文件，因此 Store 只保存体积小、变化不频繁的数据，并只在下表的时机写入。

| Store | 内容 | 写入时机 | 备份 |
|---|---|---|---|
| `ProfileStore` | 实例档案列表、当前实例 id | 用户编辑实例或切换实例 | 参与 |
| `PreferencesStore` | 主题模式与主题风格、动态色彩、应用锁开关与超时、首页模块与卡片的顺序和可见性、底栏挂载的模块标识与是否自定义 | 用户修改设置 | 参与 |
| `DraftStore` | 编辑器草稿（§11.6）；麦麦设置不使用 | 输入停顿、离开页面、应用进入后台；保存成功后删除 | 不参与 |
| `TransferStore` | 后台传输记录：方向、目标、本机文件位置、ETag、状态与结果 | 状态变化：创建、开始、暂停、失败、完成、取消 | 不参与 |

1. 传输进度只在内存中发布，供传输页面与通知显示，不写入 `TransferStore`；续传位置来自实际数据（§6.6）。
2. 界面语言由系统的按应用语言设置保存，不进入 `PreferencesStore`。
3. 服务端业务数据不保存本地副本：页面数据只在 ViewModel 内存中持有，随会话结束丢弃。图片使用图片加载器的磁盘缓存，按实例档案分目录。
4. 删除实例档案时，同时删除它的 TokenVault 条目、草稿、图片缓存目录与传输记录。
5. 草稿按实例 id 与编辑目标区分：同一实例的同一个目标至多一份草稿，值为修改过的字段路径与提交形态；首次配置的编辑目标是 `setup/bot`、`setup/personality` 与 `setup/models`。
6. TokenVault 数据、草稿、传输记录与全部缓存不参与备份。恢复到新设备后，实例档案还在、凭证不在，会话按"无凭证"进入 `NeedsLogin`。
7. DataStore 文件的位置由 `app/platform/storage` 提供。
8. `PreferencesStore` 的文档版本是 3；迁移链把旧版本逐级升级：版本 1 的文件在读取时删除 `pinnedAreaIds` 并升级到 2，版本 2 的文件只把版本号改为 3，底栏清单取默认空值，读取时按注册表挂载全部可挂载模块。写入一律是当前版本。版本未知或无法解析时按损坏文件处理，界面回到默认设置。
9. 开发期间未发布的新增字段直接进入当前设置文档模型并取默认值，不新增迁移级；推送前统一调整应用版本与各文档版本常量，只调整一次。现有迁移链保留，不回溯改写。主题模式与主题风格以字符串保存，读取时归一为枚举；非法取值只让该字段取默认值并记日志，其余字段照常读取，文件内容不改写。主题风格的默认值是千禧：`AppPreferences` 的默认值、文档缺少该字段时的回退与非法取值的回退都取同一个默认值，读取结果里的 `invalidFields` 只记录非法字段。

## 9. 安全边界

### 9.1 凭证

1. `Secret` 表示一切凭证，`toString` 输出掩码，读取原值需要 `@ExposedSecretApi` 准入（R5）。`CredentialRef` 是实例档案中保存的不透明引用。`TokenVault` 按 `CredentialRef` 存取 `Secret`。
2. `app/platform/security` 用 Android Keystore 生成的 AES-GCM 密钥加密 vault 文件，文件位于应用私有目录。密钥不绑定用户身份验证，应用锁定时后台传输仍能读取凭证。Keystore 密钥失效时清空 vault，全部实例进入 `NeedsLogin`。
3. 日志一律经 `core:common` 的 `Logger`：不写 Token、Cookie 与消息正文；请求日志只记录方法、路径模板、状态码与耗时。

### 9.2 界面中的凭证

1. 三类页面允许凭证出现在界面状态中：登录输入（已保存的令牌回填到令牌框，回填时不提供显示原文的切换，首次输入仍可切换；连接成功后清除）、凭证展示（`CredentialReveal`，如新生成的访问令牌）、专家模式的响应查看（任意响应都可能包含凭证）。凭证展示由 `ConnectionMaintenanceHost` 挂在实例编辑页之上，内容在 `SecureWindow` 中显示，关闭或确认后清理。登录页的“记住令牌”关闭时令牌不写入 TokenVault，只留在内存缓存。
2. 这三类页面强制 `FLAG_SECURE`，由 `core:ui` 的 `SecureWindow` 组件施加。复制凭证时剪贴板内容标记为敏感（Android 13 及以上）。预览样本与错误详情不包含凭证。
3. 应用锁是界面门禁：应用回到前台且超过超时时间时，应用外壳显示锁定页，经生物识别或设备凭据解锁；后台传输不受影响。
4. 麦麦设置读取整棵配置树（`BotConfigDto.config`），其中包含 MCP 与插件分区的凭证字段。这些值只随响应进入内存：不写入日志、不写入普通界面状态、不落本地存储；界面按 schema 的密码控件呈现，保存时按用户输入替换，读取原值仍受 R5 与本节第 1 条约束。
5. 应用锁开启期间窗口持续施加 `FLAG_SECURE`，最近任务缩略图与截图不含内容；锁定时锁定页覆盖在内容之上，内容被清除语义并拦截返回键，组合树保持不变。
6. 配置编辑页允许在界面中输入新密钥，已保存的密钥不得显示原值；密码输入留在 ViewModel，界面状态、表单投影与日志不含密钥。提供商摘要、模型摘要、任务摘要与联网服务摘要只给出“有密钥/无密钥”。配置页面不施加 `FLAG_SECURE`，允许系统截屏与录屏。源文件编辑整页替换页面内容并显示整份 TOML 原文，保存前展示整份差异并要求风险确认，它是删除配置键的唯一通道。

### 9.3 网页宿主

1. 沙箱网页宿主（`app/platform/webview`）使用独立的 WebView profile，不与其他网页共享 Cookie 与存储。
2. 禁止 file、content、intent scheme；JS bridge 只有白名单内的一条消息通道。
3. 页面没有网络访问：宿主拦截并拒绝全部网络请求，页面所需的数据只经消息通道获得。
4. 永不注入 `maibot_session` 或任何 WebUI 凭证。

## 10. 导航与应用外壳

### 10.1 应用状态

应用外壳按 `SessionState` 显示页面：未连接时显示连接页；`Connecting` 在连接页内显示进度；`LocalNetworkPermissionRequired`、`Unreachable`、`NotMaiBot`、`Incompatible` 与 `NeedsLogin` 的说明和可执行操作都显示在连接页内；`SetupRequired` 显示首次配置向导；`Ready` 显示主界面。启动时只在当前实例的 `autoLogin` 为 true 时自动连接；否则停在连接页，名称、地址与已保存的访问令牌预填当前实例，回填的令牌不提供显示原文的切换，首次输入仍可切换。连接页以名称、地址与访问令牌三栏承载首次连接与重新登录，并提供“自动登录”与“记住令牌”两个开关；历史连接从底部面板选择，面板顶部提供新建连接入口，选择后清空表单，从空白状态添加实例；选中已有实例后替换名称、地址与已保存的令牌，用户可以继续修改再登录。连接失败不离开页面。应用锁覆盖在全部状态之上。

设置读取有明确的三态：`Loading`、`Ready` 与 `Failed`。`Loading` 时只显示 `MaiStartupTheme` 提供的中性启动外观，主题风格取默认值、明暗跟随系统，不显示看似已完成初始化的主界面；读取完成后才按读到的设置创建内容主题，因此保存原版或千禧设置时第一帧业务内容即使用对应风格。读取失败显示可重试的启动错误页，应用锁初始化仍然生效，重试成功后进入主界面。设置读取状态与锁初始化都就绪后才解除启动覆盖。

### 10.2 主界面与模块目录

顶层目的地是首页与底栏挂载的模块：首页（`feature:home`）固定在最前，挂载的模块按设置顺序排在后面，一共不超过五个。设置、通知、未挂载的模块页与其余普通页面都压进当前顶层的 back stack，页面顶部提供返回；顶层的根页面没有系统返回。首页自己提供菜单入口、全局搜索入口与通知入口，设置入口在应用菜单里，通知入口带未读角标。

首页的顶部行（菜单、搜索、通知）在网格之外；网格里依次是实例卡、固定抽屉卡、可动小组件与底部的"编辑小组件"入口，随该网格滚动；内容区在宽窗口居中，单列时最宽 840dp、双列时最宽 1200dp。底部的"编辑小组件"入口是内容区居中一行文字，文字前有一个小图标，没有卡片外框与说明文字，可点击区域不小于 48dp。实例卡在卡内直接展示实例名称、连接状态、Core 版本与兼容结论，实例主体点击打开实例切换；版本与兼容结论没有二级页面、没有下拉图标，也不新增返回记录。小组件在网格之外准备，由宿主统一外框，详见本节末尾的小组件注册表。抽屉卡是固定卡片，内部用非惰性的行与列排布应用格：可见应用取容量内的前若干项，末尾是"更多"格；抽屉卡不进入小组件顺序与显示配置，不能隐藏或移动。容量是"列数乘二减一"，只计应用格，"更多"格不计入容量；5 列时 9 个应用加"更多"正好两行，4 列时 7 个应用加"更多"正好两行。列数按窗口宽度与字号缩放（宽度不小于 360dp 且字号缩放不超过 1.3 时 5 列，否则 4 列）。列数装不下的应用在"全部应用"页标为"未显示在首页"，"更多"格打开该页。实例卡下方一行是链路心跳：首页可见且会话就绪时每 3 秒用 `health` 探测一次，连续两次失败判定不可达，失败按 3、6、12、24 秒退避，身份不是 MaiBot WebUI 时单独标明。可达时绿点在心跳位置呼吸；不可达时停止呼吸并变红，身份不符时停止呼吸并变黄；卡片同时显示时延或状态文字。

模块由各 feature 以 Hilt multibinding 提供的 `ModuleDescriptor` 描述（稳定标识、分组、标题、简称、图标、搜索关键词、入口 NavKey、默认首页可见、是否可挂载）。字段只使用 Compose 与资源类型：图标是 `core:common` 的 `MaiIconRef`，标题与简称是字符串资源 id，关键词是字符串数组资源 id；feature 从 `core:designsystem` 的 `MaiIcons` 取得 `MaiIconRef`，`core:navigation` 因此不依赖 `core:designsystem`。首页自身的标识、标题、简称与图标定义在 `core:navigation` 的 `HomeModule`，外壳与 `feature:home` 共用一份。首页按本地化标题在分组内排序，未登记的标识在显示时忽略、在写入设置时清除，重复标识或缺少资源的注册表在首页布局仓库构造时失败。默认不显示在首页的模块保持隐藏，直到它的标识出现在已保存的首页顺序中。`mountable` 默认 false，只有拥有独立顶层页面的模块显式写 true；普通页面即使被声明为模块，也不能默认进入底栏。生产模块集合与可挂载集合由 `:app` 的注册表测试断言，新增模块时显式更新。插件扩展页面的动态条目属于后续计划，应用外壳用统一的插件图标显示。

底栏挂载的模块标识保存在应用设置里，顺序即底栏顺序；没有自定义过挂载时挂载全部可挂载模块，自定义之后读取时丢弃未登记、不可挂载、重复与超过四项的标识，写入时清除。挂载与卸载在"全部应用"页的"首页底部栏"段完成：挂载后模块成为顶层，卸载后仍在其他顶层返回记录中的页面作为普通页面保留。外壳按窗口宽度选择导航形态：compact 是底栏，条目由首页与挂载模块组成，标签取简称、单行显示并省略，只出现在顶层根页面；medium 与 expanded 是左侧常驻的侧导航，一行一个按钮列出首页、按分组排列的全部模块与末尾的"全部应用"入口，导航只有这一份，二级页面在右侧内容区切换，导航保持原位。两种宽度下侧导航槽位与内容槽位的顺序固定，窗口宽度变化只改变槽位宽度与底栏是否出现，`NavDisplay` 不重建。选中状态按当前页面表达，任意时刻只有一行高亮。端点目录属于开发者工具，不注册模块，因此不出现在侧导航、"全部应用"与搜索里。

首页小组件以 Hilt multibinding 提供：每张小组件有稳定标识、标题、可选的图标、默认顺序、默认添加状态与一个准备函数，准备函数接收首页可交互状态与该卡片是否在视口内，返回是否可见、标题行动作槽、状态槽与正文槽（`HomeCard`、`HomeCardScope`、`HomeCardPresentation`）。外框、标题行与内边距由 `core:ui` 的 `HomeCardHost` 统一创建，提供方只给内容槽；单列时小组件占内容区整行，双列时按保存顺序流入两列，宽度由宿主统一。首页在惰性网格之外逐张执行准备函数（`rememberPreparedHomeCards`），只有可见的项目成为网格项，条件不满足时没有空外框与额外行距。注册表固定为运行状态、统计总览、服务端存储、请求趋势、Token 趋势、公告、更新提示、Prompt 缓存、费用趋势、模型分布、模型明细与按日统计，共十二项；默认添加前七项，其余可在"编辑小组件"面板加入。运行状态、统计总览、服务端存储、请求趋势、Token 趋势、公告与更新提示默认显示；顺序与添加状态在"编辑小组件"面板调整，写入立即生效，面板不出现应用条目。应用的管理入口是"全部应用"页，由首页"更多"格与 wide 宽度侧导航的末行打开；两类入口互不复用。顶部实例卡显示实例名称、连接状态、Core 版本与兼容结论，实例主体打开实例切换；兼容说明不注册为独立小组件。

首页支持下拉刷新：网格在 `MaiHomeTemplate` 的刷新容器里，手势到达触发距离后松手，页面把刷新计数加一并重新读取运行信息与更新提示，已添加的小组件按住 `HomeCardScope.refreshToken` 的变化重新取数。各卡片的 ViewModel 按刷新计数只处理一次，跳过一次性的内存缓存；同一份共享来源的并发读取仍由来源合并成一次请求。刷新期间标题区以外不显示额外页面，指示器由设计系统的 `MaiPullToRefresh` 给出。

运行状态卡的运动集中在实时感上：状态灯在运行时外圈缓慢呼吸，扫描线以匀速光带循环，运行时长按秒在本地推进并在文本变化时上滑切换，状态标签与记忆、视觉状态在取值变化时切换动画，各分区在数据到达后按下标依次淡入上移。停止运行时状态灯与扫描线退回静态；时长与曲线取自 `MaiMotion`，系统关闭动画时直接落到终态。

| 分组 | 能力区域 | 主要页面 |
|---|---|---|
| 运行 | `feature:system` | 运行状态、重启与重载配置、自更新与更新历史、本地缓存清理、AI 文档搜索 |
| 运行 | `feature:monitor` | 推理过程与回放、推理监控 |
| 运行 | `feature:journal` | 实时日志、筛选与跟随 |
| 运行 | `feature:statistics` | 统计看板、详细统计、模型用量、任务用量 |
| 配置 | `feature:config` | Bot 配置、Bot 账号、模型提供商与模型、任务模型分配、模型配置版本、提示词与版本、适配器配置文件、MCP 状态 |
| 扩展 | `feature:plugins` | 已安装插件、插件市场、安装更新卸载与进度、插件配置、运行时组件与命令、适配器管理、市场来源、扩展页面 |
| 数据 | `feature:resources` | 人物、表达方式与审核、黑话、文本学习、表情包库、桌宠皮肤 |
| 数据 | `feature:memory` | 记录检索与事实账本、记忆图谱、来源管理、Episode、人物画像、反馈纠错、模糊修正、运行时配置与状态、关系维护、删除与回收、记忆导入、记忆包、图片记忆、检索调优 |
| 数据 | `feature:transfer` | 文件管理、文件传输、数据导出与导入 |
| 交互 | `feature:chat` | 本地聊天室、聊天流管理（发言频率、私聊回复暂停、学习开关、会话提示词、适配器策略）、用户表情 |
| 交互 | `feature:agent` | Agent 对话、远程电脑桌面 |
| 工具 | `feature:expert` | 端点目录、原始请求、实时域控制台 |

"全部应用"页有三个分段：首页应用（顺序与容量提示、保存与取消草稿）、首页底部栏（挂载、移出与排序）、应用列表（按分组列出全部应用与"显示在首页应用区"的开关，标出没有显示在首页的应用）。应用显示开关、底栏挂载与移出立即写入；首页应用区与底栏的排序使用保存与取消草稿，取消只丢弃本次排序。

`feature:home` 提供首页、"全部应用"页、编辑小组件面板、通知列表与通知详情，以及实例状态、公告与更新提示等小组件；更新提示的确认是不可撤销的写入，确认前需要风险确认。`feature:settings` 提供设置页、外观页、语言页、应用锁页与开发者工具（性能基准与端点目录）：设置页是四个入口的列表，外观、语言与应用锁入口行显示当前取值，开发者工具入口行显示用途；外观、语言与应用锁各自是独立页面，返回回到设置页。`feature:connection` 提供实例列表与编辑、实例切换、登录与首次连接、历史连接、首次配置向导与服务器维护；新增连接在登录页完成，实例编辑页只编辑已有实例。`feature:chat` 提供本地聊天室与聊天流管理，`feature:journal` 提供实时日志、筛选与跟随。`feature:config` 在配置分组下提供“麦麦设置”与“模型配置”两个普通模块：两者都不是顶层、不能加入底栏；分区、共享组、源文件编辑、提供商与模型编辑、任务详情、联网服务编辑与版本管理都是页内状态或浮层，不增加页面级导航记录。MCP、Prompt、适配器配置文件与 Bot 账号页面不由这两个模块承载。

应用菜单由外壳的左侧抽屉提供，三个条目固定为应用设置、实例管理（实例列表）与关于 MaiPanel；主界面在抽屉底部另有退出登录。抽屉从内容区左侧推入，宽度取 `min(280dp, 窗口宽度的 3/4)`，外部遮罩区域始终保留并可点击关闭；应用锁定时菜单不可打开，菜单打开时系统返回只关闭菜单。抽屉不响应滑动手势，只能经根页面顶部行的菜单按钮打开；首页顶部行最左是菜单按钮，连接流程根页面的顶栏同样提供入口。设置页与关于页不再重复实例管理与关于入口。compact 宽度的普通二级页面占满内容区域，只提供返回，不显示底栏与抽屉；wide 宽度侧导航常驻，二级页面在右侧内容区切换。顶层根页面显示主导航。未经验证提示条在兼容结论为未经验证时出现在内容区上方并消费状态栏间距，结论恢复后消失。

### 10.3 导航实现

1. 导航使用 Navigation 3。全部 NavKey 定义在 `core:navigation`：根为 `interface Destination : NavKey`，每个能力区域一个子接口，kotlinx.serialization 覆盖整个层级，back stack 在进程重建后恢复。根接口不用 `sealed`：测试源集与后续模块都要实现它，sealed 禁止跨模块继承；具体 NavKey 的类型集合由各计划与工具检查维护。
2. 每个 feature 以 Hilt multibinding 提供 entry builder，类型是 `core:navigation` 定义的 `EntryInstaller`（`fun interface`，唯一方法接收 `EntryProviderScope<NavKey>`），`:app` 汇总后交给 `NavDisplay`。feature 用 `core:navigation` 的注册函数声明条目与窗格、浮层 metadata，不直接构造 metadata。
3. 每个顶层目的地有自己的 back stack。顶层清单来自底栏挂载：首页固定最前，挂载的模块按设置顺序排列，一共不超过五个；清单变化时条目随之增删，移除顶层时它的返回记录与保存状态一起消失，重新挂载时从模块入口开始。挂载一个模块时把它从其他顶层的返回记录中移除：同一个 key 不能同时出现在两份返回记录里，`decoratedEntries` 会同时交出起始顶层与当前顶层。保存的当前顶层在下次组合时按清单校验，不在清单中时换回起始顶层（首页）并把结果写回保存值；导航器的 `current` 是当前顶层，`currentEntry` 是当前顶层的最后一项。导航器提供 `goBack`、`canGoBack`、`popToStart` 与 `isTopLevel`，回到顶层根页面不清除保存的导航状态；`navigate` 收到清单中的顶层 key 时转为切换顶层，其余压进当前顶层；侧导航点击顶层条目走 `selectRoot`，先清掉这条返回记录上的其他页面再切换，之前打开的页面不会挡住入口。浮层目的地实现 `OverlayDestination`，底部面板同时实现 `BottomSheetDestination`：`navigate` 对与当前返回记录最后一项相同的 key 去重，已经在记录里的底部面板与处于收起动画中的底部面板忽略新的打开请求；面板场景在收起动画结束、离开组合时把目的地交给导航器并清除"正在关闭"状态，同一个面板收好之后可以再次打开。页面用 `isTopLevel` 在顶层与普通页面两种形态之间选择是否显示返回。外壳的导航部件围绕同一个内容槽组合：compact 宽度是底栏，只出现在顶层根场景里；medium 与 expanded 宽度是左侧常驻的侧导航，一行一个按钮列出首页、按分组排列的全部模块与"全部应用"，侧导航在场景之外，`NavDisplay` 不重建。列表-详情、对话框、底部面板的场景策略在 `core:navigation`；feature 用 `core:navigation` 的 `MaiPanes` 函数生成窗格 metadata，不直接使用自适应导航库。导航底部面板的形状、容器色、遮罩与拖拽条由外壳按主题 token 经 `BottomSheetAppearance` 向下提供，`BottomSheetSceneStrategy` 在 compact 宽度把它交给 `ModalBottomSheet`，在宽窗口改由右侧面板承载：面板从右侧滑入，宽度 400dp，遮罩覆盖其余区域，底色、遮罩与圆角经 `SidePanelAppearance` 提供，点击遮罩关闭；页面内的底部面板组件不读取这两份外观。
4. ViewModel 经 ViewModelStore entry decorator 绑定到 NavEntry。
5. 导航状态以实例档案 id 为 key 保存，切换实例时全部 back stack 重建，同一实例在进程重建后恢复导航位置；entry 级 ViewModel 的存储由会话作用域持有，会话 id 改变时清除，旧会话的状态不会进入新会话；存储由 Activity 级持有者按会话 id 提供，跨 Activity 重建存活。连接流程例外：登录页的导航与 ViewModel 使用固定作用域，不随当前实例或会话 id 重建，避免首次保存实例与登录握手期间清除进行中的提交。
6. 两个 `NavDisplay`（连接流程与主界面）的页面切换不带转场动画，预测式返回交给导航库的默认转场；转场规则见 §11.4 第 7 条。compact 宽度的普通二级页面占满内容区域，主导航只在顶层根页面出现，外壳的内容区包装按 `isTopLevelRoot` 判定；wide 宽度的导航常驻在场景之外，二级页面在右侧内容区切换。菜单、对话框与面板优先关闭，背景页不同时返回；顶部返回与系统返回的最终导航结果一致，快速连续操作从当前动画状态接续。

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
5. 页面先呈现用户当前要做的事，再呈现服务端的字段结构；复杂数据按摘要、列表、详情逐级展开，原始数据经"查看原始数据"进入专家模式（§7.4）。

### 11.2 页面模板

每个页面从下表选择一个模板。模板由 `core:ui` 提供，只负责布局与通用交互；内容与业务文案由 feature 提供。连接页是例外：它以居中的连接卡直接组合 `MaiScaffold`，不套用下表模板。

| 模板 | 结构 | 宽窗口 | 典型页面 |
|---|---|---|---|
| Home | 顶部行在网格之外；实例卡、固定抽屉卡、小组件与居中文字的"编辑小组件"入口的单个惰性网格，宽内容区为双列瀑布流 | 内容居中，单列最宽 840dp、双列最宽 1200dp | 首页 |
| Overview | 摘要卡片、状态条、快捷操作、最近事件 | 卡片按列排布 | 运行状态、统计看板、统计摘要 |
| Collection | 筛选排序栏、分页列表、选择与批量操作、空状态；顶部可带返回 | 与 Detail 组成列表-详情 | 全部应用、通知、人物、表达方式、黑话、表情包库、已安装插件、插件市场、文件管理、聊天流、记忆记录、导入任务 |
| Detail | 对象摘要、分组内容、主要操作 | 作为详情窗格 | 插件详情、人物详情、聊天流详情、Episode |
| Editor | 字段或文本编辑、草稿、与服务端基线的差异、保存状态 | 编辑区与差异或预览并排 | Bot 配置、模型管理、提示词、插件配置、记忆配置、适配器配置文件 |
| Monitor | 实时流、过滤器、暂停与跟随、条目详情 | 流与详情并排 | 麦麦日志、推理监控、插件安装进度 |
| Workspace | 列表、编辑器、预览或详情的多窗格组合 | 两栏或三栏，compact 时逐级收起 | 本地聊天室、Agent 对话、远程电脑桌面、记忆图谱、检索调优、专家模式 |

1. 每个页面有一个主要操作，放在底部可达区域或固定操作栏；次要操作进入上下文菜单或详情窗格。
2. 编辑页面的保存、应用、取消位置固定。
3. 筛选、排序与搜索栏可以随内容滚动，当前筛选状态始终可见。
4. 底部面板有半展开与全展开两种状态，切换时不丢失选择。
5. 重要操作不只通过滑动手势提供。
6. 麦麦设置页使用 `core:ui` 的 `MaiEditorContent`：编辑内容只提供编辑区、差异与提交反馈，标题栏、概览一级行、组与页签导航、保存与刷新由页面提供一份。高级设置开关只对图形编辑域显示，放在页内顶部，开关组按内容宽度排在行末，与导航入口之间是可伸缩的间距；开关组不撑满整行，也不与顶栏的保存按钮贴在一起。组合编辑域不显示全局高级开关，规格声明的字段全部渲染，低频参数用折叠块表达，本地校验包含高级字段；组合页从第一个块直接开始，不渲染页面级标题与说明，块状态用圆点表示：未保存为黄色呼吸圆点、保存失败为红色圆点、待修正为橙色圆点，状态文字只进入无障碍描述。源文件编辑是特殊组的页签，顶栏常驻，不叠加第二套标题栏，页签内不再自带侧栏入口。保存胶囊读取当前编辑域的状态，按“失败、提交中、未保存、已同步”的优先级取一个状态：失败时显示红色与失败原因短标题，保存按钮变为重试；概览一级行不显示胶囊与保存按钮，刷新保留。模型管理模块使用单导航入口内的两级页面结构与页面级内存草稿模式：全部配置编辑先停留在 ViewModel 内存变量中（不持久化，离开或刷新前若存在未保存修改则确认放弃），一级主页面顶部直接展示厂商与模型概要入口卡片，中间呈现全部功能分配列表，列表底部按失效引用与可选未分配项分级收纳默认折叠的紧凑提醒栏；二级管理页以厂商为单位提供可折叠展开的卡片管理提供商与旗下模型，联网搜索服务与失效厂商归属模型独立折叠于下方；顶栏使用共用的保存状态胶囊统一提交整份模型配置与 `web` 分节，长按顶栏保存胶囊弹出统一的配置副本管理弹窗，提供商与模型在页内全屏独立二级编辑页中按分页直填（高频率与高级设置分标签页展示，按模板锁定对应地址与协议），联网服务与任务详情使用页面内浮层，宽窗口从右侧进入，compact 宽度用底部面板，均不增加页面级导航记录。
7. 首页模板的网格容量与结构：内容区宽度不到 720dp 时是单列网格，可见应用数不超过列数乘二减一（"更多"格不计入容量，5 列时 9 个应用加"更多"、4 列时 7 个应用加"更多"都正好两行），实例卡、固定抽屉卡与编辑入口占整行；内容区宽度达到 720dp 时改成双列瀑布流，实例卡与编辑入口占整行，小组件按保存顺序流入两列，固定抽屉卡不出现（wide 宽度的侧导航已经列出全部功能）。外框宽度由卡片宿主统一；准备函数在惰性容器之外执行，可见条件不满足的卡片不创建网格项。注册表包含十二项，标识与默认顺序唯一，默认添加前七项；顺序与添加状态写入应用设置，编辑小组件面板与全部应用页是仅有的两个管理入口。`:app` 的注册表测试核对完整集合、默认顺序与默认添加状态。
8. Collection 与 Monitor 模板作为普通页面时顶部提供返回，作为顶层页面时不显示返回。
9. Workspace 模板的 compact 宽度一次显示一个窗格，初始窗格由调用方给出（默认是列表），用顶部的窗格切换按钮逐级进入。

### 11.3 自适应布局

1. 应用以 Android 17 及以上为目标平台时，系统在大屏（sw ≥ 600dp）上忽略方向、可调整大小与宽高比限制，每个页面都必须适配全部窗口尺寸。
2. 列表-详情类页面经 `core:navigation` 的场景策略在单窗格与双窗格之间切换；页面内的局部布局用 `core:ui` 的自适应框架，按窗口宽度类别、内容最小宽度与可用高度选择，不靠缩小字号适配。窗口高度为 compact 时（如手机横屏）减少顶部留白，主要操作保持可见。
3. 界面采用 edge-to-edge，内边距一律来自 `WindowInsets`。背景画到屏幕底边，可读、可点的内容用 `WindowInsets.safeDrawing` 或 `navigationBars` 抬起；滚动列表把底部内边距放在滚动容器的 `contentPadding` 上，最后一项能停在手势条上方，滚动过程中内容从手势条下方穿过。固定操作区与键盘的底部内边距取 `navigationBars` 与 `ime` 的并集，同边取最大值，不相加；`MaiScaffold` 下发的 `PaddingValues` 由内容区应用并 consume 一次。横屏时系统导航栏位于左右侧，相关界面使用 `safeDrawing` 的横向边。应用菜单的抽屉面板铺满窗口高度，内容列按 `safeDrawing` 留白，遮罩层铺满窗口并承接点击关闭；面板底部不留露出下层页面的缝隙。不使用固定的导航栏高度，手势条、三键导航栏与横屏侧边导航栏都来自系统 inset，系统手势条由系统绘制，应用不另铺色带。

### 11.4 设计系统

1. 设计令牌分六组，由 `MaiThemeTokens` 汇总：`MaiColorTokens`（语义颜色与材质色）、`MaiSpacingTokens`（页面、分组、卡片、字段、列表行与行内间距）、`MaiDepthTokens`（线宽、四档圆角、键帽与浮层厚度、屏幕外沿、阴影高度）、可选的 `MaiTextureTokens`（点阵与网格）、`MaiMotionTokens`（三段时长与曲线）、`MaiFeedbackTokens`（反馈方式与涟漪开关）；排版由 `MaiTypeTokens` 给出十个样式与字体族，其中 `input` 用于输入控件、比正文略大。访问对象 `MaiColor`、`MaiSpacing`、`MaiShape`、`MaiTypography`、`MaiMotion` 与 `MaiElevation` 只读 `LocalMaiThemeTokens`；控件尺寸 `MaiSize` 是普通对象，控件高度与触摸目标不随主题变化。`core:designsystem` 的 `theme` 包以外的代码与 `core:ui` 不引用 `MaterialTheme` 的三组方案，由架构测试检查。组件的固有几何（状态标签图标的边长、进度环的直径与线宽、导航键帽与容器内边距、开关轨道与滑块、复选框方框、分段进度的色段、滑块轨道、底部面板的散热栅格、通知角标圆点的直径）集中放在内部常量对象里，随主题变化的颜色、间距、线宽与动效仍取自 token。
2. 主题支持浅色、深色、Android 12 及以上的动态色彩、品牌色板，以及跟随系统对比度设置的高对比度方案。`MaiTheme` 接收主题风格（`MaiThemeStyle`），按风格构造 token，并向下提供 token、完整的 `MaterialTheme` 方案、`LocalMaiIconSet`、`LocalIndication` 与 `LocalRippleConfiguration`；Material 的配色按风格解析后进入颜色令牌，形状由深度令牌派生，文字样式由排版令牌映射到 Material 的排版角色。动态色彩只在原版风格生效；千禧使用固定色板、无涟漪与方头焦点轮廓。主题风格切换立即生效，只更换 token 与 Material 方案，不重建内容子树，也不做整树交叉淡入。正文、次要文字、危险文字、强调文字与状态文字对机壳、面板与屏幕三种承载面达到 4.5:1；焦点轮廓与状态图标达到 3:1，系统对比度加强时只调整对比度相关角色。状态在颜色之外还以图标、文字或形状表达。
3. 承载面原语 `MaiSurface` 有五种：机壳、面板、屏幕、示波屏、键帽。页面根（`MaiScaffold` 与首页模板）是机壳，卡片、浮层与导航部件是面板，输入类控件是屏幕，可点击控件是键帽。厚度参与布局：键帽厚度记入控件高度，面板与浮层的厚度作为底部内边距，屏幕的外沿与内容内边距作为四周留白；底色画在内容之下，背景、裁剪与外沿描边使用同一 `Shape` 与 `Outline`，屏幕与机壳的外沿按真实形状绘制，原版为连续圆角、千禧为方角。错误与焦点状态共用一个描边入口：`MaiTextField` 与 `MaiSelectField` 经同一函数按状态取描边色，原版只描错误与焦点，千禧按 token 线宽与边框色常驻一圈。`MaiSwitch` 的整行修饰符在尺寸与最小触摸区域确定后依次是 `clip(MaiShape.field)`、`toggleable(...)`，裁剪包含指示反馈，原版涟漪遵守圆角、千禧保持方角，整行只有唯一的 `Role.Switch`。`MaiSelectField` 保留轻量锚点与展开语义，展开菜单是面板材质的浮层，宽度取锚点宽度，从锚点下沿向下展开，下方空间不足时改到上方展开并把菜单限制在窗口内，超出时在菜单内部滚动，缩放原点在左上角，选项的焦点与按压反馈取当前主题。点阵与网格纹理各有暗、亮两层，由承载面各自绘制，瓦片按密度与颜色缓存，相位以窗口原点为基准，相邻承载面的纹理连续；无纹理主题不安装用于纹理相位的窗口位置写入。亮层圆点在格角，瓦片四边的圆点按边界复制。可点击承载面驱动按压状态，厚度与位移按短时长令牌做动画，并在原版使用 Material 涟漪、在千禧使用方头焦点轮廓；残留的 Material3 组件拿不到主题反馈时，调用方用 `Modifier.maiFocusRing()` 补绘。
4. 图标以 `core:common` 的 `MaiIconRef` 表示。源文件在 `core/designsystem/src/main/icons/`，是 24×24 视口、只含 `path` 元素的 SVG，来自 Lucide（ISC 许可），文件头注释写明上游文件与授权。`:tools:gen-icons` 读取源文件生成 `MaiIconsGenerated.kt`：`Round` 与 `Square` 两套变体，生成物带内容校验值，禁止手改。`MaiIconSet` 按标识给出矢量，`LocalMaiIconSet` 由主题提供，`MaiIcon` 从图标集取图；缺标识就地抛出。新增图标按同一流程加源文件与标识。进入下一层页面的行尾用 `Navigation.forward`；`expand` 与 `collapse` 只表达展开与收起，不用作跳转提示。
5. 随包字体两款：Departure Mono（像素拉丁）与 JetBrains Mono Medium（等宽），都是 OFL 授权，放在 `res/font`；`MaiFonts.pixelLatin` 与 `MaiFonts.mono` 给出字体族。像素字体只用于展示文字（`display`、`title` 与底栏标签以外的展示场景），按钮、导航与正文使用系统无衬线；像素字体的字号按最终像素取整，行高随字号，字号放大时不重复乘缩放比例；中文不指定字体族，由系统字体回退。字体与图标的授权文本在 `assets/licenses/`，条目由 `core:designsystem` 的 `legal` 包提供，关于页据此显示。
6. `Mai*` 组件对 Material3 做项目级封装，按类别有框架与导航（`MaiScaffold`、`MaiTopBar`、`MaiNavigationSuite`、`MaiNavigationEntry`）、容器与分割线（`MaiCard` 支持副标题、图标徽标、左侧识别色带、右侧扩展与底部区；`MaiFoldCard` 支持可折叠面板与紧凑样式；`MaiSection` 支持前置图标、副标题与右侧扩展；`MaiDivider`、`MaiScopePanel`、`MaiMetricTile`、`MaiBanner`、`MaiCollapsibleBanner`、`MaiModuleCard`、`MaiSummaryRow`、`MaiCompactStatusGrid`、`MaiCompactMetricStrip`、`MaiResourceCard`）、标签与指示（`MaiStatusPill`、`MaiBadge`、`MaiIconBadge`、`MaiTag`、`MaiKeyValueTag`、`MaiStatusDot`、`MaiMeter`）、输入（`MaiTextField`、`MaiNumberField`、`MaiSecretField`、`MaiSelectField`）、浮层（`MaiBottomSheet`、`MaiDialog`、`MaiConfirmPanel`、`MaiSheetHeatGrille`）、列表与状态（`MaiListRow`、`MaiFilterBar`、`MaiEmptyState`、`MaiErrorState`、`MaiLoadingState`、`MaiProgress`、`MaiPullToRefresh`）、文字与图标（`MaiText` 含 `ScreenContent`、`ScreenSecondary`、`ScopeContent` 角色、`MaiIcon`、`MaiIcons`、`MaiDomain` 与 `MaiColor.domain(...)`）、承载面（`MaiSurface`）。按钮、开关、筛选芯片、进度、刻度条与导航条目自绘，形状与厚度取 token；输入类与指标磁贴采用下沉屏幕材质，遥测仪表盘采用示波屏材质，对话框与导航底部面板采用面板材质；每个组件提供语义属性、最小触摸尺寸与预览样本。
7. 页面切换不带转场动画：切换顶层与进出二级页只替换内容，不做插值。预测式返回沿用导航库的默认转场，进度由库的 `SeekableTransitionState` 驱动，取消手势恢复原位置，完成后恰好返回一层。连接与主界面之间保留整页运动：移动 16dp 并从 0.98 放大到 1，时长取 `MaiMotionTokens` 的 medium（原版 220ms、千禧 180ms），曲线为 `CubicBezierEasing(0.22, 1, 0.36, 1)`；向导步骤按前进或返回方向移动 24dp；控件反馈时长保持原版 100ms、千禧 60ms。数据刷新与轮询不触发整页运动；动画倍率为 0 时直接完成目标状态。
8. 中性启动外观由 `MaiStartupTheme` 提供：中性灰底色与内容色、跟随系统明暗、不使用尚未读出的主题风格与纹理。设置读取完成后由 `MaiTheme` 接管，第一帧业务内容即使用保存的风格。
9. feature 的界面元素只来自设计令牌、`Mai*` 组件、`core:ui` 与 `core:form`（R10），不写字面颜色与尺寸。

### 11.5 共享界面能力

| 能力 | 归属 | 主要使用方 |
|---|---|---|
| 设计令牌与基础组件 | `core:designsystem` 的 `token` 包与 `component` 包 | 全部界面模块 |
| 承载面与触控反馈 | `core:designsystem` 的 `material` 包（`MaiSurface`、`MaiIndication`、`MaiTexture`） | 全部界面模块 |
| 图标与字体 | `core:designsystem` 的 `icon` 包与 `font` 包；图标源文件在 `core/designsystem/src/main/icons/`，生成物由 `:tools:gen-icons` 产出 | 全部界面模块 |
| 字体与图标许可 | `core:designsystem` 的 `legal` 包与 `assets/licenses/` | `feature:settings`（开源许可页） |
| 运行时库许可 | 清单由 `:app` 的 `generateRuntimeLibraries<变体>` 任务生成到构建目录，经 AGP 的 generated assets 进入打包；映射 `LicenseCatalog`、许可文本与合并页面在 `feature:settings` 的 `legal` 包与 `assets/licenses/` | `feature:settings`（开源许可页） |
| 页面状态容器 | `core:ui` 的 `state` 包 | 全部 feature |
| 页面模板与自适应框架 | `core:ui` 的 `template` 包（`MaiEditorContent` 提供不带标题栏与底部操作栏的编辑内容） | 全部 feature；配置页使用 `MaiEditorContent` |
| 页面内左侧抽屉 | `core:ui` 的 `drawer` 包（`MaiSideDrawer`） | config |
| 首页模板与小组件宿主 | `core:ui` 的 `home` 包（`MaiHomeTemplate`、`HomeCard`、`HomeCardHost`、`rememberPreparedHomeCards`、`homeCards`、`LocalGlobalSearch`） | `feature:home` 与各卡片提供方 |
| 首页抽屉卡与编辑小组件面板 | `feature:home` 的 `ui/home` 与 `ui/cards`（`HomeDrawerCard`、`HomeCardsSheet`）；只由首页使用，不向其他模块开放 | `feature:home` |
| 集合 | `core:ui` 的 `collection` 包 | home、system、resources、memory、plugins、chat、transfer |
| 日志查看器 | `core:ui` 的 `log` 包 | monitor、plugins |
| 图表 | `core:ui` 的 `chart` 包（`MaiTimeSeriesChart`、`MaiRankedBarChart`）；Vico 是唯一图表库，只在 `core:ui` 内部使用，feature 不接触第三方图表类型；坐标轴文字取 `MaiColor` 的次要文字色，轴线、刻度与辅助线取分隔色，不依赖图表库默认配色；纵轴刻度小于一千保留最多两位小数，小于十万按整数显示，更大的取值用 K、M、B 缩写；请求趋势用折线，Token 趋势与按日统计用柱状，Token 的输入与输出在同一根柱上堆叠 | statistics、memory、plugins |
| 关系图 | `core:ui` 的 `graph` 包 | memory |
| 文本与代码编辑器 | `core:ui` 的 `editor` 包 | config、plugins、memory、expert |
| 时间线 | `core:ui` 的 `timeline` 包 | memory、agent、system、monitor |
| JSON 树 | `core:ui` 的 `json` 包 | expert |
| 十六进制查看 | `core:ui` 的 `hex` 包 | expert |
| Markdown 与链接打开 | `core:ui` 的 `markdown` 包；链接打开的接口 `LinkOpener` 在 `core:common` 的 `platform` 包，实现入口 `rememberLinkOpener` 与 `LocalLinkOpener` 在 `core:ui` 的 `link` 包 | plugins、system、home |
| 媒体与 `MediaSource` | `core:ui` 的 `media` 包 | system、resources、chat、memory、agent、monitor、plugins、expert |
| 风险确认 | 确认流程在 `core:ui` 的 `risk` 包；等级类型 `MaiRiskLevel` 与确认面板在 `core:designsystem` | 全部写操作 |
| 应用锁状态 | `core:common` 的 `lock` 包 | `:app`、`feature:settings` |
| 安全窗口 | `core:ui` 的 `secure` 包 | connection、expert |
| 网页宿主接口 | `core:ui` 的 `webhost` 包定义，`app/platform/webview` 实现 | monitor、plugins |
| 动态表单 | `core:form`（对象列表、键值对、字段覆盖入口、多行文本与 JSON 代码编辑器） | config、plugins、memory、connection |
| 性能基准协议与报告 | `core:common/diagnostics` 定义类型、统计与控制接口；`core:data/diagnostics` 复用本机 JSON 配置编码；`feature:settings` 提供开发者工具、运行、历史比较与报告界面 | `:app` 与场景提供方 |
| 自动动作与固定负载 | `core:ui/diagnostics` 提供组合期动作登记、布局与就绪确认、生产内容负载接口；feature 以 multibinding 提供自身 Screen 的固定输入装配；`app/diagnostics` 执行、恢复和登记应用场景 | 全部可测页面 |

性能基准遵守以下边界：

1. 应用设置的开发者工具提供性能基准入口。用户启动后才安装 FrameMetrics 与请求监听、采样内存并保持屏幕点亮；停止、后台、应用锁定、旋转与异常均结束驱动和采集，在 finally 恢复本次修改的界面状态。运行器的寿命独立于被自动导航移除的页面。
2. 动作以有类型的参数驱动实际页面回调和滚动容器，不依赖坐标或固定等待时间。每次动作有独立 generation，接受动作后的 `TargetLaidOut`、`DataReady` 与 `SceneSettled` 共同决定就绪；旧确认不能完成新动作。普通 Navigation 3 场景使用自身的布局与 RESUMED 生命周期，面板与外层运动分别由实际动画所有者确认完成。
3. 固定负载的范围是 `ui-workload`：共用生产 Screen、DTO、领域映射、页面模板与 Navigation 3，不创建业务 Repository 的替身，不据此宣称真实请求与会话经过验证。`live-session` 使用当前实例的生产 Route、ViewModel 与请求管线，只自动执行浏览动作。
4. debug 与 diagnostic 可以读取 `:core:testing:fixtures`，release/share 提供当前实例模式并明确固定负载不可用。debug/diagnostic 共用 `app/src/fixedWorkload` 装配，release/share 共用 `app/src/liveWorkload` 装配；资源目录只有一处，内容指纹由路径与原始内容生成。
5. `app/platform/diagnostics` 负责环境、内存、GC、FrameMetrics、报告私有文件与系统导出。帧回调使用专用 Handler 和有界缓冲，按平台帧时间归属步骤；丢失回调报告、缓冲容量限制、首次绘制及不可取得的指标分别记录。各耗时可能重叠，不相加构造第二份总耗时；拿不到 Window 的浮层明确列出覆盖范围。
6. 请求只保存方法、路径模板、时间、结果类别与本机匿名会话代号。报告不包含连接地址、鉴权凭证、正文和完整服务器文件路径。JSON 与可读报告来自同一结果对象；私有记录有容量限制，重启时未结束记录标记 Interrupted；FileProvider 只分享单份导出文件并提供临时读取权限。
7. 报告保留首次运行、预热与每个测量轮次、场景与内容标识、环境变化和失败原因。nearest-rank 分位数使用 `ceil(p × n)`；样本不足时 P90/P95/P99 分别不可用，不给出跨设备总分或统一 FPS/毫秒通过线。采集开关对照使用相同内容和动作。真实系统边缘手势和进程冷启动声明 ExternalDriverRequired，应用内自动返回只代表应用回调路径。
8. 性能基准入口显示测试配置，历史报告由用户打开；运行结束保留结果记录。界面测试与实例诊断分别选择，首次运行、预热、每场景正式轮数和累计测量记录分别表达。报告按场景汇总已完成的正式测量，每轮记录按需展开；报告、历史与比较选择的顶部返回和系统返回行为一致，页面内部返回经 `core:ui/navigation/MaiBackHandler` 接入。会话可用状态在 Compose 组合期间读取并传给运行器。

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
| `Contract` | 显示"服务端响应与契约不符"，附端点信息与"查看原始数据" |

2. 集合：分页加载、选择与批量操作、筛选排序栏；表格在 compact 宽度下变为卡片。
3. 日志：容量受限的环形缓冲，接收与渲染分离；按级别、模块、关键词与时间范围过滤，过滤在后台调度器运行；用户滚动离开尾部时暂停跟随，显示新增条目数。快照与实时条目的 id 格式不同，重连后的回放快照按时间范围替换缓冲中同一时段的条目；快照条数达到回放上限时，在衔接处标出可能缺失的区间。解码失败的条目显示为可查看原始内容的条目，订阅不中断。
4. 图表：输入是稳定的 `ChartSpec`（折线、柱状、饼图），数据由调用方提供；每个图表提供数据表格替代视图。
5. 关系图：力导向布局与空间索引在后台调度器计算；只绘制当前视口与缩放级别需要的对象；支持缩放平移与节点、边选中，详情进入抽屉或侧窗格；搜索结果以列表提供，选择后定位画布；提供文本列表替代视图；大数据量按查询与邻域逐步载入，页面显示当前数据范围。
6. 编辑器：TOML、JSON、纯文本高亮；编辑内容、服务端基线、语法错误、光标与选择范围分开保存；语法解析在后台调度器运行；保存前显示统一差异；版本列表、默认内容与当前草稿可以互相比较；超出手机处理能力的大文件进入只读分块模式并说明原因。
7. 草稿：表单字段与长文本（如提示词）默认在输入停顿、离开页面、应用进入后台时写入 `DraftStore`，记录实例 id、编辑目标、修改过的字段路径与值、服务端基线指纹；密码类控件的值与原始配置文件文本不写入草稿。再次打开时基线指纹与服务端当前值不一致，逐字段显示草稿与服务端当前值的差异，由用户选择保留或放弃。麦麦设置不使用 `DraftStore`：未保存修改只存在内存，按编辑域组织；每个编辑域有自己的草稿、服务端基线、失败集合与保存胶囊。切换页面、单页页签、概览跳转、进入概览与离开页面都先看当前编辑域是否脏：脏则弹确认，确认后丢弃当前域草稿并销毁域状态，目标域重新从服务端加载；取消则留在当前域，草稿不变。应用进入后台时同样先看当前编辑域是否脏：脏则弹确认，确认后执行返回动作、离开设置页。组行点击只改变展开状态，不切换编辑域，也不触发确认；折叠当前组后当前编辑域与页签保持不变。非活动域的草稿为空，同一分区出现在多个编辑域时互不合并。图形域内换页不弹确认并保留草稿，组合编辑域内没有换页概念；提交进行中时切换请求排队，提交结束后执行。保存只在当前域内按提交单元串行提交，某个单元失败不停止后续单元。
8. 时间线：按时间分组，长内容默认收起，增量加载。
9. JSON 树：懒展开、搜索、复制路径与值；凭证类键的值默认遮蔽。
10. Markdown：外部图片不自动加载，链接用系统浏览器打开。
11. 媒体：会话路径形式的 `MediaSource` 经当前会话加载鉴权图片，内联形式直接解码；服务端"无内容"与"生成中"状态显示占位；图片支持缩放查看，音频提供播放与进度控制。
12. 安全窗口：`SecureWindow` 存在期间施加 `FLAG_SECURE`。
13. 网页宿主接口：只承载文档与一条消息通道；实现的安全规则见 §9.3。

### 11.7 写操作风险等级

| 等级 | 适用 | 确认形式 |
|---|---|---|
| 只读 | 查询、预览 | 无 |
| 可撤销写入 | 普通保存、开关切换 | 无确认，操作后提示 |
| 不可撤销写入 | 删除单项、覆盖配置、停用账号 | 确认对话框 |
| 破坏性或影响运行 | 重启、自更新、清空数据、重置配置、批量删除 | 列出后果并要求输入确认文字 |

1. 每个写操作的风险等级由所属 feature 的领域层声明；风险确认组件只接收等级、变更摘要与文案资源，页面不自行编写确认规则。
2. 应用锁开启时，"破坏性或影响运行"等级的操作先要求解锁，再进入确认。
3. 由多个端点组成的操作，逐步显示每一步的结果与未确认状态；服务端没有事务语义，界面不提供服务端不支持的整体回滚。

### 11.8 动态表单

1. 表单值模型是服务端返回的原始 JSON 对象，由 contract DTO 以 `JsonObject` 携带；提交时保留客户端不识别的字段，提交形状与读取到的形状一致。
2. 控件按 schema 的控件建议选择；不识别的控件建议按字段类型选择默认控件；schema 为空时页面提示后提供原始文本编辑。
3. 每个字段的状态包含当前值、服务端基线值、是否修改、本地校验错误、服务端校验错误与可编辑性。校验错误与服务端 422 字段错误显示在对应字段上。
4. 保存流程：重新读取服务端当前值并与基线比较，基线已变化时显示差异由用户决定；按 §11.7 确认；服务端提供分区写入端点时只提交修改过的分区；多个分区按导航顺序串行提交，某个分区失败不停止后续，全部结束后汇总失败；提交后读取验证结果。
5. 表单基线按 schema 的默认值补齐缺失字段；没有默认值的字段保持缺失，由字段的必填校验提示。分区、提供商与模型的对象表单把对象包一层固定根键，字段路径从根键开始，不使用空路径。
6. 密码字段的已存值不进入表单基线：未修改时提交里省略该字段，服务端的对象合并保留原值；界面状态只持有不含密码值的表单投影，密码输入留在 ViewModel。
7. 页面可以按字段路径注册专用编辑器；编辑器接收只读的 `FormEditorContext`，按 `FormEditorKey<T>` 读取页面准备的数据，默认空上下文，`MaiForm` 与递归元素表单传递同一份上下文。对象列表按元素 schema 生成子表单并支持增删与排序，默认折叠成摘要行，展开后才显示字段，条目在页内编辑浮层中编辑，不增加页面级导航记录；字符串键值对按行编辑，未注册的字段走通用控件。字符串数组使用芯片编辑，不直接显示 JSON 原文。平台列表在图形域与组合域激活时从 `bot.platform` 与 `bot.platforms` 解析，`platform:账号` 取冒号前，去空、去重，只读且不进入草稿与提交。表达与黑话的学习规则复用 `core:form` 的 `MaiExpandableField`：收起时在标题行显示字段标签、单行截断说明与当前开关/额外规则摘要，长按标题行弹出 `MaiFieldInfoDialog` 展示字段说明与规则优先级提示；展开后展示「全局默认」开关卡片（包含「使用」与「学习」两个开关）及「额外的学习规则」列表，点击额外规则或添加后在 `MaiEditorSheet` 中用 `MaiForm` 编辑单条规则；平台字段在浮层里用下拉选择，没有列表时退回文本输入，当前值不在列表时补「当前值」；新增指定聊天流规则要求平台与聊天流 ID 都非空，平台默认范围不能清空平台，非全局规则不会变成全局规则；规则数组整体写回，只覆盖变化的键。后端已有标签但文案有误时用 `ConfigOverrides.correctedLabels` 校正，当前 `expression.expression_groups` 校正为「表达共享组」。组合页里的表达学习、黑话学习两个块分别绘制各自的 `MaiCard`。侧栏使用概览一级行、组、页签与页面导航；组行只负责展开与收起；多页页签点击只展开与收起页面行，单页页签点击进入编辑域，页面行点击切换编辑域；有子页的页面节点只负责展开与收起，根页面与其它子页一样是可选中的页面。页面按写出范围渲染字段，隐藏字段不渲染也不提交空值。客户端不识别的键随对象原样保留。
8. 麦麦设置的展示页由页面树给出，一个页签一棵树：分区根页面、`uiUseSubTabs` 的对象子页与 `uiParent` 子分区页来自 schema 页面，源文件编辑、共享组与四个常用组合页是固定页面；有子页的分区在导航里是分支节点，根页面是它的第一个子项。字段按最长写出范围归属唯一页面；页面脏状态由本域分区的修改路径投影得到，失败单元下只有有修改的页面标红，保存结束后只跳转到第一个失败单元的主页面并定位一个修改项。
9. 概览是组之上的一级可选中行，不构成编辑域，也没有页面树；进入概览时销毁当前编辑域，显示只读的概览内容与跳转入口。常用组的身份与人格、聊天与回复、记忆与学习、消息与显示四个页签是组合编辑域：每页一份纯数据规格声明分区、块、块内字段组、字段表面（表单、页内多行文本）与排除表，页面按规格排版，字段仍按 `(section, path)` 写入顶层分区；页面从第一个块直接开始，不渲染页面级标题与说明。记忆与学习页只声明 `a_memorix.plugin.enabled`、`a_memorix.person_profile.enabled`、`a_memorix.integration.heuristic_memory_recall_enabled` 与 `a_memorix.image_memory.enabled` 四个记忆开关，`a_memorix` 的其余字段全部进入页面排除表、只在全部组编辑；表达与黑话各自保留学习配置，表情包合并为一个「表情包」块并只保留收集聊天表情、启用内容过滤、采用新表情包发送逻辑、最大注册数量、满额后替换旧表情与启用缓存自动清理六个高频设置，表情包发送候选数、检查间隔、大小上限与缓存清理周期、保留天数进入页面排除表、只在全部组编辑。聊天与回复页保留回复行为、上下文、回复频率、防抖与引用频率，对话提示词移到身份与人格页编辑，私聊暂停、动态发言、快速反应、状态摘要字符上限与空闲退避进入页面排除表、只在全部组编辑。身份与人格页保留昵称与别名、人格与表达以及来自 `chat` 分区的对话提示词（`chat.reply_style.group_chat_prompt`、`chat.reply_style.private_chat_prompts`、`chat.reply_style.chat_prompts`），人设库与备用表达进入页面排除表、只在全部组编辑。消息与显示页按「消息过滤与语音」「视觉与图片」「回复加工」三个块组织高频设置：纳入 `voice.enable_asr`、违禁词与正则、`visual.image_quality`、`visual.handle_oversized_images`、`visual.max_image_size_mb`、`visual.oversized_image_handle_method`、`visual.image_cache_cleanup.enabled`、`response_post_process.enable_response_post_process`、`response_splitter` 的开关/模式/单条长度/最多分割条数，以及 `chinese_typo` 的启用与纠正引用开关；多模态最大图片数、识图等待上限、图片清理周期与保留天数、打字速度、错别字概率与字频调参、其余分段参数、关键词反应与桌宠只在全部组编辑。草稿按分区组织，提交单元是顶层分区，单元顺序即规格的分区顺序；块状态由分区修改路径与失败单元派生，块内有失败或待校验字段时折叠块自动展开，块状态以圆点表示（未保存黄色呼吸圆点、保存失败红色圆点、待修正橙色圆点），状态文字只进入无障碍描述；保存结束只定位一次第一个失败块，概览卡片可以带块标识直达指定块。声明 ∪ 排除 ∪ 全局隐藏等于该页分区经表单字段展开得到的全部字段，由覆盖测试保证。概览一级行按常用组五个页签组织布局：顶部展示身份总览卡片（昵称、别名、平台计数、`MaiScopePanel` 指标与 12 项常用能力启用进度条，以及昵称与别名、人格与表达、对话提示词三栏直达入口），紧凑宽度下将侧栏目录入口融入卡片头部；下方分模块展示聊天与回复、记忆与学习、消息与显示、共享组四个常用模块卡片（宽屏分两列排布，并在页签存在未保存修改或保存失败时显示状态标签），复用 `core:designsystem` 的 `MaiModuleCard`、`MaiSummaryRow`、`MaiCompactStatusGrid` 与 `MaiCompactMetricStrip` 呈现各区块配置摘要；底部保留全部分区与 TOML 源码快捷入口。点击模块头部、行条目或分栏时直达对应组合页或共享组，传入目标块标识后自动展开折叠块、滚动定位并触发边框高亮；概览的分区行索引按专用度去重，共用分区的索引指向主要归属页签。

### 11.9 本地化与无障碍

1. 界面文案中英双语，放在各模块的字符串资源中。服务端返回的多语言字段按当前界面语言、`zh_CN`、`en_US`、字段键的顺序取值。
2. 时间、数量与文件大小使用本地化格式。
3. 触摸目标不小于 48dp；纯图标控件有内容描述；自定义控件提供 role、stateDescription 与可执行动作。首页应用区的顺序在"全部应用"页用上移、下移按钮调整，首页显示用开关调整；小组件的顺序与显示在"编辑小组件"面板用上移、下移、添加与移除按钮调整，不依赖拖动手势。触摸目标只由 `MaiSize.touchTarget` 定义一次，组件经 `heightIn(min = ...)` 与 `minimumInteractiveComponentSize()` 取用。
4. 动态错误、保存结果与连接状态以 live region 播报；颜色之外另有文字、图标或形状表达。
5. 字号放大到 2.0 时不遮挡主要操作、不截断内容；像素字体的最终像素按字号取整、行高随字号，中英混排由系统字体回退；正文、次要文字、危险文字、强调文字与状态文字对三种承载面达到 4.5:1，焦点轮廓与状态图标达到 3:1，系统高对比度开启时相关角色加强且材质色不变。图谱、图表、日志与复杂编辑器提供可读的替代视图。

### 11.10 预览与界面验证

1. 每个公共组件与页面的预览覆盖：原版与千禧两种主题风格、浅色、深色与动态色彩；compact、medium、expanded 宽度；中文、英文与长文本；字号放大；状态容器的全部状态；大数据量、无数据与极端错误文案。
2. 页面在没有应用外壳与平台实现时也能组合：预览环境由 `LocalInspectionMode` 表示，`SecureWindow` 只显示内容、确认流程使用预览解锁入口，页面不依赖应用外壳、Activity 与平台实现。
3. 界面验证包含应用菜单与导航：菜单三个条目的选中状态、二级页面隐藏主导航、浮层打开时下方顶层页面的主导航保留、重复打开浮层只留一条记录、收起动画期间忽略重新打开、浮层关闭优先于返回、系统边缘间距只保留一次、键盘出现时固定操作区不被遮挡、未经验证提示条的出现与消失，以及 compact、medium、expanded 下根页面与二级页面的首帧。首页卡片验证包含十二项注册表与默认添加状态、卡片宿主的准备与可见性规则、实例卡的心跳时延与不可达文案；图表验证纵轴刻度的缩写规则。菜单另测 360dp、320dp 与字号 2.0 的宽度公式、可见外部区域与可点击目标。性能基准为菜单开关、实例管理往返与普通页面返回登记场景，并与其余场景一起运行。

## 12. 平台适配

| 位置 | 内容 |
|---|---|
| `MainActivity` | 唯一的 Activity，继承 `AppCompatActivity`：Android 12 及以下的按应用语言支持需要它，生物识别在所有版本都需要 `FragmentActivity` |
| `platform/security` | Keystore 实现的 TokenVault（§9.1） |
| `platform/lock` | 应用锁的解锁对话与可用性探测：生物识别与设备凭据作为备选（§12 第 3 条） |
| `platform/webview` | 沙箱网页宿主（§9.3） |
| `platform/network` | `LocalNetworkGate` 实现（§6.7） |
| `platform/transfer` | 长时传输的后台执行：Android 14 及以上用 JobScheduler 的用户发起数据传输作业，Android 13 及以下用 WorkManager 长时 Worker（前台服务类型 `dataSync`）；进度在内存中发布并以通知显示，状态变化写入 `TransferStore`（§8） |
| `platform/image` | 按会话构建的 Coil ImageLoader：执行 `ImageEndpoint`，把会话路径形式的 `MediaSource` 解析为当前会话端点上的地址，网络请求使用当前会话的 HTTP 客户端；处理服务端"无头像"与"缩略图生成中"响应；磁盘缓存按实例档案分目录 |
| `platform/logging` | `Logger` 实现 |
| `platform/locale` | 按应用语言的读写：清单的 `localeConfig` 与 `AppCompatDelegate.setApplicationLocales` |
| `platform/storage` | DataStore 文件位置 |
| `platform/diagnostics` | 手动性能基准的设备信息、窗口帧、内存与请求观察适配；私有报告、剪贴板与 FileProvider 导出 |

1. `core:network` 经 `@PlatformAdapterApi` 准入的入口向 `app/platform/image` 提供当前会话的 HTTP 调用工厂；该入口不属于业务 API，准入只出现在 `app/platform`，由架构测试检查。
2. 语言切换用 `AppCompatDelegate.setApplicationLocales`；清单声明 `android:localeConfig`，Android 12 及以下由 AndroidX 自动保存语言设置。
3. 应用锁用 androidx.biometric，允许设备凭据作为备选。
4. 清单权限随使用它的能力一起声明，运行时权限在第一次需要时请求。

## 13. 测试与质量

| 层级 | 对象 | 运行方式 |
|---|---|---|
| JVM 单元测试 | contract 解析（fixtures）、请求管线、实时通道、流读取与传输通道（`FakeMaiBotServer`）、会话状态机、Store、Repository 与 ViewModel | `testDebugUnitTest` |
| 契约覆盖测试 | §2 的六项检查、生成物校验值与 `Pending` 端点报告 | `:core:contract` 的单元测试 |
| 架构测试 | §5.4 中由 Konsist 检查的规则 | `:app` 的单元测试，以全部模块的 Kotlin 源码为输入 |
| 运行时依赖清单与许可映射 | 生成清单的格式、每个构件的映射、被引用许可文本的非空 | `:app` 的单元测试，清单由 `generateRuntimeLibraries<变体>` 任务生成到构建目录并作为 generated assets 打包 |
| 模块依赖检查 | §5.2 的允许依赖表 | 构建的配置阶段（§5.3） |
| 界面核对 | 用户在设备上逐项核对页面行为；不进入自动门禁，不由脚本或模拟器驱动 | 用户设备 |
| 实机测试 | 连接真实 MaiBot 实例，按本节第 3 条执行不改变实例状态的请求 | `liveTest`，不属于质量门 |
| 性能基准 | 应用内场景、采集、恢复、报告与历史比较；固定输入和当前实例模式各自标明范围 | 设置的开发者工具手动运行；协议、运行器和平台行为由单元测试覆盖 |
| 外部性能驱动 | Baseline Profile、Macrobenchmark、真实系统手势与冷启动 | `:benchmark`，按设备与驱动可用情况记录 |
| 发布与测量构建 | release/share 体积和语言配置；diagnostic 的 R8、回退、签名、实际混淆规则与测试运行库隔离 | `:app:verifyReleaseConfig`、`:app:verifyReleaseArtifact` 与 diagnostic 设备冒烟 |

1. 质量门是 `AGENTS.md` 规定的命令：`spotlessApply`、`spotlessCheck`、全树 `lintDebug` 与改动模块的纯 JVM 测试。交付前不执行全树 `testDebugUnitTest`，不新增或运行 Robolectric 测试，也不用 adb 控制模拟器。JVM 模块的约定插件应用 Android Lint 插件（`com.android.lint`），并注册同名的 `lintDebug` 与 `testDebugUnitTest` 任务，分别依赖该模块的 `lint` 与 `test`，模块级命令与全树命令覆盖的范围一致。
2. 测试替身只来自 `core:testing`；fixtures 按服务端领域分目录放在 `core/testing/fixtures/src/main/resources/fixtures/<领域>/`，各模块的测试经 `core:testing` 重新导出的 `Fixtures` 读取。
3. `liveTest` 是 `:core:session` 的独立测试套件，源码根与实例目录都由 `local.properties` 指定（`maipanel.liveTest.source`、`maipanel.liveTest.instance`）：`startLiveInstance` 负责校验、清理、写凭证、启动进程与等待健康检查（上限 60 秒），`stopLiveInstance` 按 PID 文件终止进程树并挂在 `finalizedBy` 上；测试经 `LiveMaiBot` 取得端点、凭证与会话，开始前按 `LIVE_TEST_TARGET` 核对实例版本。实例不可用时整个套件跳过。它只执行不改变实例状态、也不让服务端调用外部服务的请求，路径参数取自同一实例列表响应中的样本；各声明的判定标准：
   - Api 方法（GET）：响应解析成功。
   - `RealtimeEndpoint`：连接建立后完成握手；`ready` 通知由通道忽略，不作为就绪门槛。依次订阅 §7.2 中的订阅类域，订阅应答成功，限定等待时间内收到的快照与事件全部解码成功，然后退订。
   - `ImageEndpoint`：状态码与内容类型符合声明，含"无内容"与"生成中"状态。
   - `StreamEndpoint` 与 `TransferEndpoint`：执行前需要写操作，或会让服务端调用外部服务（代码仓库、模型提供商），不在 `liveTest` 中执行，由单元测试以 `FakeMaiBotServer` 与 fixtures 覆盖。

   按上述条件没有执行的声明（参数无法取得、会改变实例状态或会调用外部服务），在测试报告中列为未覆盖。
4. 运行时依赖清单由 `:app` 的 `generateRuntimeLibraries<变体>` 任务从各变体的运行时类路径生成到 `app/build/generated/runtimeLibraries/<变体>/assets/licenses/runtime-libraries.txt`，每个外部构件一行、只写 `group:name`、按字母排序；生成目录经 AGP 的 generated assets 进入打包，不写入源码树。许可文本每种许可一份放在 `feature/settings/src/main/assets/licenses/`；`:app` 的单元测试读取 debug 任务的输出，检查清单格式、每个构件都有映射、被引用的文本非空。
5. 性能验收以场景动作正确、样本与缺失信息可信、环境与负载变化可追溯为依据；按同环境重复轮次比较持续变化，不以跨设备固定时间判定通过。发布质量另检查体积：release 不高于 5.6 MiB，share 不高于 3.5 MiB；diagnostic 大小单独记录。diagnostic 继承 release 的 R8 与混淆规则，非调试、调试签名、matchingFallbacks 包含 release，运行时不得含 JUnit、Robolectric、MockWebServer、coroutines-test 等测试库。设备上验证 R8 后导航恢复、固定负载解码、自动场景与报告复制导出，未执行的设备项目明确保留状态。
6. 发布质量检查要求契约覆盖测试报告的 `Pending` 端点数为零。
7. 设备验收从应用设置的开发者工具进入，启动应用内场景并检查保存的报告。验证优化后的 diagnostic 构建、正式页面往返、停止与恢复、报告复制及系统分享；数据范围与尚未执行的项目随报告记录。

## 14. 按需创建

模块、包与平台设施在第一个真实使用方的施工任务中创建；§4 的目录是目标形态，§7.1 的领域表是能力归宿，两者都不是一次建齐的指令。

| 对象 | 创建时机 |
|---|---|
| `core` 模块 | 第一个使用它的施工任务 |
| `feature` 模块 | 该能力区域的第一个页面，按 `docs/construction/adding-a-feature.md` |
| `:core:form` | 第一个由 schema 驱动的表单页面 |
| `:tools:gen-endpoints` 与契约覆盖测试 | 契约快照在维护者本机就位后的第一个契约施工任务 |
| `app/platform/*` 的各个包 | 第一个需要该平台能力的功能 |
| `:benchmark` | 发布质量工作开始时 |
| 新的连接方式 | 第一个需要它的真实任务（§6.7） |

1. 共享能力从第一次使用起就放在 §11.5 指定的归属位置。
2. 新建模块时在同一次改动里完成：在 `settings.gradle.kts` 注册；目录与 namespace 按 §4 的规则；应用 §5.3 的约定插件；依赖符合 §5.2 的允许依赖表。
3. 新增的模块或依赖关系不在 §5.2 时，先修改本文档的 §5.1、§5.2 与模块依赖检查配置，再施工。

## 15. 架构变更

1. 模块集合、依赖方向、领域映射、数据格式、认证边界或导航结构发生变化时，在同一次改动里修改本文档。
2. 本文档描述目标架构与规则，不记录日期、状态与审批信息；变更经过由 Git 历史呈现。

