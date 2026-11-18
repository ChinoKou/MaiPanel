# 契约提取与本机实例工作流

本说明面向维护者：从锚定的 MaiBot 源码克隆静态提取契约声明事实，用本机托管实例核对并捕获配置 schema，再更新入 git 的生成物与测试 fixture。

锚点：MaiBot `v1.3.19`，commit `c6429547af711555e3d4d1b8d04b413572cb616c`。工作流不写版本分支，也不为其他版本提供路径。

## 1 环境准备

1. 先检查本机是否装有 astral 的 `uv` 工具链（`uv --version`）。有则用它建立环境。
2. 检查可用的 Python 版本。3.12 与 3.13 属于安全范围；3.14 目前未验证；3.15 不要使用。
3. 使用 `uv sync` 时追加 `--python 3.12` 或 `--python 3.13` 明确解释器版本，避免同步到未验证的版本。
4. 没有 `uv` 时检查系统 Python，用 `python -m venv` 建立虚拟环境，再用 pip 安装依赖。pip 安装必须带 `--index-url`，源地址取 `pyproject.toml` 中声明的地址。
5. `uv` 与可用 Python 都没有时立即停手向使用者请示，禁止自行安装 Python 等环境组件。可供使用者选择的路径有两条：协助安装 `uv` 后继续流程，或由使用者自行配置完成后通知助手继续。

环境与克隆都放在 `docs/dev/maibot-src`（已 gitignore），不进入仓库资产。

## 2 本机配置

仓库根 `local.properties`（已 gitignore）提供三个键：

| 键 | 含义 | 示例 |
|---|---|---|
| `maipanel.contractSnapshot` | 契约快照目录，`:tools:gen-endpoints` 的输入 | `docs/dev/api-contract` |
| `maipanel.liveTest.instance` | 本机 MaiBot 实例目录，`liveTest`、`startLiveInstance`、`compareContract` 共用 | `docs/dev/maibot-instance` |
| `maipanel.liveTest.source` | MaiBot 源码根，`startLiveInstance` 与 `extractContract` 使用 | `docs/dev/maibot-src` |

三个键都在任务执行期读取，不写进配置缓存的输入记录。缺键时任务直接报错，不使用默认路径。

## 3 克隆与锚定

```powershell
git clone --filter=blob:none https://github.com/Mai-with-u/MaiBot.git docs/dev/maibot-src
git -C docs/dev/maibot-src checkout c6429547af711555e3d4d1b8d04b413572cb616c
```

`extractContract` 会核对克隆的 `HEAD` 与标签：commit 不等于锚点 commit，或 `git describe` 去掉前缀 `v` 后不等于锚点版本时直接失败。源码根必须包含 `bot.py`、`src/webui` 与 `.venv/Scripts/python.exe`。

## 4 运行命令

### 4.1 静态导出

```powershell
.\gradlew.bat :tools:contract-extract:extractContract
```

扫描 `src/webui` 与 `src/files` 的路由声明，以及 `src` 下的配置类，产出声明事实与端点索引。解析不了的路由写成 `unresolved` 记录（文件、行号、原因）；`unresolved` 不是零时任务失败，修复解析规则后重跑。

### 4.2 本机实例

```powershell
.\gradlew.bat :core:session:liveTest                 # 自动启动实例、跑只读实机测试、结束后停止实例
.\gradlew.bat :core:liveinstance:stopLiveInstance    # 按 run.pid 终止进程树并删除 PID 文件
```

`startLiveInstance` 作为 `liveTest` 的依赖使用；它挂了 `finalizedBy(stopLiveInstance)`，单独执行时会在本次构建结束时自动停止实例，不用于长驻。

端口固定 `8001`，健康检查 `http://127.0.0.1:8001/api/webui/health`，60 秒无响应按失败处理。空白实例冷启动到健康检查通过约 6 至 8 秒。端口被占用或已有实例在运行时启动直接失败，工具不结束别的进程。实例标准输出写 `docs/dev/maibot-instance/run.log`，失败时输出末尾 40 行。

清理只作用于实例目录的 `data/` 与 `config/`，源码根不受影响。实例目录必须位于工作区 `docs/dev/` 下，不得等于或位于源码根内部。

### 4.3 实例比对与 schema 捕获

```powershell
.\gradlew.bat :tools:contract-extract:compareContract
```

任务自己拉起实例并在结束后停止（依赖 `startLiveInstance`、收尾挂 `stopLiveInstance`），不需要先手工启动。它登录实例、请求 `GET /api/webui/config/schema/bot`、核对实例版本等于 `LIVE_TEST_TARGET`，并把静态声明事实与实例 schema 比对。产物不含凭证与实例绝对路径，凭证只以占位值出现。

### 4.4 重新生成端点

```powershell
.\gradlew.bat :tools:gen-endpoints:generateEndpoints
```

输入是 `maipanel.contractSnapshot` 指向目录里的 `endpoint-index.md`。核对 `Endpoints.kt` 的 `git diff` 后，把 `maipanel.contractSnapshot` 恢复为 `docs/dev/api-contract`。

## 5 产物位置

| 产物 | 位置 | 入 git |
|---|---|---|
| 源码克隆与虚拟环境 | `docs/dev/maibot-src/` | 否 |
| 本机实例目录 | `docs/dev/maibot-instance/` | 否 |
| 声明事实 | `docs/dev/contract-extract/facts.json` | 否 |
| 生成的端点索引与领域占位文档 | `docs/dev/contract-extract/snapshot/` | 否 |
| 实例 schema 与比对报告 | `docs/dev/contract-extract/instance-schema.json`、`diff-report.md` | 否 |
| 真实 schema fixture | `core/testing/fixtures/src/main/resources/fixtures/config/bot-schema-real.json` | 是 |
| 生成物 | `core/contract/.../generated/Endpoints.kt` | 是 |

## 6 fixture 的维护责任

`bot-schema-real.json` 是脱敏后的实例响应，头部 `fixtureSource` 记录来源仓库、commit、版本与捕获方式。更新责任与触发条件：

1. 锚点 commit 变化时：重新克隆、重新 `extractContract` 与 `compareContract`，用捕获的响应更新 fixture，并在同一次改动里更新受影响的契约与测试。
2. 上游在锚点内部补齐了 schema 信息时：只重跑 `compareContract` 并用新响应更新 fixture。
3. fixture 是测试资产，入 git；`facts.json` 是静态事实，不入 git，也不能直接当 fixture 使用。

## 7 失败处理

| 现象 | 处理 |
|---|---|
| `unresolved` 不为零 | 补齐解析规则后重跑，禁止猜测路径或静默跳过 |
| 健康检查 60 秒无响应 | 查看 `run.log` 末尾输出定位实例问题，不放宽时限 |
| 端口被占用 | 由维护者处理占用端口的进程，工具不自动结束别人的进程 |
| 实例版本与 `LIVE_TEST_TARGET` 不一致 | 核对克隆与实例是否同一锚点，停止并重新克隆 |
| 登记、比对产物出现 64 位十六进制串或本机路径 | 视为脱敏失败，检查 `Desensitizer` 与实例输出，禁止提交 |

## 8 硬约束

1. 实例目录与源码根只能来自 `local.properties`，必须通过源码根与实例目录两道校验；实例目录不得等于仓库根或源码根，也不得位于源码根内部。
2. 不打印凭证与响应原文；比对报告只写结构、状态码与差异项。
3. `unresolved` 必须为零才能继续。
4. `maipanel.contractSnapshot` 用完必须恢复为 `docs/dev/api-contract`。
5. 克隆、环境、实例与导出产物全部放在 `docs/dev/` 下，不碰工作区外的路径。

## 9 测试分层

契约相关的测试分两类，质量门按类别执行：

| 类别 | 运行条件 | 覆盖内容 | 命令 |
|---|---|---|---|
| 纯 JVM 门禁 | 不需要实例 | 契约 DTO 与 Parser、端点声明与路径逐字一致、`Endpoints.kt` 校验值、schema 转表单的缺口断言（`core:form` 的 `SchemaGapTest`）、侧栏分区与 schema 一致性（`feature:config` 的 `SidebarSchemaCoverageTest`）、超时注解 | `.\gradlew.bat :core:contract:test`、`.\gradlew.bat :core:form:testDebugUnitTest`、`.\gradlew.bat :feature:config:testDebugUnitTest` |
| 本机实例测试 | 需要 `local.properties` 的实例目录与源码根 | 健康检查、版本、鉴权与首次配置状态；契约比对 | `.\gradlew.bat :core:session:liveTest`、`.\gradlew.bat :tools:contract-extract:compareContract` |

实例测试需要 `local.properties` 的实例目录与源码根；缺键时任务跳过，失败处理见第 7 节。

## 10 测试 fixture 的更新流程

1. 维护者本机执行 `.\gradlew.bat :tools:contract-extract:compareContract`，产物包含脱敏后的实例 schema。
2. 用新响应更新 `core/testing/fixtures/src/main/resources/fixtures/config/bot-schema-real.json`，保留头部 `fixtureSource` 并写明来源 commit、版本与捕获方式。
3. 重跑第 9 节的纯 JVM 门禁：占位标签、覆盖表条目、侧栏分区三类断言会指出后端已补或未补的信息。
4. 覆盖表（`core:form` 的 `ConfigOverrides`）只保留后端仍缺该信息的条目；后端补齐后删除条目，测试随失败提示清理。
