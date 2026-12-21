## 改动说明 / Summary

<!-- 说明这个 PR 改了什么、为什么改；关联并自动关闭 Issue 请写 Fixes #123 或 Closes #123，仅引用请写 Refs #123。 -->
<!-- Describe what changed and why. Use "Fixes #123" / "Closes #123" to auto-close an issue, or "Refs #123" to reference it. -->

## 改动类型 / Type of Change

- [ ] 系统 Hook / System Hook (`system` / `com.miui.powerkeeper`)
- [ ] 界面 — Material 3 Expressive (`UiStyle.Material`)
- [ ] 界面 — Miuix (`UiStyle.Miuix`)
- [ ] 文档与双语同步 / Documentation & i18n
- [ ] 脚本、构建与 CI / Scripts, Build & CI
- [ ] 其他 / Other

## 验证 / Verification

<!-- 写明实际执行过的检查与结果；无法实测的部分请说明原因。 -->
<!-- List the checks actually run and their results; explain any part that could not be tested on a device. -->

- [ ] `./gradlew --no-daemon :HyperGreeze:testDebugUnitTest`
- [ ] `./gradlew --no-daemon :HyperGreeze:lintDebug`
- [ ] `python3 scripts/check_docs.py`
- [ ] `python3 scripts/check_hook_targets.py`
- [ ] 真机验证（机型 / 系统版本 / 结果）/ Real-device test (Device / OS / Result):

## 检查清单 / Checklist

- [ ] 涉及 Hook：遵守 fail-open、配套 deoptimize、不静默跳过，并已同步 `FCM_HOOK_TECH_DOC.md` 与 `scripts/hook_targets.json` / Hook changes follow fail-open, deoptimize, no silent skip, and sync `FCM_HOOK_TECH_DOC.md` & `scripts/hook_targets.json`
- [ ] 涉及界面：只改动了对应的 UI 风格（Material 3 Expressive / Miuix），未连带修改另一种 / UI changes touch only the intended style without unintended cross-style edits
- [ ] 已同步更新相关文档（README / HELP 需中英双语）/ Related docs updated (bilingual for README / HELP)
- [ ] 已在 `CHANGELOG.md` 当前版本小节补充双语条目（如适用）/ Bilingual entry added to the current version section of `CHANGELOG.md` (if applicable)
- [ ] 不包含内部笔记、取证材料或与本次改动无关的文件 / No internal notes, forensic dumps, or unrelated files included
