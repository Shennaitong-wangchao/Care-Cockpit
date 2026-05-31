export const meta = {
  name: 'carecockpit-wave0',
  description: 'Care Cockpit Wave 0 地基：设计Token/备份v2/适配器骨架/fixtures，双端对齐',
  phases: [
    { title: '契约实现', detail: 'iOS+Android 各自实现数据扩展/Token/适配器，编辑不构建' },
    { title: '门禁验证', detail: '双端独立构建+测试，修复编译错误直到全绿' },
  ],
}

const ROOT = '/Users/shennaitong/Documents/Care Cockpit'
const CONTRACT = `${ROOT}/docs/WAVE0_CONTRACT.md`

const COMMON = `你在为 Care Cockpit（本地优先心理健康记录 App，iOS SwiftUI+SwiftData / Android Compose+Room）做 Wave 0 地基。
仓库根：${ROOT}
**先完整阅读契约**：${CONTRACT}（这是硬约束，逐字段对齐两端）。
也读 ${ROOT}/docs/MASTER_ROADMAP.md 第 2 节红线（R9双端对齐/R10备份兼容/R11测试随码/R12可降级）。
铁律：
- 默认不联网、数据存本机；本波不接真实健康框架（只做 Noop 降级适配器）。
- 新增备份字段必须解码缺失即取默认（向后兼容旧备份）。
- 不破坏现有任何功能与既有测试。
- 所有新代码配单测。中文注释，英文标识符，文案风格与现有代码一致。
重要：本阶段**只编辑/新建文件，不要运行完整构建**（构建由后续验证 agent 统一跑，避免并发构建竞争）。可做轻量语法自检。
完成后返回：改动/新增的文件清单 + 每个文件做了什么 + 给验证 agent 的注意事项。`

phase('契约实现')

const edits = await parallel([
  () => agent(`${COMMON}

【你的任务：iOS 数据层扩展（WS-0.2 一半）】仅改 iOS（${ROOT}/ios-app/）。
1. ${ROOT}/ios-app/CareCockpit/Core/AppConstants.swift：backupVersion 4→5，schemaVersion 3→4。
2. Models 扩展（契约 §1）：
   - SleepSession.swift：加 source（新建 SleepSource enum: manual/healthImport，String 原始值小写）、externalId: String?、importedAt: Date?。source 默认 .manual。
   - DailyCheckIn.swift / AnxietyEpisode.swift / MedicationLog.swift：各加 tags: [String]，按现有 StringArrayCoding 私有 JSON 列模式（参照同文件里 symptoms/triggers 的写法）。
   - AppSettings.swift：加 healthDataConsent（JSON 对象，至少 sleep/heartRate/hrv 三个 Bool，默认全 false，私有 JSON 字符串列+计算属性）、featureFlags: [String]（StringArrayCoding）。
3. DTO/BackupDTO.swift：对应子 DTO 加这些字段，init(from:) 用 decodeIfPresent 取默认（兼容旧备份）；各 BackupDTO 的 init(model) 写入新字段。SleepSessionBackupDTO 加 source/externalId/importedAt。
4. ModelContainerFactory 若枚举了 schema 需确认新字段不破坏（SwiftData @Model 自动迁移，确认无 @Attribute(.unique) 冲突）。
5. 新增/扩展测试 ios-app/CareCockpitTests/：① 旧 v4 备份 JSON（无新字段）能解码且新字段取默认；② v5 round-trip 字段无损。可硬编码一小段 v4 JSON 字符串做 fixture。
不要碰 DesignTokens / Platform 适配器（另一个 agent 负责）。`,
    { label: 'iOS 数据层+备份v2', phase: '契约实现' }),

  () => agent(`${COMMON}

【你的任务：iOS 设计Token + 适配器骨架（WS-0.1 + WS-0.3 iOS）】仅新建文件，不改现有 View。
1. 新建 ${ROOT}/ios-app/CareCockpit/Core/DesignTokens.swift：按契约 §4 镜像色值（亮/暗）、Spacing(xs..xxl)、圆角。用 enum + static let (Color/CGFloat)。Color 用 Color(red:green:blue:) 或 hex 初始化器（若无 hex 初始化器，自己加一个 Color(hex:) 扩展）。
2. 新建 ${ROOT}/ios-app/CareCockpit/Services/Platform/Health/ 下：
   - HealthDataProviding.swift：protocol（契约 §5 方法签名）+ HealthAuthStatus enum + ImportedSleepSample struct。
   - NoopHealthDataProvider.swift：降级实现（isAvailable=false，status=.unavailable，read 返回 []）。
3. 测试：HealthAuthStatus/Noop 行为单测（不可用/未授权/读空）放 ios-app/CareCockpitTests/。
注意：这些新文件会被 XcodeGen 自动纳入（sources 是整个 CareCockpit 目录），无需改 project.yml。不要碰 Models/DTO/AppConstants（另一 agent 负责）。`,
    { label: 'iOS Token+适配器', phase: '契约实现' }),

  () => agent(`${COMMON}

【你的任务：Android 数据层扩展 + Room 迁移（WS-0.2 一半 + §3）】仅改 Android（${ROOT}/android-app/）。
1. core/AppConstants.kt：BACKUP_VERSION 4→5，SCHEMA_VERSION 3→4。
2. 实体扩展 data/local/entity/：
   - SleepSessionEntity：加 source: String 默认 "manual"、externalId: String?、importedAt: Instant?（用现有 Instant TypeConverter）。
   - DailyCheckInEntity/AnxietyEpisodeEntity/MedicationLogEntity：各加 tags: List<String> 默认 emptyList（现有 List<String> 转换器）。
   - AppSettingsEntity：加 healthDataConsent: String 默认 "{}"、featureFlags: List<String> 默认 emptyList。
3. domain/model/DomainModels.kt：对应 data class 加同名字段（healthDataConsent 在 domain 层可建一个 HealthDataConsent data class 或保留 Map/JSON 字符串——选与 iOS 语义一致的；建议 domain 用结构化 data class，mapper 负责 JSON 转换）。新建 SleepSource enum（manual/healthImport）。
4. data/local/Mappers.kt：补新字段双向映射。
5. data/local/CareCockpitDatabase.kt：version 1→2，新增 MIGRATION_1_2（按契约 §3 的 ALTER TABLE）。di/DataModule.kt：.addMigrations(MIGRATION_1_2)，保留 fallback 兜底。
6. data/backup/：CareCockpitBackupDTO.kt 及 BackupRecordDTOs.kt 子 DTO 加新字段（nullable + 默认，兼容旧备份）；BackupMappers.kt 同步。kotlinx.serialization 缺字段默认值用 = 默认。
7. 测试 app/src/test/：① 旧 v4 JSON（无新字段）反序列化取默认；② v5 round-trip 无损；③ Migration SQL 单测（可用 Robolectric in-memory 验证列存在或退而验证 DTO）。
不要碰 ui/theme / platform 包（另一 agent 负责）。`,
    { label: 'Android 数据层+迁移', phase: '契约实现' }),

  () => agent(`${COMMON}

【你的任务：Android 设计Token + 适配器骨架 + 共享fixtures（WS-0.1+0.3+0.4 Android）】仅新建文件。
1. 新建 ${ROOT}/android-app/app/src/main/java/com/shennaitong/carecockpit/ui/theme/Spacing.kt：object Spacing(xs=4..xxl=32 dp) + object Radii(sm=8/md=12/lg=16 dp)。颜色 Color.kt 已有契约 §4 全部色值则不动，缺则补。
2. 新建 platform/health/ 包：
   - HealthDataProvider.kt：interface（契约 §5 签名，suspend）+ HealthAuthStatus enum + ImportedSleepSample data class。
   - NoopHealthDataProvider.kt：降级实现。
   - 在 di/ 新建或扩展一个 Hilt module 用 @Provides/@Binds 默认注入 NoopHealthDataProvider（@Singleton）。注意别和 DataModule 冲突，单独建 PlatformModule.kt。
3. fixtures（契约 §6）：新建 ${ROOT}/docs/fixtures/backup_v4_legacy.json（v4 旧格式、含少量记录、无新字段）和 records_sample.json（覆盖五类记录的样本）。再复制一份到 android-app/app/src/test/resources/fixtures/ 供 Android 测试读。两文件内容要可被双端解码。
4. 测试 app/src/test/：Noop 适配器行为单测。
不要碰 data/ / core/AppConstants / domain/model（另一 agent 负责）。`,
    { label: 'Android Token+适配器+fixtures', phase: '契约实现' }),
])

log(`契约实现阶段完成：${edits.filter(Boolean).length}/4 agent 返回`)

phase('门禁验证')

const verify = await parallel([
  () => agent(`你在为 Care Cockpit iOS 做 Wave 0 门禁验证。仓库根：${ROOT}
其他 agent 刚扩展了 iOS 数据模型/备份DTO/设计Token/健康适配器骨架（见 ${CONTRACT}）。
任务：
1. cd "${ROOT}/ios-app" && xcodegen generate
2. xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -quiet
3. 若有编译错误或测试失败，定位并修复（遵守契约，不得删功能、不得改备份编码策略、不得违红线），重跑直到 BUILD 成功且测试全绿。
4. 报告：最终测试结果（通过/失败数）、修复了哪些问题。若反复失败>3次说明根因。
注意：iOS 与 Android 验证并行进行，你只管 iOS，不要碰 android-app。`,
    { label: 'iOS 构建+测试验证', phase: '门禁验证' }),

  () => agent(`你在为 Care Cockpit Android 做 Wave 0 门禁验证。仓库根：${ROOT}
其他 agent 刚扩展了 Room 实体/迁移/备份DTO/设计Token/健康适配器骨架（见 ${CONTRACT}）。
任务：
1. cd "${ROOT}/android-app" && ./gradlew :app:testDebugUnitTest
2. 也跑 ./gradlew :app:assembleDebug 确认主源编译（含 KSP/Hilt/Room）。
3. 若编译错误或测试失败，定位修复（遵守契约，Room 迁移 SQL 要对、Hilt 绑定不冲突、备份兼容），重跑直到全绿。
4. 报告：最终测试结果、修复项。反复失败>3次说明根因。
注意：你只管 Android，不要碰 ios-app。`,
    { label: 'Android 构建+测试验证', phase: '门禁验证' }),
])

return {
  wave: 0,
  editAgents: edits.map((r, i) => r ? 'ok' : 'skipped/failed'),
  iosVerify: verify[0],
  androidVerify: verify[1],
}
