# 无障碍说明

## 目标与现状

本应用面向 HyperOS 3 / 4，界面基于 Jetpack Compose 构建，提供 Material 3 Expressive 与 Miuix 两种风格。两种风格共享同一套语义标注与语言资源。

目前尚未完成针对 TalkBack、大字号与色觉障碍的完整专项审计。如在操作中遇到障碍，欢迎反馈，见下方「报告无障碍障碍」。

## 已做的支持

- **语言**：支持简体中文与英文界面。默认跟随系统语言，也可在应用内切换，切换后即时生效。
- **控件语义**：开关、复选框等使用 Compose 语义（`Role.Switch`、`Role.Checkbox`），页面标题使用 `heading()`，装饰性元素标记 `contentDescription = null`。
- **工具提示**：顶栏图标等控件保留 `contentDescription` 供读屏读取；Miuix 风格下不弹出视觉气泡，仅保留读屏说明。
- **状态播报**：白名单行状态变化与下拉刷新结果通过 `A11yUtils.announce` 主动播报；播报受系统无障碍服务开关保护，异常不会导致界面崩溃。

## 已知限制

- 记录页的事件与诊断信息以密集文本展示，读屏朗读篇幅较长，尚未提供精简的朗读摘要。
- 尚未针对超大字体（系统字体缩放）与高对比度模式做逐页适配与验证。
- Miuix 风格的玻璃与模糊效果、Material 3 Expressive 的动态形状在低视力场景下的对比度表现尚未系统审计。

## 报告无障碍障碍

- 通过 [Issues](https://github.com/iamqwert/HyperGreeze/issues) 选择 **「无障碍反馈 / Accessibility Report」** 模板提交。
- 请说明机型、HyperOS / Android 版本、模块版本、使用的辅助功能（如 TalkBack 及版本）、操作路径，以及预期结果与实际结果。
- 涉及安全或隐私问题请按 [安全策略](SECURITY.md) 私下报告。

## 参与改进

- 新增或修改控件时补充语义标签与状态描述，装饰性元素标记 `contentDescription = null`。
- 保证可点击区域足够大、文字对比度达标。
- 修改播报逻辑时参考 [A11yUtils.kt](../HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/A11yUtils.kt)，确保无障碍服务关闭或抛出异常时不崩溃。
- 界面改动的风格边界与验证要求见 [参与贡献](../CONTRIBUTING.md)。
