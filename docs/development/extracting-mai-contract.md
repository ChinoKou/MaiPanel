# 按 Core 发行版本验证 MaiPanel

在 MaiPanel 根目录通过 Gradle Wrapper 指定本机克隆中已有的发行标签。一次可以验证一个或多个版本。

```powershell
.\gradlew.bat :tools:contract-extract:verifyCore '-PcoreVersions=1.3.19' --no-configuration-cache --no-parallel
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

打开 `.local/core-verification/matrix.json` 查看本次指定的每个版本。`PASSED` 表示端点要求、非 OpenAPI 协议事实、已登记的全领域业务用例和候选样本回放全部通过。`INCOMPATIBLE` 表示有明确的接口或行为冲突。`UNVERIFIED` 表示环境、实例身份或测试执行条件不足。后两种结果都会让 Gradle 返回失败。

`minVerified` 和 `maxVerified` 根据本次按 PEP 440 排序的实测结果计算。遇到中间不兼容、后续恢复时，取恢复后的通过区间。要确定正式发布边界，传入待验证的发行版本集合，再根据报告修改 `CoreCompatibility.MIN_SUPPORTED`、`MAX_SUPPORTED`。

每个版本目录包含本轮 `report.json`，记录标签、Core commit、MaiPanel commit、全领域功能检查结果与每个回放套件的通过状态。实例采集成功后可查看 `contract.json`、`changes.txt` 和 `samples/fixtures/<domain>/`。`changes.txt` 的路径使用 JSON Pointer 转义，同时覆盖端点、schema 与 `protocolFacts` 协议事实的变化。首次运行尚无本机基线时，报告会注明首次采集。

## 契约、协议事实与用例

Python 观察器（`tools/contract-extract/runtime/export_routes.py`）随测试进程启动，在本机实例实际处理请求时导出 FastAPI 注册的 HTTP 和 WebSocket 路由、挂载的 FastAPI 子应用、OpenAPI，以及非 OpenAPI 协议事实 `protocolFacts`（包含推理上下文项版本、允许后缀、工具追踪窗口、WebSocket 实时域与 `PlannerDeltaEncoder` 增量基准上限、聊天消息序列化器版本等）。配置结构取自 bot、model 的 schema 接口。导出的路由保留完整清单，端点生成器从中选取已有产品领域的条目，`checkProtocolFacts` 将 `protocolFacts` 与客户端契约常量逐项校验。

`MockOpenAiServer` 在 `verifyCore` 期间监听本机随机回环端口（`127.0.0.1:0`），通过产品模型配置接口临时接管实例的模型请求，离线提供确定性的模型测试工具回报、Planner 思考与 `reply`/`stop` 工具调用及 Replyer/重放响应，不访问外网且不产生外部费用。

`LiveScenarios` 通过产品 `LiveMaiBot.api()`、`RealtimeChannel` 与 `TransferChannel` 驱动全部已施工模块：

- 连接底座：握手、认证、版本兼容、首次配置状态与匿名只读探针；
- 首页底座：系统状态、本地存储、更新公告与确认、历史记录及真实流量后的统计仪表盘；
- 麦麦设置与模型管理：配置 schema、配置树、模型配置副本生命周期以及接入假模型后的 `ModelsApi`；
- 麦麦日志：`WS logs` 初始回放快照、实时日志推送与退订；
- 麦麦聊天：聊天元信息、平台、适配器默认策略、用户表情上传与删除、文件能力开关、文件上传/文本读取/限时下载/删除、并发 `WS chat` 收发与 `WS maisaka_monitor`（捕获真实 `planner.progress` + `planner.delta` 增量序列与 `sessions.snapshot`、`stage.snapshot`）、会话详情、提示词与私聊暂停写回、删除测试会话收尾；
- 推理过程：阶段目录、文件分页、v6 结构化日志与 HTML 预览、正反工具调用追踪、运行中活跃上下文与重放。

采集样本经 `SamplePrivacy.kt` 脱敏与确定性规范化（去除本机路径、随机 ID、动态时间戳、耗时与随机回环端口，保留真实字段结构与跨样本关联引用），按领域输出至 `samples/fixtures/<domain>/<name>.json`，保证连续采集逐字节一致。

`prepareCoreReplay` 读取 `tools/contract-extract/build.gradle.kts` 中 `replaySuites` 登记的全部回放套件（覆盖 `:core:contract`、`:core:network`、`:core:form` 与全部已施工 `:feature:panel:*`、`:feature:apps:*` 模块），每轮把本次采集的 `samples` 放在类路径首位执行 JUnit 类，结果保存在版本目录的同名文本文件里。`:tools:contract-extract:pureJvmTest` 中的 `SampleRegistryGuardTest` 与 `ReplayCoverageGuardTest` 保护样本注册表与入库 `*-real.json` 双向一致，并要求每个消费服务端契约的业务模块都接入回放。

## 接受与生成

修改客户端后可以执行离线回放，用已采集的本机样本重新执行全部登记的 JVM 套件：

```powershell
.\gradlew.bat :tools:contract-extract:replayCore '-PcoreVersions=1.3.19' --no-configuration-cache --no-parallel
```

检查通过版本的报告与差异后，通过单一标签接受该版本的契约和全部真实样本：

```powershell
.\gradlew.bat :tools:contract-extract:acceptContract '-PcoreVersions=1.3.19' --no-configuration-cache --no-parallel
```

该任务更新 `.local/api-contract/contract.json`、入库的 `Endpoints.kt` 以及 `core/testing/fixtures/src/main/resources/fixtures/<domain>/` 下的全部 `*-real.json` 样本。审阅生成文件和测试资源的改动，再运行受影响模块的 `pureJvmTest`。仅需从已接受的基线重新生成 Kotlin 时，执行以下命令：

```powershell
.\gradlew.bat :tools:contract-extract:generateEndpoints
```
