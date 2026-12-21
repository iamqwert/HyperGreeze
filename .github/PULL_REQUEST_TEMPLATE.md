## 改动说明

<!-- 这个 PR 改了什么、为什么改；关联 Issue 请写 Refs #123。英文描述同样欢迎。 -->

## 验证

<!-- 写明实际执行过的检查与结果；无法实测的部分请说明原因。 -->

- [ ] `./gradlew --no-daemon :HyperGreeze:testDebugUnitTest`
- [ ] `./gradlew --no-daemon :HyperGreeze:lintDebug`
- [ ] `python3 scripts/check_docs.py`
- [ ] `python3 scripts/check_hook_targets.py`
- [ ] 真机验证（机型 / 系统版本 / 结果）：

## 检查清单

- [ ] 涉及 Hook：遵守 fail-open、配套 deoptimize、不静默跳过，并已同步 `FCM_HOOK_TECH_DOC.md` 与 `scripts/hook_targets.json`
- [ ] 涉及界面：只改动了对应的 UI 风格（Material 3 Expressive / Miuix），未连带修改另一种
- [ ] 已同步更新相关文档（README / HELP 需中英双语）
- [ ] 已在 `CHANGELOG.md` 当前版本小节补充双语条目（如适用）
- [ ] 不包含内部笔记、取证材料或与本次改动无关的文件
