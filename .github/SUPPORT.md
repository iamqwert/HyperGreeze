# 获取支持

在提问之前，请先阅读 [使用帮助](../HELP.md)（英文：[HELP_EN.md](../HELP_EN.md)），其中已覆盖安装步骤、白名单说明、记录页用法、常见问题与已知边界。

## 在哪里提问

- **使用问题、疑似缺陷、功能建议**：通过 [Issues](https://github.com/iamqwert/HyperGreeze/issues) 按模板提交。提交前请先在应用「记录」页导出诊断文本并附上。
- **安装与下载**：仅从 [Releases](https://github.com/iamqwert/HyperGreeze/releases) 获取正式安装包。
- **钩点实现与原理**：见 [技术文档](../FCM_HOOK_TECH_DOC.md)。
- **安全漏洞**：不要开公开 Issue，请按 [安全策略](SECURITY.md) 私下报告。
- **行为准则问题**：见 [贡献者公约](CODE_OF_CONDUCT.md)。
- **参与开发**：见 [参与贡献](../CONTRIBUTING.md)。

## 提问前请准备

1. 模块版本（应用「关于」页）、HyperOS / Android 版本与机型。
2. 「记录」页导出的诊断文本，以及框架管理器（如 LSPosed、Vector）导出的模块日志（如 `modules_*.log`）；若记录页显示「模块未响应查询」，请附 `adb logcat -d | grep "HyperGreeze active in"` 的输出。
3. 复现步骤，并注明当时是锁屏、飞行模式、睡眠模式还是刚划掉过应用。

## 不在支持范围

- 模块不保活应用、不阻止系统回收、不修改代理或 DNS，这些行为不视为缺陷。
- 非 HyperOS 系统、未启用 libxposed API 102 框架的环境不保证可用。
- 来源不明的安装包、自行修改签名的构建不受支持。
