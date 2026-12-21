# 参与贡献

感谢愿意改进 HyperGreeze。本项目面向 HyperOS 3 / 4，直接 Hook 系统框架，改动面小但影响面大，因此合入标准偏向「有依据、可验证、不越界」。

参与本项目即表示同意遵守 [行为准则](.github/CODE_OF_CONDUCT.md)。

## 反馈问题

- 先阅读 [使用帮助](HELP.md)（英文：[HELP_EN.md](HELP_EN.md)），确认现象是否属于已知边界。
- 通过 [Issues](https://github.com/iamqwert/HyperGreeze/issues) 按模板反馈，并附上应用「记录」页导出的诊断文本。
- 不要在公开 Issue 中粘贴账号、设备序列号等敏感信息。
- 安全问题请按 [安全策略](.github/SECURITY.md) 私下报告，不要开公开 Issue。
- 首次参与代码或文档贡献时，可在 [Issues](https://github.com/iamqwert/HyperGreeze/issues) 筛选 `good first issue` 或 `help wanted` 标签（常见低门槛方向包括双语文档校对、界面细节、单元测试及 [无障碍说明](.github/ACCESSIBILITY.md) 中的待完善项）。

## 开发环境

- **JDK 21**（CI 使用 Temurin 21；项目 JVM target 为 21）。
- **Android SDK**：`compileSdk 37`、`minSdk 35`、`targetSdk 37`，只需安装对应 Platform 与 build-tools。
- **Gradle**：使用仓库自带的 wrapper（Gradle 9.9.4），无需本地安装。
- 在根目录创建 `local.properties`（已 gitignore）写入 `sdk.dir=<Android SDK 路径>`。
- 模块为 `:HyperGreeze`，APK 仅含 `arm64-v8a`。

## 构建与安装

本机验证用 debug 签名即可：

```bash
./gradlew --no-daemon -PallowDebugSignedRelease :HyperGreeze:assembleRelease
adb install -r HyperGreeze/build/outputs/apk/release/HyperGreeze-*.apk
```

- Windows 下将 `./gradlew` 换成 `gradlew.bat`。
- `-PallowDebugSignedRelease` 仅用于本机验证：未配置正式 keystore 时会用公开的 debug 密钥签名，**不要用这种包发布**。正式签名与 Release 由维护者通过 GitHub Actions 触发。
- 维护者可用 [scripts/release_local.ps1](scripts/release_local.ps1) 在本机完成校验、出包与安装（需 PowerShell 7）。
- 改动 Hook 后必须重新构建并安装到真机验证：模块会热重载，日志中的 run-id 变化才能证明运行的是新代码；仅改文档无需重新构建。

## 提交前检查

在开 PR 前，本地至少跑通与 CI 相同的检查：

```bash
python3 scripts/check_docs.py
python3 scripts/check_hook_targets.py
./gradlew --no-daemon :HyperGreeze:testDebugUnitTest
./gradlew --no-daemon :HyperGreeze:lintDebug
```

- 修改 `README*` / `HELP*` 等 Markdown 后运行 `check_docs.py`，确认链接与章节引用有效。
- 修改 Hook 或 [FCM_HOOK_TECH_DOC.md](FCM_HOOK_TECH_DOC.md) 的钩点清单后运行 `check_hook_targets.py`；若本地有 ROM 反编译目录，可加 `--dex <rom-dump 目录>` 做符号级校验，清单变更后用 `--write` 重新生成 `scripts/hook_targets.json`。

## 代码约定

### Hook

- **先求证再动手**：核实目标类、方法签名、ClassLoader、运行进程与调用时序，结合源码、反编译与运行日志判断，区分 OS 3 与 OS 4 的差异，不要因为缺少某一代真机就删除仅该代存在的方法。
- **fail-open**：判定逻辑放在 `try/catch` 内，异常只记日志并调用 `chain.proceed()`，不得阻断目标方法的正常执行流。
- **配套 deoptimize**：被 Hook 的方法必须配套去优化，避免 ART 优化导致 Hook 失效。
- **不静默跳过**：跨代缺失的钩点使用 `logSkip` / `logSkipOtherGeneration` 记录。
- **不依赖 root**：模块不得引入 `su` 等提权路径。
- 钩点实现、诊断方法与适用边界见 [FCM_HOOK_TECH_DOC.md](FCM_HOOK_TECH_DOC.md)；该文档只记录最新版本的钩点与诊断方法，不写历史记录。

### 界面

- 项目同时提供 **Material 3 Expressive**（`UiStyle.Material`）与 **Miuix**（`UiStyle.Miuix`）两套风格，界面代码位于 `ui/`、`theme/`、`mcu/`、`records/`、`nav/`。
- 处理一种风格时，不要连带改动另一种风格，除非需求明确要求。
- 版本以 `gradle/libs.versions.toml` 为准，沿用现有的 Compose、Material 3 Expressive、Miuix 与 libxposed API 102 写法，避免无关重构。

### 配置与记录

- 记录页数据源唯一为 `system_server` Hook 通道，不要重新引入其他采集通路。
- 退役配置项统一登记到 `Prefs.kt` 的 `RETIRED_CONFIG_KEYS`，由启动时自动清理。

## 文档与更新日志

- 用户文档保持中英同步：[README.md](README.md) / [README_EN.md](README_EN.md)、[HELP.md](HELP.md) / [HELP_EN.md](HELP_EN.md)。
- [CHANGELOG.md](CHANGELOG.md) 的当前版本小节会被直接抽取为 Release Notes，按既有格式维护，中英分块写作：

```markdown
## <versionName> (<versionCode>)

### 简体中文

---

<中文条目>

### English

---

<English entries>
```

- 文档简洁准确、与代码同步；内部笔记、分析报告与取证材料不要提交入库。

## 提交 Pull Request

1. 从 `main` 创建分支完成改动。
2. PR 描述写清：改了什么、为什么改、如何验证（单测 / Lint / 文档检查 / 真机机型与系统版本），以及是否更新了文档与 `CHANGELOG.md`。
3. CI 会运行文档检查、钩点校验、单元测试、Lint 与 Release 构建，请确保全部通过。
4. 涉及系统行为的改动需要可复现的验证步骤与运行时证据；没有运行时确认的行为改动通常只会停留在讨论阶段。

提交信息建议使用简洁的约定式风格（如 `fix(ui): ...`、`feat(hook): ...`）。
