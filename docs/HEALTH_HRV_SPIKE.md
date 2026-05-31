# 健康数据生理指标双端可行性 Spike（WS-4.0 / A2 门禁）

> 状态：**结论已定稿**。本文是 WS-4.1（A2 心率/HRV 导入）的硬门禁产物。
> 关联：MASTER_ROADMAP §5.3 健康集成对照、§11 RK2；WAVE4_CONTRACT WS-4.0 / WS-4.1。
> 红线：R9 双端行为对齐、R2 数据存本机、R12 能力缺失降级、R1 默认不联网。
> 调研对象：iOS HealthKit 与 Android Health Connect 的「心率 / HRV」读取能力。
> 性质：调研 + 决策，**不写功能代码**。

---

## 0. 一句话结论（TL;DR）

**本波只做心率（heartRate），HRV 暂缓。** iOS 的 SDNN 与 Android 的 RMSSD 是两个语义不同、量级不同、无可靠换算的 HRV 指标，强行对齐会直接违 R9；叠加 Android 端 HRV 设备覆盖差，做了也读不到数据。心率（HealthKit `heartRate` ↔ Health Connect `HeartRateRecord`）两端语义一致、单位一致、覆盖广，可安全对齐。按 RK2 缓解方案落地：**WS-4.1 本波只实现心率快照，HRV 字段在数据模型预留但不接读取。**

---

## 1. iOS HealthKit 可用性调研

### 1.1 心率 heartRate
- **类型**：`HKQuantityType(.heartRate)`，单位 `count/min`（bpm）。
- **读取方式**：`HKSampleQuery` / `HKStatisticsQuery` 按时间区间拉取；瞬时心率为离散样本，可取发作时刻 ±N 分钟窗口内的样本做均值/最值。
- **采样粒度**：Apple Watch 静息约每 5 分钟一条，运动/高活动时更密；iPhone 单独无法测心率（需 Watch 或第三方设备写入）。
- **设备覆盖**：Apple Watch 全系覆盖良好；大量第三方健康 App / 蓝牙心率带也写入 HealthKit。**覆盖广，可用性高。**
- **权限**：`HKHealthStore.requestAuthorization(toShare:read:)`，按 quantity type 细粒度授权；用户可只授心率不授其它。

### 1.2 HRV — heartRateVariabilitySDNN
- **类型**：`HKQuantityType(.heartRateVariabilitySDNN)`，单位 `ms`（毫秒）。
- **指标定义**：**SDNN** = Standard Deviation of NN intervals，一段记录窗口内全部正常 RR 间期的标准差，反映**整体**心率变异（含交感+副交感综合）。
- **读取方式**：同 `HKSampleQuery`，每条样本是 Apple 在一次测量窗口内算好的单一 SDNN 值（ms），App 拿到的是结果，不是原始 RR 序列。
- **采样粒度**：**不规则、稀疏**。Apple Watch 在后台、呼吸 App、静息时不定时测，典型一天数条到十几条，无法保证「发作时刻附近一定有样本」。
- **设备覆盖**：仅 Apple Watch，且依赖其内部测量时机，App 无法主动触发一次 SDNN 测量。

---

## 2. Android Health Connect 可用性调研

### 2.1 心率 HeartRateRecord
- **类型**：`HeartRateRecord`，内含 `samples: List<Sample>`，每个 `Sample` 有 `time` 与 `beatsPerMinute`（bpm）。
- **读取方式**：`HealthConnectClient.readRecords(ReadRecordsRequest(HeartRateRecord::class, timeRangeFilter=...))`。
- **采样粒度**：取决于写入端（手表/手环），通常分钟级；语义与 iOS 心率一致（bpm 瞬时值）。
- **设备覆盖**：Wear OS、三星 Galaxy Watch（Samsung Health）、小米/华为等多数主流可穿戴经 Health Connect 写入。**覆盖较广。**
- **权限**：`PermissionController` + `HealthPermission.getReadPermission(HeartRateRecord::class)`，运行时授权。

### 2.2 HRV — HeartRateVariabilityRmssdRecord
- **类型**：`HeartRateVariabilityRmssdRecord`，字段 `heartRateVariabilityMillis: Double`（ms）。
- **指标定义**：**RMSSD** = Root Mean Square of Successive Differences，相邻 RR 间期差值的均方根，反映**短时/逐拍**变异（强偏副交感/迷走张力）。
- **采样粒度**：单值记录，依赖写入端，频率更低且不可控。
- **设备覆盖（关键短板）**：**支持弱**。Health Connect 虽定义了该 record，但**实际写入它的 OEM/可穿戴极少**，大量设备只写心率不写 RMSSD。即便接了读取逻辑，多数 Android 用户读到的是空。
- **权限**：`HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)`。

---

## 3. 核心差异锁定：SDNN ≠ RMSSD（违 R9 风险点）

| 维度 | iOS | Android |
| --- | --- | --- |
| HRV 指标 | **SDNN**（整体变异，标准差） | **RMSSD**（逐拍变异，均方根差） |
| 物理含义 | 整段窗口综合变异（交感+副交感） | 短时副交感/迷走主导 |
| 单位 | ms | ms（单位同名但**语义不同**） |
| 典型量级 | 静息成人常见 ~20–100ms 区间 | 同人常与 SDNN **不同值**，无固定比例 |
| 可换算性 | **无可靠换算公式**：二者只在严格平稳短窗下近似相关，真实佩戴数据下不可互推 | 同左 |
| 设备覆盖 | Apple Watch，稀疏但稳定 | **写入方极少，普遍读不到** |
| 心率（对照） | `heartRate` bpm，广覆盖 | `HeartRateRecord` bpm，广覆盖，**语义/单位一致** |

**结论**：把 SDNN 和 RMSSD 当作同一个「HRV」字段双端展示/备份/对拍，会让两端对同一用户给出**单位相同但语义和量级都不同**的数字——这正是 R9（双端语义对齐）和对拍测试（§9 逐字段一致）无法通过的硬冲突。心率则不存在此问题。

---

## 4. 建议（做 / 不做 / 只做心率）

**采纳：只做心率（heartRate），HRV 暂不做。** 即 RK2 的缓解分支。

理由：
1. **R9 不可调和**：SDNN/RMSSD 无可靠换算，双端无法给出语义一致的 HRV，对拍测试必然失败。
2. **Android 覆盖差**：HRV record 写入方极少，多数用户读不到，A2「拉生理数据佐证强度」对 Android 用户基本落空，双端体验不对等（也违 R9 精神）。
3. **心率零障碍**：bpm 语义/单位双端一致、覆盖广、采样相对密集（更可能命中发作时刻附近），足以支撑 A2 的产品目标——为 `AnxietyEpisode` 附一个客观生理佐证。
4. **守 R12/R2/R1**：心率走已定稿的 `HealthDataProviding`/`HealthDataProvider` 适配器，未授权/无设备数据时返回空、优雅降级；导入数据落本机、不外传、默认关闭开关 `healthDataConsent.heartRate`。

### 4.1 若未来要做 HRV 的双端对齐方案（仅备忘，本波不实施）
满足任一前提再重启 HRV：
- **方案 A（各记各的，不对齐语义）**：模型区分 `hrvMetric`（枚举：`sdnn`/`rmssd`），各端只展示本端指标并在 UI 标注指标名，**对拍测试不比较 HRV 数值，只比较结构**。代价：跨端备份迁移时 HRV 不可互信比较，违背「双端同语义」的初衷，需产品明确接受。
- **方案 B（等 Health Connect 提供 SDNN 或 Apple 提供 RMSSD）**：目前两端都不提供对方指标，短期无解。
- **方案 C（读原始 RR 间期自算统一指标）**：两端均不开放稳定的逐拍 RR 序列，不可行。
> 现阶段三方案都不达标，故 HRV 暂缓结论成立。

---

## 5. WS-4.1（A2 心率/HRV 导入）本波实施说明

**本波实施范围：只做心率快照，HRV 接读取整体跳过；模型为 HRV 预留可选字段但不填充。**

### 5.1 适配器接口扩展（双端对齐，R9）
在已定稿的健康适配器上**新增一个心率读取方法**，签名双端对齐：

- iOS `HealthDataProviding`：
  `func readHeartRateSamples(start: Date, end: Date) async throws -> [ImportedHeartRateSample]`
- Android `HealthDataProvider`：
  `suspend fun readHeartRateSamples(start: Instant, end: Instant): List<ImportedHeartRateSample>`

新增平台无关中间结构 `ImportedHeartRateSample { time, beatsPerMinute, sourceApp? }`，与现有 `ImportedSleepSample` 同风格。Noop 降级实现返回空（守 R12）。**本波不新增 HRV 读取方法。**

### 5.2 数据模型：AnxietyEpisode.physiologySnapshot
- 新增**可选** `physiologySnapshot`（缺省 `nil`/空），仅当用户开启 `healthDataConsent.heartRate` 且发作时刻附近窗口内有心率样本时填充。
- 字段建议：`heartRateBpm: Int?`（窗口内代表值，如均值或最近值）、`sampleCount: Int`、`capturedAt`、`source = healthImport`。
- **HRV 字段处理**：可预留 `hrvMs: Double?` + `hrvMetric: String?`，本波**恒为 nil、不写入、不展示**，仅为未来重启 HRV 时备份格式不再抬版。若团队倾向最小改动，也可本波完全不加 HRV 字段，待方案 A 落地再加——二选一由实施 agent 定，但**默认建议预留 nil 字段**以减少后续备份迁移。
- iOS 用私有 JSON 列承载快照（与现有 `tagsJSON` 同模式，便于 SwiftData 轻量迁移）；Android 在 `AnxietyEpisodeEntity` 加可空列。两端语义逐字段一致。

### 5.3 备份兼容（R10）
- 当前 `backupVersion = 6` / `schemaVersion = 5`。新增 `physiologySnapshot` 需**抬 backupVersion → 7**，旧备份（v1–v6）缺该字段时解码取 `nil`（向后兼容），与现有 v5/v6 兼容测试同一套路。
- 备份 JSON 时间用 ISO8601、UUID 大写，沿用现有约定。

### 5.4 同意流与降级（R1/R2/R12）
- `healthDataConsent.heartRate` 默认关闭；开启走「一屏说明 → 系统权限」同意流（MASTER_ROADMAP §6.2）。
- 未授权 / 无设备数据 / 平台不支持 → `physiologySnapshot` 留空，发作记录正常保存，不崩不空屏。
- 数据源中心（X2）可单独关闭心率源、删除已导入心率快照。

### 5.5 测试随码（R11）
- 心率窗口取值逻辑（发作时刻 ±N 分钟选样、空窗口返回 nil）单测。
- 降级测试：未授权 / Noop provider / 空样本 → 不崩、快照为空。
- 备份 v7 含/不含 `physiologySnapshot` 的序列化 + 向后兼容（读 v6）测试，双端各一套。
- **不写 HRV 相关测试**（本波不实现）。

---

## 6. 给验证 agent 的注意事项
- 本文档**只产出文档，无代码改动**，不影响任何构建。
- WS-4.1 真正落地时（另起任务）需注意：备份抬版 6→7、AnxietyEpisode 新增可选列的双端迁移、`healthDataConsent.heartRate` 默认关闭、Noop 降级返回空。
- **不要**在本波接 HRV 读取（SDNN/RMSSD），否则违 R9 且 Android 大概率读空。
