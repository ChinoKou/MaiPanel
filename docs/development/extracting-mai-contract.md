# 按 Core 发行版本验证 MaiPanel

在 MaiPanel 根目录通过 Gradle Wrapper 指定本机克隆中已有的发行标签。一次可以验证一个或多个版本。

```powershell
.\gradlew.bat :tools:contract-extract:verifyCore '-PcoreVersions=1.3.19,1.4.2'
```

## 环境

`local.properties` 提供两个仓库相对路径。

```properties
maipanel.liveTest.source=.local/maibot-src
maipanel.liveTest.instance=.local/maibot-instance
```

已接受的基线契约固定保存在 `.local/api-contract/contract.json`，无需在 `local.properties` 中配置。

准备目标标签与 Git 对象，在工作区内配置 Core 源码和 `.venv` 解释器。当前源码正好对应目标提交时使用该环境。其他提交从同一克隆创建独立工作目录，在 `.local/core-sources/<commit>` 下用本机 `uv` 和 Python 3.12 同步依赖。有 `uv.lock` 时校验锁文件。依赖首次解析、部分克隆补充 Git 对象都可能需要联网。上游如要求确认使用条款，由维护者阅读和处理。

每轮启动在 `.local/maibot-instance` 下取得独立实例目录，测试使用本机 `8001` 端口。实例退出后可在该目录查看上游启动日志。日志和实例凭证仅供本机使用。

## 查看结果

打开 `.local/core-verification/matrix.json` 查看本次指定的每个版本。`PASSED` 表示端点要求、已登记的业务用例和候选样本回放全部通过。`INCOMPATIBLE` 表示有明确的接口或行为冲突。`UNVERIFIED` 表示环境、实例身份或测试执行条件不足。后两种结果都会让 Gradle 返回失败。

`minVerified` 和 `maxVerified` 根据本次按 PEP 440 排序的实测结果计算。遇到中间不兼容、后续恢复时，取恢复后的通过区间。要确定正式发布边界，传入待验证的发行版本集合，再根据报告修改 `CoreCompatibility.MIN_SUPPORTED`、`MAX_SUPPORTED`。

每个版本目录包含本轮 `report.json`，记录标签、Core commit、MaiPanel commit、功能检查结果。实例采集成功后可查看 `contract.json`、`changes.txt` 和 `samples/fixtures/config/`。`changes.txt` 的路径使用 JSON Pointer 转义。首次运行尚无本机基线时，报告会注明首次采集。

## 契约与用例

Python 观察器随测试进程启动，在本机实例实际处理请求时导出 FastAPI 注册的 HTTP 和 WebSocket 路由、挂载的 FastAPI 子应用和 OpenAPI。配置结构取自 bot、model 的 schema 接口。导出的路由保留完整清单，端点生成器从中选取已有产品领域的条目。

`LiveScenarios` 经 `LiveMaiBot.api()` 使用产品 Retrofit 接口。当前覆盖会话握手、读取麦麦设置和模型配置，以及创建模型副本、修改名称、重新读取、删除并确认删除。新增功能用例时登记操作名，并使用业务结果作为断言。样本通过同一实例取得，只采集获准作为 fixture 的响应。

`prepareCoreReplay` 使用现有测试模块的运行类路径。每轮把本次采集的 `samples` 放在类路径首位，再执行登记的 JUnit 类。这样可以直接用 `Fixtures.read` 对候选响应执行 `SchemaGapTest`、`ConfigRepositoryTest`、`ModelConfigRepositoryTest` 和 `CapturedConfigTest`。各套件的结果存放在版本目录的同名文本文件里。

## 接受与生成

修改客户端后可以执行 `:tools:contract-extract:replayCore -PcoreVersions=<版本>`，用已采集的本机样本重新执行 JVM 用例。

检查通过版本的报告与差异后，通过单一标签接受该版本的契约和样本。

```powershell
.\gradlew.bat :tools:contract-extract:acceptContract '-PcoreVersions=1.3.19'
```

该任务更新 `.local/api-contract/contract.json`、入库的 `Endpoints.kt` 和三份真实 fixture。审阅生成文件和测试资源的改动，再运行受影响模块的 `pureJvmTest`。仅需从已接受的基线重新生成 Kotlin 时，执行以下命令。

```powershell
.\gradlew.bat :tools:contract-extract:generateEndpoints
```
