# HyperGreeze：Hook 实现与诊断技术文档

> 本文档记载当前版本的 Hook 目标、运行时机制与诊断方法；若与源码存在差异，以源码与 `META-INF/xposed` 清单为准。
>
> **适用版本**：`5.1.0 (71)`　**更新日期**：2026-12-28
> **证据口径**：✅ 源码/字节码已核 · 🟡 真机实测记载 · ⚠️ 跨代待目标机复核

---

## 速览

- **作用域**：仅 `system`（`system_server`）与 `com.miui.powerkeeper`。不注入 `com.google.android.gms`，不调用 `su`，不改 SELinux。
- **定位**：按白名单收窄的系统省电策略放行器——放行 HyperOS 对 FCM 广播与 GMS 的冻结、自启动、Alarm、强停与睡眠断网限制；不保活目标应用。
- **工程约束**：`minSdk 35`、`arm64-v8a`；所有 hook 回调遵守 **fail-open**（捕获异常并 `chain.proceed()`），不阻塞系统关键线程。
- **验收方式**：日志 tag `HyperGreeze`；开启「显示调试日志」后查看 `HyperGreeze active in …: N hook(s) installed, M target(s) absent…`，或在模块「记录」页直接导出诊断文本。

---

## 1. 架构与运行时机制

### 1.1 加载、分组隔离与热重载

```text
Xposed 框架（libxposed API 102，如 LSPosed / Vector；META-INF/xposed/module.prop: minApi=102, targetApi=102, staticScope=true, autoHotReload=true）
  ├─ system_server        → Hooker.onSystemServerStarting → HookLog.refresh → systemServerGroups (21 groups) → logSummary
  └─ com.miui.powerkeeper → Hooker.onPackageReady [isFirstPackage] → HookLog.refresh → powerKeeperGroups (6 groups) → logSummary
```

- **分组隔离**：`Hooker` 将目标组织为 `systemServerGroups` 与 `powerKeeperGroups` 两张表；`InstallBookkeeping.installGroup` 捕获组级 `Throwable`（输出 `Failed to <verb> <name>`），单组失败不影响其余组安装。
- **去重与计数**：`hookE(executable)` 统一计入 `hooksInstalled`（包含探针与构造器 hook）并配套 `deoptimize`；API ≥ 102 时调用 `setId(executable.toGenericString())` 去重。
- **两级缺失记账**：本代应有却缺失走 `logSkip`（INFO，计入摘要 `target(s) absent`）；另一代才有的符号走 `logSkipOtherGeneration`（DEBUG，单独合并输出，不污染本代缺失计数）。
- **热重载语义**：`onHotReloading` 保存 `(process, classLoader)`；`onHotReloaded` 先遍历 `oldHookHandles` 执行 `unhook()` 再重跑安装。热重载路径会 flush 跨代缺失与探针，但不经过 `onSystemServerStarting` / `logSummary`，无摘要行属预期。

### 1.2 ClassLoader、线程与异常约束

| 维度 | 约束与实现 |
| --- | --- |
| **ClassLoader** | `services.jar` / `miui-services.jar` 走 `onSystemServerStarting` 的 `param.classLoader`（查找 `com.android.server.*` 必须用 host `classLoader.loadClass`，`Class.forName` 无法解析 boot classpath 成员）。`AmlMiuiThirdPartScorer` 位于 `miui-wifi-service.jar`，主 loader 不可达，需借 `MiuiWifiService` / `AmlConnectivityService` / `MiuiNetPathOptimizerService` binder 实现类 loader，并由后台线程 `fcmlive-wifi-scorer` 重试 40×3s。 |
| **多进程隔离** | `system_server` 与 `com.miui.powerkeeper` 各自持有一份 `Hooker` 与 `InstallBookkeeping`，静态状态与计数器不共享；remote prefs 在 hook 进程只读，由模块 UI 通过 `XposedService` 写入。 |
| **线程模型** | hook 回调运行在系统/binder 线程，禁止 sleep、磁盘/网络 IO 或切协程。重活交由独立线程：`fcmlive-allowlist`（串行化配置重载与扫描）、`fcmlive-allowlist-register`（早启动接收器注册，120×1s 重试）、`fcmlive-wifi-scorer`（40×3s daemon）、睡眠退出恢复独立 `Thread`。 |
| **异常隔离** | 判定逻辑全部包裹 `try/catch (Throwable)`，异常仅记日志并 `chain.proceed()`；`getSystemContext()` 失败只记一次 WARN，`gmsUid()` 失败返回 `null` 并跳过。组级 try/catch 无法捕获 native crash / ANR / watchdog。 |

### 1.3 白名单、多用户与 FCM 识别

- **白名单语义（`AllowlistGate.moduleAppliesTo`）**：
  - `com.google.android.gms` / `com.google.android.gms.persistent` 无条件返回 `true`。
  - 空白名单对非 GMS 应用一律返回 `false`（维持系统原判）；读取远程配置失败时保留上次快照（fail-closed）。
  - 「自动勾选新装 FCM 应用」公式：`effective = allowlist ∪ (当前 FCM 扫描 − baseline)`；baseline 缺失时该扩宽自动关闭。
  - 配置变更通过 libxposed API 102 原生 `RemotePreferences` `OnSharedPreferenceChangeListener`（`RemotePrefsObserver`）直接推送到 `system_server` 与 `com.miui.powerkeeper`；`AllowlistGate` 仅监听系统受保护广播 `ACTION_PACKAGE_ADDED / REPLACED` 用于自动勾选新装应用。
- **多用户兼容**：`Hooker.isGmsUid(uid)` 使用 `uid % 100000` 兼容副用户与手机分身（`userId=999`）；GMS 后台控制回写与扫描支持多用户路径。
- **FCM 客户端识别（`FcmAppScan` / `ProcessCleanerHooks`）**：检查五项信号：① `FirebaseMessagingService` 子类、② `FirebaseInstanceIdReceiver`、③ `MESSAGING_EVENT`、④ c2dm `RECEIVE`、⑤ Google 通知平台 `PushReceiver`；满足 **②③④ 任二，或 ② / ③ / ⑤ 任一单独命中** 即判定为 FCM 客户端。

### 1.4 核心文件索引

| 文件 | 职责 |
| --- | --- |
| [Hooker.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/Hooker.kt) | 模块入口、分组表、生命周期、GMS UID 与系统上下文 |
| [InstallBookkeeping.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/InstallBookkeeping.kt) | hook 计数、`setId` 去重、两级缺失与探针合并摘要 |
| [HookLog.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/HookLog.kt) | `HyperGreeze` 调试日志门控 |
| [AllowlistGate.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/AllowlistGate.kt) | 白名单加载/刷新、自动勾选与发送者校验 |
| [GreezeHooks.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/GreezeHooks.kt) | greeze 冻结/广播/网络安全网、c2dm 后 10s Job 放行、`isRestrictReceiver` |
| [GmsSupport.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/GmsSupport.kt) | 不限制名单持久化修复、userTable 回写、P22 恢复与探测工具 |
| [AmsHooks.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/AmsHooks.kt) | AMS 广播投递（补 `FLAG_INCLUDE_STOPPED_PACKAGES`） |
| [ProcessCleanerHooks.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ProcessCleanerHooks.kt) | `ProcessManagerService#isForceStopEnable` 防误强停与 FCM 识别 |
| [AlarmGate.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/AlarmGate.kt) | GMS Alarm 投递、息屏对齐/延迟跳过与 SSRU 豁免 |
| [WakeLockGate.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/WakeLockGate.kt) | GMS partial wakelock 策略放行 |
| [SleepModeGate.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/SleepModeGate.kt) | 旧代睡眠链保护 + PowerKeeper 手机/平板睡眠保网 |
| [WifiWeakSignalSwitch.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/WifiWeakSignalSwitch.kt) | 弱 WiFi 评分临时 clamp |
| [PowerKeeperHooks.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/PowerKeeperHooks.kt) | `GmsObserver`、`NetdExecutor`、场景编译、`AppStandbyController`、不限制名单、微信 doze keepout |
| [SystemProbes.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/SystemProbes.kt) | 启动期只读存在性探针 |
| [HookerSupport.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/HookerSupport.kt) / [Prefs.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/Prefs.kt) | 反射工具、常量、配置键与主/子开关规则 |

---

## 2. FCM 投递链路与判定矩阵

### 2.1 简化调用链

```mermaid
flowchart TD
  GMS["GMS 发送 c2dm RECEIVE"] --> AMS["AMS#broadcastIntentWithFeature (S17)"]
  AMS -->|"GMS + c2dm + 允许"| FLAG["补 FLAG_INCLUDE_STOPPED_PACKAGES"]
  FLAG --> AUTO["BroadcastQueueModernStubImpl#checkApplicationAutoStart (S9)"]
  AUTO -->|"GMS + c2dm + 允许"| RES["GreezeManagerService#isRestrictReceiver (S10)"]
  AUTO -->|"其他"| ROM1["ROM 自启动判定"]
  RES -->|"命中"| WIN["记录 10s 唤醒窗 + tryDelayFreeze(10s) + isUidFrozen 时 thawUidAsync → 返回 false"]
  RES -->|"未勾选"| ROM2["chain.proceed() 交回 ROM"]
  WIN --> APP["目标应用接收器执行"]
  APP -->|"10s 内调度 WorkManager/Job"| JOB["GreezeManagerService#isJobRestrict (S10) → 改答 false"]
```

> `isAllowBroadcast`（S2）的唯一调用方是 `isRestrictReceiver`（S10）；c2dm 在 S10 入口即已作答，S2 仅保留 GMS 自身的 `CN_DEFER_BROADCAST` 分支。

### 2.2 核心判定矩阵

| 触发条件 | 介入点 | 模块行为 |
| --- | --- | --- |
| `caller = GMS` + `action = c2dm.RECEIVE` + `callee ∈ 允许集` | S17 / S9 / S10 | 补 stopped 标志 → 入口答 `true` → 记 10s 唤醒窗、`tryDelayFreeze(10s)`、若已冻则 `thawUidAsync` 并返 `false` |
| 同上但 `callee ∉ 允许集` | S17 / S9 / S10 | 全部 `chain.proceed()`，维持系统原判 |
| `callee = GMS` + `action ∈ CN_DEFER_BROADCAST` | S2 | `isAllowBroadcast` 返 `true`，防止 GMS 内部重连广播被延迟 |
| `uid` 处于收到 c2dm 后的 10s 窗口且 ROM 判 `isJobRestrict=true` | S10 | 改答 `false`，避免依赖 WorkManager 的 FCM 客户端推送后 Job 被冻结门拦下 |
| `uid = GMS` 进入 `isRestrictNet` / `udpPackageRestrict(allow=true)` | S7 / S19 | 返 `false` / 跳过，防止 GMS 被断网或加 UDP 过滤 |
| `uid = GMS` 进入 Alarm 投递 / 对齐 / 延迟 / SSRU 判定 | S21 | 投递与 SSRU 改答 `true`，`alignAlarmLocked` / `adjustAlarmLocked` 入口返 `false` |
| `isForceStopEnable` ROM 判 `true` + 白名单 + FCM 客户端 + `policy ≠ 13` | S20 | 改答 `false`（降级为普通杀进程，不置 `STOPPED`） |

---

## 3. 现役策略门覆盖

| 机制 | ROM 实门 | 现役介入 |
| --- | --- | --- |
| **FCM 广播投递** | `checkApplicationAutoStart` + `isRestrictReceiver` + AMS stopped 标志 | S9 / S10 / S17（及 S2 GMS 延迟广播） |
| **冻结与网络** | `isRestrictNet`、`udpPackageRestrict`、`mNoNetworkBlackUids`、`updateGmsNetStatus`、`triggerGMSLimitAction`、`isNoRestrictApp`、`isAllowFreeze` | S4 / S5 / S7 / S8 / S12 / S13 / S14 / S15 / S19 |
| **App Standby / 省电策略** | PowerKeeper `AppStandbyController#setUidState`、userTable `bgControl`、`MILLET_NO_RESTRICT_APP` | P12 / P14 / P16 / P17（OS3 另含 P1 / P3 / P5 / P6 / P7） |
| **Partial WakeLock** | `GreezeManagerService#isAllowWakeUpList`、`PowerManagerServiceImpl#isWakelockDisabledByPolicy` / `setUidPartialWakeLockDisabledState` | S30 / S32（仅 GMS） |
| **JobScheduler / WorkManager** | `GreezeManagerService#isJobRestrict` | S10（仅 c2dm 后 10s 窗口） |
| **AlarmManager** | `AlarmManagerServiceStubImpl`（国行 `ADJUST_WHITE_LIST` 不含 GMS） | S21（仅 GMS / GSF） |
| **防误强停** | `ProcessManagerService#isForceStopEnable` | S20（白名单 + FCM 客户端 + `policy ≠ 13`） |
| **睡眠保网 / 弱 WiFi** | `PhoneSleepModeController` / `PadSleepModeController`、`AmlMiuiThirdPartScorer` | S16 / P19 / P20 / S22（按开关启用） |

---

## 4. 现役 Hook 清单

> `scripts/check_hook_targets.py` 直接解析 §4.1 与 §4.2 表格（`#`、目标版本、方法/字段签名、Hook 类型列）用于 OTA 回归核查；修改现役目标后需同步运行 `python3 scripts/check_hook_targets.py --write` 更新基线。

### 4.1 system_server 现役修改点

| # | 目标版本 | 类 | 方法/字段签名 | Hook 类型 | 修改逻辑与目的 | 失败表现与兼容备注 |
| --- | --- | --- | --- | --- | --- | --- |
| S1 | OS3/OS4 | `AllowlistGate` / `RemotePrefsObserver`（模块自身） | remote prefs `config`（`OnSharedPreferenceChangeListener`）+ `ACTION_PACKAGE_ADDED/REPLACED` | 监听器/配置 | 启动读白名单并挂原生监听器实时重载双进程快照；包安装/替换触发自动勾选扫描 | 监听器挂载失败 WARN 并自动退回过期轮询兜底 |
| S2 | OS3/OS4 | `com.miui.server.greeze.GreezeManagerService` | `isAllowBroadcast(int, String, int, String, String)` | 替换返回值 | `callee` 为 GMS 且 `action ∈ CN_DEFER_BROADCAST` → `true`；其余 `proceed` | 缺失 ERROR；arg 序：`callerUid, callerPkg, calleeUid, calleePkg, action` |
| S4 | OS3/OS4 | `GreezeManagerService` | `triggerGMSLimitAction()` | 跳过方法体 | 直接返回 `null`，阻断息屏延迟消息（`what=10`）将 GMS 移出 Aurogon 白名单并触发快冻 | 缺失 INFO；✅ OS3/OS4 签名一致，由 `GreezeManagerService$12$1#run()` 在息屏触发 |
| S5 | OS4 | `GreezeManagerService` | `updateGmsNetStatus(boolean)` | 改写参数 | 参数强制 `false`，关闭框架侧 GMS 网络限额 | 缺失跨代 DEBUG（✅ OS3 dump 实证无此方法） |
| S7 | OS3/OS4 | `com.miui.server.greeze.DomesticPolicyManager` | `isRestrictNet(int)` | 替换返回值 | GMS uid → `false` | 缺失 INFO；极性 `true=限制`（`!mMessageApp.contains`），唯一调用点 `freezeUids` |
| S8 | OS3/OS4 | `com.miui.server.greeze.power.ListAppsManager` | 构造器；字段 `mUseDataWhiteList` / `USE_DATA_WHITE_LIST` | 构造后置/集合修改 | 构造后将 GMS 加入 use-data 白名单，获得 `preCheckSystemApp` 的 `whiteapp` 豁免 | 字段缺失 ERROR |
| S9 | OS3/OS4 | `BroadcastQueueModernStubImpl` | `checkApplicationAutoStart(BroadcastQueue, BroadcastRecord, ResolveInfo)` | 替换返回值 | `caller=GMS`（支持 `callingUid` 兜底）+ c2dm + 目标允许（支持 `activityInfo` 兜底）→ 入口返 `true` | 异常 ERROR + `proceed`；仅放行 GMS→c2dm |
| S10 | OS3/OS4 | `GreezeManagerService` | `isRestrictReceiver(Intent, int, String, int, String)`、`isUidFrozen(int)`、`thawUidAsync(int, int, String)`、`tryDelayFreeze(int, long, boolean)`、`isJobRestrict(int)` | 替换返回值 + 显式调用 | c2dm 命中：记 10s 唤醒窗，先 `tryDelayFreeze(uid, 10000L, true)`，仅 `isUidFrozen` 为 true 时 `thawUidAsync`，再返 `false`；`isJobRestrict` 仅在 ROM 判 true 且 uid 处于 10s 窗内改答 `false` | 缺失 INFO/ERROR；`tryDelayFreeze` 内部取 `max` 不截断更长宽限 |
| S12 | OS4 | `AurogonImmobulusMode` | `isNoRestrictApp(String)`、`isNoRestrictFreezeable(String, int)`、`triggerQuickFreeze(int, int)` | 替换返回值 | GMS → `true` / `false` / skip，作为冻结主链安全网 | 缺失 INFO 或跨代 DEBUG；`isNoRestrictFreezeable` 为 OS4 新增 |
| S13 | OS3/OS4 | `PolicyMaker` | `isAllowFreeze(int)` | 替换返回值 | GMS uid → `0`（`CANNOT_FREEZE`） | 缺失 INFO；返回类型为 `int` |
| S14 | OS3/OS4 | `ProcessPolicy` | `getWhiteList(int)` | 方法后置/返回值 | `flags` bit0 命中且结果缺 GMS 时追加 GMS | 异常 ERROR；OS4 静态种子已含 GMS，保留作 OS3 兜底；已配 `deoptimize` |
| S15 | OS3/OS4 | `AwareResourceControl` | 构造器；字段 `mNoNetworkBlackUids` | 构造后置/集合修改 | 构造后按包名从 `List<String>` 移除 GMS，防止列入无网黑名单 | 字段异常 ERROR；不匹配打 INFO |
| S16 | OS3/OS4 | `MiuiNetworkPolicyManagerService` | `setSleepModeWhitelistUidRules()`、`enableSleepModeChain(boolean)`；字段 `mSleepModeWhitelistUids` | 方法前/后置 + sentinel | 旧代睡眠链注入 GMS 白名单；仅当本次开机观测到 `enableSleepModeChain(true)` 且 GMS 未入白名单时，退出才触发 P4 重连 | 缺失跨代 DEBUG；OS4/V816 睡眠断网在 PowerKeeper，本链作哨兵与 OS3 保护 |
| S17 | OS3/OS4 | `ActivityManagerService` | `broadcastIntentWithFeature`（多签名）/ `broadcastIntent` | 方法后置/字段修改 | GMS + c2dm + 目标允许：仅补 `FLAG_INCLUDE_STOPPED_PACKAGES` | 缺失 ERROR |
| S19 | OS4 | `GreezeManagerService` | `udpPackageRestrict(int, boolean)` | 替换返回值 | GMS uid 且 `allow=true` → 跳过（`null`），防止冻结路径挂载 UDP 过滤 | 缺失跨代 DEBUG（OS4 预期存在）；仅跳过 `true` 避免卡死解除路径 |
| S20 | OS3/OS4 | `ProcessManagerService` | `isForceStopEnable(ProcessRecord, int)` | 方法后置/替换 | ROM 判 `true` + 白名单 + FCM 客户端 + `policy ≠ 13` → `false`（降级为普通杀） | 异常 ERROR；已配 `deoptimize` |
| S21 | OS3/OS4 | `AlarmManagerServiceStubImpl` / `AlarmManagerServiceStub` | `checkAlarmIsAllowedSend(Context, Alarm)`、`alignAlarmLocked(Alarm)`、`adjustAlarmLocked(Alarm)`、`isExemptFromSsru(Alarm)` | 方法前/后置替换 | GMS/GSF uid：投递与 SSRU 判 `false` 时改答 `true`；`align` 入口返 `false`；`adjust` 清零 `POWER_PENDING_POLICY_INDEX`（`setPolicyElapsed`）并透传真实变更结果以触发重调度，同时 `deoptimize` 私有调用者 `proxyAlarm`/`-$$Nest$madjustAlarmLocked` | 缺失 INFO / 跨代 DEBUG；✅ OS3/OS4 签名一致，国行 `ADJUST_WHITE_LIST` 不含 GMS；`setPolicyElapsed` 不可用时回退返 `false` |
| S22 | OS4 | `AmlMiuiThirdPartScorer` | `notifyScoreAndIsUsable()`；字段 `mLegacyIntScore` | 方法前后置/字段 | 弱 WiFi 开关开且 `50 > score ≥ floor`：临时置 `51`，调用后还原 | 解析失败/方法缺失跨代 DEBUG（OS4 预期存在）；位于 `miui-wifi-service.jar`，异步重试解析 |
| S30 | OS3/OS4 | `GreezeManagerService` | `isAllowWakeUpList(int)` | 替换返回值 | GMS uid → `true`，防止缓存/冻结态 partial wakelock 被禁 | 缺失 INFO；每次 app partial wakelock 均会查询 |
| S32 | OS3/OS4 | `com.android.server.power.PowerManagerServiceImpl` | `isWakelockDisabledByPolicy(WakeLock)`、`setUidPartialWakeLockDisabledState(int, String, boolean)`、`setUidPartialWakeLockDisabledState(int, String, boolean, String)` | 方法后置/前置替换 | `isWakelockDisabledByPolicy` 先 `proceed()`，仅 ROM 判 `true` 且 `PARTIAL_WAKE_LOCK` 全部 `getRealOwners` 均为 GMS 时改答 `false`；`setUidPartialWakeLockDisabledState` 仅忽略 GMS 的 `disabled=true` 请求 | 缺失 INFO；OS4 `PowerKeeperPolicy#isWakelockDisabledByPolicy` 仅由前者调用故不重复挂钩 |

### 4.2 PowerKeeper 现役修改点

| # | 目标版本 | 类 | 方法/字段签名 | Hook 类型 | 修改逻辑与目的 | 失败表现与兼容备注 |
| --- | --- | --- | --- | --- | --- | --- |
| P1 | OS3 | `com.miui.powerkeeper.utils.NetdExecutor` | `initGmsChain(String, int, String)` | 改写参数 | 第 3 参数改为 `"ACCEPT"`，中和 OS3 `gms_wall` REJECT 链 | 跨代 DEBUG |
| P3 | OS3 | `NetdExecutor` | `setGmsChainState(String, boolean)` | 改写参数 | 第 2 参数改为 `false`，关闭 `gms_wall` | 跨代 DEBUG |
| P4 | OS3/OS4 | `NetdExecutor` | `execute(int, String, String, Object[])` | 改写参数/替换返回 | `setuiddnsrule` + GMS uid → 参数改 `allow`；`enablemiuistandby enable` → 跳过 | 缺失 INFO；仅改写可确证为 GMS 的 uid |
| P5 | OS3 | `GmsObserver` | `updateGmsAlarm(boolean)`、`updateGmsNetWork(boolean)`、`updateGoogleReletivesWakelock(boolean)` | 改写参数 | 参数强制 `false`，屏蔽 OS3 本地限额状态机 | 跨代 DEBUG |
| P6 | OS3 | `GmsObserver` | `disableGms()` | 替换返回值 | 返回 `null`，阻止硬禁用 GMS | 跨代 DEBUG |
| P7 | OS3 | `GmsObserver` | `updateGmsEnabled(boolean)`、`updateGmsState(boolean)`、`updateGmsInstalled(boolean)` | 改写参数 | 参数强制 `false` | 跨代 DEBUG |
| P9 | OS3/OS4 | `GmsObserver` | `onGoogleReachabilityChanged(boolean)` | 改写参数 | 参数强制 `true`，保持可达状态 | 缺失 INFO；OS3 上为可达性唯一入口，OS4 上与 S5 幂等 |
| P12 | OS3/OS4 | `AppStandbyController` | `setUidState(int, boolean)` | 改写参数 | GMS uid 且参数非 `true` 时改为 `true` | 缺失 INFO；不预置 `mUidState` 缓存以免短路恢复路径 |
| P14 | OS3/OS4 | `UserConfigureHelper` | `getNoRestrictApps(Context)` | 方法后置/返回值 | 查询结果缺 GMS 时注入 GMS（只改内存投影，不在查询路径写 provider） | 缺失 INFO |
| P16 | OS3/OS4 | `ActiveStateController` | `dealNoRestrictApp()` | 方法后置 | 调用后执行 `ensureGmsInMilletSetting` 与 userTable `bgControl` 修复 | 缺失 INFO；写失败 WARN；仅在缺项时写 |
| P17 | OS3/OS4 | `PowerKeeperAppConfigure` | `fillScenarioContent`（7 参 OS3 / 8 参 OS4）；字段 `pkg`、`scenario` | 方法后置/字段 | GMS 场景 `0 → 8`（无限制），对齐 UI 与 DeviceIdle 策略 | 缺失跨代 DEBUG；按参数个数匹配 |
| P18 | OS3/OS4 | `CommonAdapter` | `addPowerSaveWhitelistApps`（2 参） | 改写参数 | `wechat_doze_keepout` 开时从 `String[]` 移除微信，阻止系统写回未优化名单 | 缺失 INFO；默认关，不清理已存条目 |
| P19 | OS3/OS4 | `WifiManager` | `setWifiEnabled(boolean)` | 替换返回值 | 睡眠进入 + `sleep_keepalive` 开 + 栈含 `PhoneSleepModeController` / `PadSleepModeController#applySleepConfig` → 返回 `true` | 缺失 INFO；P19/P20 任一目标缺失则整组不装（WARN） |
| P20 | OS3/OS4 | `CommonAdapter` | `setDataEnabled(TelephonyManager, boolean)` | 替换返回值 | 同 P19 条件（读 `sleep_keepalive_data`）→ 返回 `null` | 缺失 INFO；与 P19 成对装载 |
| P22 | OS3/OS4 | `GmsSupport` | `recoverGmsConnection(Context)` | 非 hook | 向 GMS/GSF 发送 GCM/GTALK/MCS 重连与心跳广播并 query Chimera（outbound IPC） | 发送失败 WARN；仅在睡眠退出或补写名单时触发 |

### 4.3 实验开关与只读探针

**配置开关**（均位于 [Prefs.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/Prefs.kt)，默认全关；子开关在 hook 读点与主开关做逻辑 AND）：

| 配置键 | 默认 | 落点 | 说明 |
| --- | --- | --- | --- |
| `debug_log` | 关 | `HookLog` | 放开 INFO/DEBUG 日志输出 |
| `sleep_keepalive` / `sleep_keepalive_data` | 关 | P19 / P20 | 睡眠进入时不关 WiFi / 移动数据 |
| `wechat_doze_keepout` | 关 | P18 | 阻止系统将微信写回 AOSP 未优化名单（需先手动设优化） |
| `wifi_weak_signal_switch_relaxed` / `wifi_weak_signal_floor` | 关 / 45 | S22 | 评分处于 `[floor, 50)` 时临时 clamp 至 `51`（可选 30–50 连续整数） |
| `auto_check_new_apps` | 关 | `AllowlistGate` | 按 `allowlist ∪ (scan − baseline)` 自动放行新装 FCM 应用 |

**现役只读探针**（[SystemProbes.kt](HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/SystemProbes.kt)，启动时采样一次并合并为 `probe: ...`）：
- **R3** `AurogonImmobulusMode.mMessageApp`：检查 GMS 是否在消息豁免表（不在则冻结期 `isRestrictNet` 会为 true）。
- **R4** `ConnectivityManager#updateSleepModeUidRule` / `enableSleepModeChain`：检查旧代睡眠链反射入口存在性。
- **R5** `FilterEnablePolicy#isSupportPacketFilter`：检查 UDP 包过滤能力。
- **R8** `AppOpsManager` `10008`：启动期只读统计白名单应用自启动行为 op 状态。

### 4.4 持久化写点

全仓写入面共 **3 处**：

| 写点 | 目标 | 写入内容与触发 | 卸载回滚 |
| --- | --- | --- | --- |
| `ensureGmsInMilletSetting` | `Settings.System.MILLET_NO_RESTRICT_APP` | 缺项或 P16 后追加 GMS（写前复读、写后校验，确认修复后才触发 P4 恢复） | 手动编辑或清空该 Settings 键 |
| `ensureGmsUserTableBgControl` | `content://com.miui.powerkeeper.configure/userTable` | GMS 行 `bgControl=noRestrict`（支持多用户）；首次/P17/P16 触发 | 在省电策略中重新调整或重置 |
| 微信 doze keepout（间接） | AOSP `deviceidle` 白名单 | 仅从 ROM 写入参数中剔除微信，落盘者为 ROM | 系统电池优化页手动调整 |

---

## 5. 诊断、日志与 GcmService 取证

### 5.1 日志门控与一次性哨兵

- **日志门**：tag 固定为 `HyperGreeze`。`WARN` / `ERROR` 始终输出；`INFO` / `DEBUG` 仅在开启 `debug_log` 后输出。日志为空不等于未生效。
- **安装摘要（INFO）**：
  ```text
  HyperGreeze active in system_server: <N> hook(s) installed, <M> target(s) absent on this ROM, <K> cross-generation (expected)
  HyperGreeze active in com.miui.powerkeeper: <N> hook(s) installed, <M> target(s) absent on this ROM, <K> cross-generation (expected)
  ```
  若某安装组抛出异常，摘要末尾追加 `, <G> group(s) failed`；运行期 Hook 判定异常按失败点 60s 限频，首次保留完整堆栈，限频窗口内仅累计抑制次数。
- **一次性哨兵**（每进程一次；无声即该分支在本次启动未被走到）：
  - `isRestrictReceiver: c2dm allowed for callee=… (…, matchedBy=…, s17Flag=…)`（S10 放行真实推送；`s17Flag` 是同一 `Intent` 上 `FLAG_INCLUDE_STOPPED_PACKAGES` 的瞬时值）
  - `checkApplicationAutoStart: c2dm allowed …`（S9 冷启动放行）
  - `no-restrict chain: isNoRestrictApp(GMS) answered true` / `Removed GMS from NoNetworkBlackUids`（S12 / S15 承重）
  - `sleep-mode sentinel: legacy path FIRED`（S16 旧代睡眠链被走到；OS4 上应静默）

### 5.2 诊断命令与排障速查

首选直接从模块 **「记录」页 → 导出诊断文本**（含钩子装载摘要与 FCM 状态/事件）。需要深度取证时：

```bash
# 1. 安装与异常过滤（需先开 debug_log，或直接看框架管理器导出的 modules_*.log）
adb logcat -v time -s HyperGreeze | grep -E "HyperGreeze active|Failed to|target\\(s\\) absent|cross-generation"

# 2. 系统策略核查
adb shell dumpsys greezer                          # mCurrentCNPolicy / mGmsLimitEnabled / 冻结列表
adb shell dumpsys alarm                            # 按 statsTag 查 GCM_CONN_ALARM / GCM_HB_ALARM
adb shell dumpsys activity service com.google.android.gms/.gcm.GcmService > gcm.txt
adb shell settings get system MILLET_NO_RESTRICT_APP
```

**常见误判与二分原则**：
- 手工 `adb am broadcast -a com.google.android.c2dm.intent.RECEIVE` 不能替代真实推送：caller 是 shell 而非 GMS，不会命中 S9/S10 的 caller 判定。
- 热重载后无 `HyperGreeze active` 行属正常（见 §1.1）。
- `cross-generation` 缺失属正常：OS4 上 OS3-only 钩（P1/P3/P5/P6/P7）缺失不计入本代 absent。
- 二分排障顺序：关所有实验开关 → 禁用模块 → 在 `Hooker.kt` 注释单个 `Group` 重装验证。崩溃/卡死时优先在框架管理器禁用模块并抓取 `adb logcat -b all -v threadtime -d` 与 `dumpsys dropbox`。

### 5.3 GcmService Dump 判读指南

基于 GMS 26.50.31 字节码（全表见本地参考文档 `FCM_DIAGNOSTICS_FORMATS.md`）：

1. **`Close err:N` 分级**：
   | code | 官方名（`Ljxoc;->a(I)`，26.50.31） | 共现特征 | 实测重连空窗 | 归因 |
   | --- | --- | --- | --- | --- |
   | `27` | `ERR_CLOSE_BY_NEW_CONNECTION` | `Active network switched` + `Starting parallel McsConnection` | 0.4 – 1.7 s（均 0.88 s） | 默认网络切换，并行建连优雅替换 |
   | `20` / `25` | `ERR_IO_FIN` / `ERR_CONNECTION_REFUSED_REMOTELY` | **成对出现且 `time:S` 相同**，伴 `Active network went away` | 0.9 – 22 s（均 7 – 9 s） | 旧网络失效（同一事件的读/写两侧，勿重复计数） |
   | `6` | `ERR_HEARTBEAT_ACK_TIMEOUT` | `Heartbeat alarm delay: N ms` | 视退避而定 | 心跳超时 |
   | `1` | `ERR_NET_DOWN` | `net=-1` | 无网 | 蜂窝与 WiFi 同时不可用 |

2. **用 `netId` 区分链路真断与默认网切换**：`GcmNetwork{<netId> <Type>(<typeId>)[ DISCONNECTED]...}` 中 `netId` 单次开机单调递增。WiFi 回来仍为同一 `netId` 说明链路未断、仅默认路由被切走；`netId` 换号说明网络对象销毁重建（真断）。
3. **四条掉网排除判据**：① `available:` 中 Cell 全程存在 ⇒ 排除睡眠整机断网；② Doze 进出次数与断线不成对 ⇒ 排除 Doze；③ 每次存活时长大幅抖动 ⇒ 排除固定定时器，指向外部链路/VPN；④ 查息屏切流量先比对 Doze 区间与 `settings get global wifi_sleep_policy`（`2` = 息屏保持），再按贡献排查 **VPN 上下线 > WiFi 链路抖动 > MIUI WiFi 评分切换**。
4. **两个易错读法**：
   - `Received <pkg> <msgid>` 仅代表 GMS 收到下行 stanza，不代表应用收到；`Failed to broadcast to stopped app` 为 Android 原生行为。
   - `HB interval sent` 按传输类型映射（WiFi/VPN `230000` ≈ 3.8 min，Cell `1680000` = 28 min），属正常映射。

---

## 6. OTA 适配与新增 Hook 规范

1. **拉取运行中框架**：`framework.jar`、`services.jar`、`miui-services.jar`、`miui-framework.jar`、`miui-wifi-service.jar`、`PowerKeeper.apk`，用 [DexSQL](https://github.com/LSPosed/dexsql-release/) 跨 jar 核实类、签名、返回类型与极性（勿只信 `versionName`）。
2. **禁止硬编码混淆名**：应锚定稳定入口（如 `AppStandbyController#setUidState`）。
3. **强制校验**：修改现役钩点后更新 §4.1/§4.2，运行：
   ```bash
   python3 scripts/check_docs.py
   python3 scripts/check_hook_targets.py --dex rom-dump --gen os4   # 必要时加 --write 更新基线
   ```
4. **新增 Hook 清单**：写清修改前/后与 fail-open 路径 → 走 `hookE` + `deoptimize` → 区分 `logSkip` / `logSkipOtherGeneration` → 补一次性命中哨兵 → 覆盖 OS3/OS4、空白名单、开关全关回归。
