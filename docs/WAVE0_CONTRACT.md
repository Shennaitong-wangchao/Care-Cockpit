# Wave 0 契约（地基层单一事实源）

> 本文件是 Wave 0 所有实现 agent 的硬契约。双端（iOS SwiftData / Android Room）必须逐字段对齐。
> 违反 MASTER_ROADMAP.md 第 2 节红线的实现一律作废。改契约只改本文件，两端同步。

## 0. 版本号统一抬升

| 常量 | 旧值 | 新值 | 位置 |
| --- | --- | --- | --- |
| `backupVersion` / `BACKUP_VERSION` | 4 | **5** | iOS `Core/AppConstants.swift`、Android `core/AppConstants.kt` |
| `schemaVersion` / `SCHEMA_VERSION` | 3 | **4** | 同上 |

Android Room `@Database(version=...)`：1 → **2**，并提供真实 `Migration(1,2)`（见 §3）。

## 1. 现有模型扩展字段（增量，逐字段对齐）

### 1.1 SleepSession（新增 3 字段，服务 A1 睡眠导入去重）
| 字段 | 类型(iOS / Android) | 默认 | 语义 |
| --- | --- | --- | --- |
| `source` | `SleepSource`(enum) / `String` 存枚举名 | `.manual` / `"manual"` | 来源：`manual` 手录 / `healthImport` 健康导入 |
| `externalId` | `String?` | `nil`/`null` | 健康数据原始唯一 ID，去重键 |
| `importedAt` | `Date?` / `Instant?` | `nil`/`null` | 导入时间，手录为 null |

`SleepSource` 枚举：`manual`、`healthImport`。备份 JSON 用小写字符串。

### 1.2 tags（DailyCheckIn / AnxietyEpisode / MedicationLog 各加一个，服务 B6）
| 字段 | 类型 | 默认 | 存储 |
| --- | --- | --- | --- |
| `tags` | `[String]` / `List<String>` | `[]`/`emptyList()` | iOS 走 `StringArrayCoding`（私有 `tagsJSON`），Android 走现有 `List<String>` TypeConverter |

> physiologySnapshot（A2）属 Wave 4，本波**不做**。

### 1.3 AppSettings（新增 2 字段）
| 字段 | 类型 | 默认 | 语义 |
| --- | --- | --- | --- |
| `healthDataConsent` | JSON 对象 | 全 false | 各健康数据类型开关。Wave 0 至少含 `sleep: Bool`。结构：`{ "sleep": false, "heartRate": false, "hrv": false }` |
| `featureFlags` | `[String]` 集合 | `[]` | 已开启的灰度模块标识（AD5）。备份为字符串数组 |

iOS：`healthDataConsent` 以私有 JSON 字符串列存 + 计算属性；`featureFlags` 同 tags 走 StringArrayCoding。
Android：各加一列，`healthDataConsent` 存 JSON 字符串 + TypeConverter，`featureFlags` 复用 List<String> 转换器。

## 2. 备份 v2 兼容契约（R10 生死线）

- **向后兼容**：v5 应用读 v1–v4 旧备份必须成功。所有新字段在解码时**缺失即取默认值**（iOS `decodeIfPresent`，Android nullable + 默认）。
- **向前可读**：v5 备份的新字段加入 `CareCockpitBackupDTO` 对应子 DTO。
- 备份 DTO 子结构同步加字段：`SleepSessionBackupDTO` +source/+externalId/+importedAt；`DailyCheckInBackupDTO`/`AnxietyEpisodeBackupDTO`/`MedicationLogBackupDTO` +tags；`AppSettingsBackupDTO` +healthDataConsent/+featureFlags。
- 时间仍 ISO8601、UUID 仍大写（Android）/ 原样（iOS），**不得改动**既有编码策略。
- 测试（R11）：① v4 旧 JSON（无新字段）能导入且新字段取默认；② v5 导出再导入字段无损；③ 双端对同一份 fixture 导出的 JSON 结构一致。

## 3. Android Room 迁移（替换 fallbackToDestructiveMigration）

新增 `Migration(1,2)`，对受影响表 `ALTER TABLE ... ADD COLUMN`：
- `sleep_sessions`：`source TEXT NOT NULL DEFAULT 'manual'`、`externalId TEXT`、`importedAt INTEGER`
- `daily_check_ins`、`anxiety_episodes`、`medication_logs`：`tags TEXT NOT NULL DEFAULT '[]'`
- `app_settings`：`healthDataConsent TEXT NOT NULL DEFAULT '{}'`、`featureFlags TEXT NOT NULL DEFAULT '[]'`

`DataModule.provideDatabase` 注册 `.addMigrations(MIGRATION_1_2)`，保留 `fallbackToDestructiveMigration` 仅作最后兜底。迁移需带 Robolectric/instrumentation 测试或至少单测验证 SQL。

## 4. 设计系统 Token（WS-0.1，双端同值）

**唯一事实源 = Android 现有 `ui/theme/Color.kt` 的色值**。iOS 新建 `Core/DesignTokens.swift` 镜像这些值。

颜色（亮/暗）：
```
AccentTeal        #4A7C8C   (dark #7FB3C4)
LightBackground   #F7F5F2   DarkBackground   #15171A
LightSurface      #FFFFFF   DarkSurface      #1E2125
LightSurfaceVariant #EDEAE4 DarkSurfaceVariant #2A2E33
LightOnSurface    #1F2123   DarkOnSurface    #E6E8EA
LightOnSurfaceVariant #55595E DarkOnSurfaceVariant #B0B4B9
SuccessGreen #3E8E5A   NoticeAmber #B8860B   ErrorRed #B3261E
```
间距 token（双端统一）：`xs=4, sm=8, md=12, lg=16, xl=24, xxl=32`（pt/dp）。
圆角：`sm=8, md=12, lg=16`。
字号沿用 Android `Type.kt`（headlineSmall 22 / titleLarge 20 / titleMedium 17 / bodyLarge 16 / bodyMedium 14 / labelMedium 12）。

iOS 产出：`DesignTokens` enum（`Color`/`CGFloat` 常量）+ 一个 `Spacing` enum。不破坏现有 View，先提供 token，让后续波次替换硬编码。
Android 产出：新增 `ui/theme/Spacing.kt`（`object Spacing`/`Dimens`）+ 圆角 token，颜色已有则补齐缺口。

## 5. Platform 适配器骨架（WS-0.3，AD1）

定义抽象接口 + 降级实现（R12），本波**不接真实健康框架**（那是 Wave 1）。

**HealthDataProvider 抽象**（双端命名对齐）：
- iOS：`protocol HealthDataProviding { func isAvailable() -> Bool; func authorizationStatus() async -> HealthAuthStatus; func requestAuthorization() async -> Bool; func readSleepSessions(since: Date) async throws -> [ImportedSleepSample] }`
- Android：`interface HealthDataProvider { fun isAvailable(): Boolean; suspend fun authorizationStatus(): HealthAuthStatus; suspend fun requestAuthorization(): Boolean; suspend fun readSleepSessions(since: Instant): List<ImportedSleepSample> }`
- `HealthAuthStatus` 枚举：`notDetermined / authorized / denied / unavailable`
- `ImportedSleepSample`：`externalId: String, start, end, sourceApp: String?`（Wave 1 映射成 SleepSession）
- 降级实现 `NoopHealthDataProvider`：`isAvailable()=false`，`authorizationStatus()=.unavailable`，read 抛/返回空。DI 默认注入 Noop（iOS 提供 protocol + Noop；Android Hilt `@Binds`/`@Provides` 默认 Noop）。

放置位置：iOS `Services/Platform/Health/`；Android `platform/health/`（新包）。
测试：Noop 行为单测（不可用、未授权、读空）。

## 6. 共享 fixture（WS-0.4，对拍地基）

建 `docs/fixtures/`，放跨端共用的 JSON：
- `backup_v4_legacy.json`：一份 v4 旧备份（无新字段），双端导入测试用。
- `backup_v5_sample.json`：含新字段的 v5 备份。
- `records_sample.json`：一组覆盖五类记录的样本（供 Wave 2 InsightEngine 对拍）。

两端测试各自读取这些 fixture（iOS 放进测试 bundle 资源；Android 放 `app/src/test/resources/fixtures/`，可从 docs 软链或复制）。fixture 内容双端逐字节一致。

## 7. 门禁（Wave 0 → 1）
- [ ] 设计 Token 双端可用（编译通过，值一致）
- [ ] 备份 v5 能读 v1–v4（兼容测试绿）
- [ ] 适配器 protocol 定稿 + Noop 降级测试绿
- [ ] 双端 `xcodebuild test` / `./gradlew testDebugUnitTest` 全绿
