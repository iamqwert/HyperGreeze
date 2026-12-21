### 任务目标：深化 HyperGreeze 的 Material 3 Expressive（M3E）落地

**前置红线（实施前必读）**

- 先阅读根目录 `AGENTS.md` 与 `theme/ComposeTokens.kt` 顶部 UI 红线，所有改动仅作用于 `UiStyle.Material` 分支，**严禁影响 `UiStyle.Miuix` 外观与交互**。

- `LocalIsExpressive.current == false`（Spec 2021）时必须平滑回退到标准 Material You 表现（圆角、字阶、动效、形状均不越界）。

- **禁止**破坏 `.clip(shape)` 在 `.clickable` 之前的顺序；**禁止**手改 `mcu/` 下的核心色彩算法逻辑（如 `Scheme.kt` 尚未暴露 Fixed 角色，仅做只读属性透出且必须保持 `McuColorTest` 全绿）。

- 依赖基线保持现有 `compose = 1.14.0-alpha02`、`material3 = 1.6.0-alpha02`，如引入 `androidx.graphics:graphics-shapes` 先确认是否已由 `material3` 传递依赖提供，避免冗余声明。

### P0：规范纠偏与底层色彩补齐（改动小、风险低）

1. **修正 `StatusHero` 颜色过渡的动效槽位**

   - **文件**：`HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ui/ModuleStatusScreen.kt`（约 L352–L369）

   - **改动**：将 `container` 和 `badgeContainer` 两个 `animateColorAsState` 的 `animationSpec` 从 `motion.defaultSpatialSpec()` 改为 `motion.defaultEffectsSpec()`（颜色/透明度属于 Effects 通道，避免 Spatial 弹簧的过冲特性）。

   - **验收**：状态切换时颜色过渡无过冲闪烁，且仍随 `MotionScheme.expressive()` / `standard()` 联动。

2. **补齐 `ColorScheme` 的 Fixed 色彩角色映射**

   - **文件**：`HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/theme/ComposeTheme.kt`（`AppPalette.toComposeColorScheme()`）、`theme/AppPalette.kt`、必要时检查 `mcu/Scheme.kt`

   - **改动**：检查 `Scheme.kt` 是否已提供 `primaryFixed` / `primaryFixedDim` / `onPrimaryFixed` / `onPrimaryFixedVariant`（及 secondary / tertiary 同族角色）；若已提供，在 `toComposeColorScheme()` 的 `darkColorScheme(...)` 与 `lightColorScheme(...)` 中显式映射，避免组件读取 Fixed token 时回退到 Compose 默认紫色。

   - **验收**：`./gradlew :HyperGreeze:testDebugUnitTest` 中 `McuColorTest` 通过；浅/深色下 Fixed 角色与当前种子色一致。

### P1：排版表现力升级（收益最高）

3. **扩大 `Emphasized` 字阶在关键视觉锚点的覆盖**

   - **文件**：

     - `HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ui/Sliders.kt`（`MaterialSliderCard` 右侧当前数值文本：`bodyMedium` → Expressive 下用 `labelLargeEmphasized` 或 `titleSmallEmphasized`）

     - `HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ui/SettingsCards.kt` / `ui/ThemeSettingsScreen.kt` / `ui/ModuleStatusScreen.kt` / `records/RecordsScreen.kt`（高优先级卡片标题、关键状态数值、重要按钮文案）

   - **改动**：封装一个轻量 helper（放 `theme/ComposeTokens.kt`，避免各处重复 `if (LocalIsExpressive.current)`），按语义在 Expressive 模式下映射到 `HyperGreezeTypography` 已定义好的 `*Emphasized` 槽位；常规正文与次级说明文字保持非 Emphasized 以维持层级对比。

   - **验收**：Spec 2025/2026 与 Spec 2021 切换时，标题/数值/选中标签有清晰但克制的字重层级差异，无换行溢出。

4. **评估并引入可变字体轴（可选，需先确认 APK 体积预算）**

   - **文件**：`HyperGreeze/src/main/res/font/`（新增精简可变字体，如仅含拉丁与数字子集的 `Roboto Flex` 或系统可变字体回退方案）、`theme/ComposeTokens.kt`

   - **改动**：在 `HyperGreezeTypography` 的 `*Emphasized` 槽位通过 `FontVariation.Settings` 配置 `wght` / `ROND` / `GRAD` / `opsz` 轴（中文继续走系统默认字体回退，避免引入数 MB 的全量 CJK 字体导致 APK 膨胀）。

   - **验收**：Release APK 增量控制在可控范围（建议 `< 300 KB`），数字与英文标题在 Expressive 下呈现更鲜明的圆润/强调气质。

### P2：动态形状与多边形形变

5. **`StatusHero` 徽章升级为 `Morph` 平滑多边形形变**

   - **文件**：`HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ui/ModuleStatusScreen.kt`（约 L375–L435）

   - **改动**：将当前 `Cookie9Sided` ↔ `Cookie6Sided` 的硬切换改为使用 `androidx.graphics.shapes.Morph(start = MaterialShapes.Cookie6Sided, end = MaterialShapes.Cookie9Sided)`，用 `animateFloatAsState(targetValue = if (active) 1f else 0f, animationSpec = motion.defaultSpatialSpec())` 驱动形变进度，并通过自定义 `Shape`（将 `Morph.toPath(progress)` 缩放平移至 `Size`）绘制。Spec 2021（`!expressive`）保持 `CircleShape`。

   - **验收**：激活/未激活切换时，徽章轮廓以弹簧物理平滑形变，无裁切错位。

6. **分组列表项增加按压态圆角微形变**

   - **文件**：`HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ui/ScreenChrome.kt`（`connectedGroupShape`）及 `ui/SettingsCards.kt`

   - **改动**：

     - 方案 A（推荐，最稳妥兼容现有 `SettingsGroup`）：为 `connectedGroupShape` 增加可选 `pressed: Boolean = false` 参数（由调用方传入 `MutableInteractionSource.collectIsPressedAsState()`），在 `LocalIsExpressive.current && pressed` 时将四个圆角向中间态（如 `12.dp`）做 `fastSpatialSpec` 形变；松手后弹回 `groupOuter`/`groupInner`。

     - 方案 B（备选）：若 Material 1.6 的 `SegmentedListItem` API 签名与现有两行/图标/开关槽位完全契合，可在纯 Material 分支替换常规设置项。优先以方案 A 为主，避免双风格布局高度漂移。

   - **验收**：长按或点按设置行时圆角有细腻的弹性形变反馈，水波纹严格裁切在形变后的轮廓内。

### P3：代表性 M3E 交互组件补位

7. **应用列表多选模式引入底部 `HorizontalFloatingToolbar`**

   - **文件**：`HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ui/MainScreen.kt`、`ui/MainTopBar.kt`、`ui/AppListPane.kt`

   - **改动**：在 `UiStyle.Material` 模式下，当 `multiSelect == true` 时，保留顶部栏的退出与「已选择 N 项」计数，将高频批量操作（全选/反选、批量启用/禁用等）迁移至底部悬浮的 `HorizontalFloatingToolbar`（配合 `AnimatedVisibility` + `defaultSpatialSpec` 从底部弹入，并与 `LocalFloatingBarClearance` / `navigationBars` inset 对齐）。

   - **验收**：单手可触达批量操作；退出多选时工具栏以弹簧动画收起，不遮挡列表最后一项。

8. **下拉菜单升级为 M3E 分组菜单（视 1.6-alpha02 可用 API 而定）**

   - **文件**：`HyperGreeze/src/main/java/io/github/iamqwert/hypergreeze/ui/MainTopMenus.kt`、`ui/SettingsCards.kt`（下拉选择行）

   - **改动**：检查当前 `material3:1.6.0-alpha02` 中 `DropdownMenuPopup` / `DropdownMenuGroup` / `MenuDefaults.groupShape` 的可用性；若 API 就绪，将 Material 分支的 `DropdownMenu` 迁移为分组式弹出菜单，选中项保留 `ComposeTokens.kt` 红线要求的 `primaryContainer` 容器色（不采用默认粉色 token）。

   - **验收**：菜单弹出层背景保持 `LocalAppSurfaces.current.popup`（与页面同阶无边框），选中态对比度达标。

### 编译与验证要求

1. 单元测试通过：`./gradlew :HyperGreeze:testDebugUnitTest`

2. 构建通过：`./gradlew :HyperGreeze:assembleDebug`（如做发布前核对，使用 `./gradlew --no-daemon -PallowDebugSignedRelease :HyperGreeze:assembleRelease`）

3. 人工/真机核对矩阵：

   - `Material (Spec 2025)`、`Material (Spec 2026 / CMF)`、`Material (Spec 2021)`、`Miuix` 四种外观下切换无崩溃、无布局跳动；

   - 浅色 / 深色模式下所有新增或改动组件的文字对比度无退化；

   - `AppListPane` 多选浮栏、`StatusHero` 形变、设置行按压圆角在 600dp 以下手机竖屏与 600dp+ 宽屏（`WideNavigationRail`）下均无遮挡。

4. 建议按 **P0 → P1 → P2 → P3** 分笔提交，方便逐项回滚与审阅。
