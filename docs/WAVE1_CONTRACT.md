# Wave 1 契约（数据管道：A1 睡眠自动填充 / X2 数据源中心 / X1 隐私叙事）

> 依赖 Wave 0 已落地：SleepSession.source/externalId/importedAt、AppSettings.healthDataConsent/featureFlags、HealthDataProvider 适配器接口 + Noop 降级、备份 v5。
> 红线：R1 默认不联网 / R2 数据存本机 / R9 双端对齐 / R12 可降级。健康数据导入仍**只落本机，不外传**。

## 1. A1 睡眠自动填充（核心）

### 1.1 真实健康框架适配器（替换 Noop 为真实实现，Noop 仍作降级兜底）
- **iOS**：`HealthKitSleepProvider: HealthDataProviding`，用 `HKHealthStore` + `HKSampleQuery` 读 `HKCategoryType.sleepAnalysis`。
  - 映射：`.asleepUnspecified/.asleepCore/.asleepDeep/.asleepREM` 视为睡着；`.inBed` 用于区间但不单独计睡眠。一段连续睡眠合并为一个 `ImportedSleepSample`（externalId 用 HK sample 的 `UUID().uuidString`，或起止时间+source 的稳定哈希）。
  - Info.plist 需 `NSHealthShareUsageDescription`（在 project.yml 注入 INFOPLIST_KEY 或 build settings）。仅请求**读**权限，绝不请求写。
- **Android**：`HealthConnectSleepProvider: HealthDataProvider`，用 `HealthConnectClient.readRecords(SleepSessionRecord)`。
  - 依赖：`androidx.health.connect:connect-client`（加进 version catalog + app build.gradle）。
  - 权限：`READ_SLEEP`，AndroidManifest 声明 + 运行时 `PermissionController` 请求。
  - `isAvailable()` 检测 Health Connect SDK 可用性（`HealthConnectClient.getSdkStatus`），未装/不可用 → 降级。

### 1.2 去重与归日（AD3，共享规格，双端逐字段对齐）
- 去重键：`externalId`。导入前查本机是否已有相同 externalId 的 SleepSession，有则按「更新而非新增」（幂等增量同步）。
- 与手录重叠：导入片段时间区间与已有 `source=manual` 的 SleepSession 重叠时——**手录优先，导入的不覆盖**，标记并跳过（不静默删手录）。重叠定义：`[start,end)` 有交集。
- 归日：复用现有 `SleepSessionAggregator.attributionDate`（跨午夜归醒来日，午夜整点归前一天）。导入的 session 落库后由现有聚合逻辑自然归日，**不另写归日**。
- `source = healthImport`、`importedAt = now`、`sleepType` 默认「夜间睡眠」（白天小睡若 HK 能区分则映射，否则默认夜间）。`sleepQuality/wakeEnergy/wakeMood` 用中性默认值（5），因为健康库无主观分。
- 一个收敛入口：`SleepImportService`（iOS enum 静态 / Android @Singleton），输入 provider 读到的 samples + 现有 sessions，输出「新增/更新/跳过」决策列表。**纯逻辑可单测**（provider 注入，测试用 fake）。

### 1.3 同意流（合规 §6.2）
1. 功能默认关（`healthDataConsent.sleep = false`）。
2. 用户在数据源中心开启 → 先看一屏说明（读什么/存哪/不外传/可随时关）。
3. 触发系统权限弹窗（provider.requestAuthorization）。
4. 导入数据标 source=healthImport，可单独清除。
5. 任意环节失败/拒绝 → 优雅降级，纯手录不受影响，入口给一句话引导（R12）。

### 1.4 测试（R11）
去重（同 externalId 幂等）、手录重叠跳过、归日（复用现有用例）、阶段映射、降级（provider 不可用/未授权返回空不崩）。provider 用 fake 注入。

## 2. X2 数据源与权限中心（双端一个面板）

新建设置子页「数据来源」：
- 列出睡眠数据：手动 N 条 / 自动导入 M 条占比。
- 健康数据接入开关（绑定 `healthDataConsent.sleep`）+ 系统权限状态展示。
- 「立即同步」按钮（手动触发一次导入）。
- 「删除所有导入数据」按钮：删 `source=healthImport` 的 SleepSession（不碰手录），二次确认。
- 文案守医疗/隐私边界，明示「数据只存本机」。
放置：iOS `Views/Settings/DataSourceView.swift` + ViewModel；Android `ui/settings/datasource/`。

## 3. X1 隐私叙事重写（文案，双端口径一致）

改 README.md、iOS OnboardingView、Android onboarding、AppConstants.privacyNote 口径：
- 从「绝不读健康数据」→「**数据主权在你**：可选接入、默认关闭、导入数据存本机不外传、随时删除」。
- 保住魂：仍强调不联网、不上传、不统计核心数据流；健康导入是显式可选项。
- 双语口径若涉及留待 Wave 5，本波只改中文主文案，措辞两端逐字一致。

## 4. 门禁（Wave 1 → 2）
- [ ] 睡眠导入双端跑通（真实 provider 编译，fake provider 单测绿）
- [ ] 去重/归日/重叠测试绿，双端逻辑对齐
- [ ] 数据源中心可开关、可同步、可删除导入数据
- [ ] 降级路径验证（未授权/未装不崩）
- [ ] 隐私文案合并，README/Onboarding 口径一致
- [ ] 双端构建+测试全绿，备份仍兼容
