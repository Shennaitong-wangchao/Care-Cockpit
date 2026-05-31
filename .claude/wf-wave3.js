export const meta = {
  name: 'carecockpit-wave3',
  description: 'Care Cockpit Wave 3 三桶: 给自己看/给他人看/危机时刻 + 备份v6',
  phases: [
    { title: '模型地基', detail: '备份v6 + 新模型(SafetyCard/EmergencyInfoCard/ExportProfile) + Room MIGRATION_2_3, 双端' },
    { title: '三桶并行', detail: '3a给自己看 / 3b给他人看 / 3c危机时刻, 每桶每端一个agent' },
    { title: '门禁验证', detail: '双端构建+测试+修复直到全绿' },
  ],
}

const ROOT = '/Users/shennaitong/Documents/Care Cockpit'
const C = `${ROOT}/docs/WAVE3_CONTRACT.md`
const SPEC = `${ROOT}/docs/INSIGHT_SPEC.md`
const TPL = `${ROOT}/docs/INSIGHT_TEMPLATES.md`
const W0 = `${ROOT}/docs/WAVE0_CONTRACT.md`

const COMMON = `你在为 Care Cockpit 做 Wave 3。仓库根：${ROOT}
**先完整阅读**：${C}（Wave3 契约）、${ROOT}/docs/MASTER_ROADMAP.md 第 2 节红线、${W0}（备份兼容范式）。
B 桶相关还要读 ${SPEC} 和 ${TPL}（洞察引擎已在 Wave 2 落地，B 桶消费 InsightEngine 输出，文案只走模板）。
铁律：R5 不诊断 / R6 禁因果(B桶文案只来自InsightTemplates) / R7 危机流程急救置顶 / R8 评分不驱动行为 / R9 双端对齐 / R10 新模型进备份且向后兼容 / R12 降级不崩。
现状：Wave 0-2 已绿。iOS SwiftData(@Model + ModelContainerFactory.schema)，Android Room(@Database version=2 + MIGRATION_1_2)。备份当前 backupVersion=5/schemaVersion=4。
重要：本阶段**只编辑/新建文件，不跑完整构建**（验证 agent 统一跑）。中文注释英文标识符，风格对齐现有代码。新功能配单测。
完成返回：文件清单 + 要点 + 给验证 agent 的注意事项（尤其新模型 schema 注册点、备份字段、导航入口）。`

// ============ Phase 1: 模型地基（必须先于特性，避免模型层冲突） ============
phase('模型地基')

const foundation = await parallel([
  () => agent(`${COMMON}

【iOS 模型地基：备份v6 + 新模型】仅改 ${ROOT}/ios-app/。
1. Core/AppConstants.swift：backupVersion 5→6，schemaVersion 4→5。
2. 新建 Models/SafetyCard.swift（@Model）：id/title/content/triggerTags([String]私有JSON列)/sortOrder/createdAt/updatedAt。服务 D5。
3. 新建 Models/EmergencyInfoCard.swift（@Model）：id/medicalHistory/allergies/currentMedications/emergencyContactName/emergencyContactPhone/updatedAt。服务 D6。完全本地。
4. 新建 Models/ExportProfile.swift（@Model）：id/audience(enum医生/家长/自己 String列)/redactionLevel/includedDataTypes([String])/createdAt。服务 C4。
5. **关键**：把这 3 个新 @Model 注册进 Core/ModelContainerFactory.swift 的 schema 数组（否则 insert 会崩——见 Wave1 教训）。
6. DTO/BackupDTO.swift：加 SafetyCardBackupDTO/EmergencyInfoCardBackupDTO/ExportProfileBackupDTO 子 DTO，CareCockpitBackupDTO 加对应可选数组(默认[])，init(from:) 用 decodeIfPresent 兼容旧备份(v1-v5无这些字段→空)。
7. Services/Backup/BackupImportService + Export 端补这些模型的导入导出。
8. 测试 CareCockpitTests/：新增 BackupV6CompatibilityTests（v5旧JSON无新字段能导入取空 + v6 round-trip）。用 ModelContainerFactory.schema 建 in-memory container 并强引用住(Wave1 教训)。
不要做 UI（特性 agent 负责）。这是其他 agent 的依赖，务必让模型/备份编译自洽。`,
    { label: 'iOS 模型地基+备份v6', phase: '模型地基' }),

  () => agent(`${COMMON}

【Android 模型地基：备份v6 + 新模型 + Room MIGRATION_2_3】仅改 ${ROOT}/android-app/。
1. core/AppConstants.kt：BACKUP_VERSION 5→6，SCHEMA_VERSION 4→5。
2. 新建 3 个 Room @Entity（data/local/entity/）+ domain model（domain/model/）+ Mappers + DAO：
   - SafetyCardEntity：id/title/content/triggerTags(List<String>)/sortOrder/createdAt/updatedAt。
   - EmergencyInfoCardEntity：id/medicalHistory/allergies/currentMedications/emergencyContactName/emergencyContactPhone/updatedAt。
   - ExportProfileEntity：id/audience(String)/redactionLevel/includedDataTypes(List<String>)/createdAt。
   字段名/语义与 iOS 逐字段对齐。
3. data/local/CareCockpitDatabase.kt：version 2→3，加 3 个 entity 到 @Database，加 abstract dao()，新增 MIGRATION_2_3（CREATE TABLE 三张新表）。di/DataModule.kt：.addMigrations(MIGRATION_1_2, MIGRATION_2_3) + provide 新 DAO。Repository 暴露新模型的 Flow/CRUD。
4. data/backup/：加 3 个 BackupDTO + CareCockpitBackupDTO 加可选数组(默认emptyList) + BackupMappers，兼容旧备份。
5. 测试 app/src/test/：BackupV6CompatibilityTest（v5旧JSON取空 + v6 round-trip）+ Migration2To3Test。
不要做 UI。这是其他 agent 的依赖。`,
    { label: 'Android 模型地基+迁移', phase: '模型地基' }),
])

log(`模型地基完成：${foundation.filter(Boolean).length}/2`)

// ============ Phase 2: 三桶并行（每桶每端一个 agent，自包含降低冲突） ============
phase('三桶并行')

const features = await parallel([
  // ---- 3a 给自己看 iOS ----
  () => agent(`${COMMON}

【3a 给自己看 — iOS】仅改 ${ROOT}/ios-app/。前置：InsightEngine(Services/Insight/)已就绪，消费它。
做契约 §3a 的 B1-B7：
- B1 叠合时间轴：新建 Views/Trends/OverlayTimelineView.swift，睡眠条/发作点/用药点/状态色带同轴，7/14/30天切换，复用 Swift Charts/现有趋势能力。
- B2 共现提示(高合规)：新建 Views/Insights/InsightCardsView.swift，渲染 InsightEngine 的 cooccurrence/baseline 卡，每卡带「和医生聊聊」出口。文案只走 InsightTemplates，绝不加因果词。
- B3 可读概览：消费 descriptive.weekly_summary。
- B4 趋势升级：现有趋势加自定义区间(DateRange已有)。
- B5 基线偏离：消费 baseline.* 卡。
- B6 标签：记录表单加 tags 输入(复用 MultiSelectChipGroup, tags 字段 Wave0 已加)，列表/趋势按标签筛选。
- B7 里程碑：消费 descriptive.streak。
把 B1-B5/B7 的洞察区块挂到 TrendsView 或 Dashboard；B6 标签挂到对应表单 View。新增 ViewModel 逻辑配单测。导航入口接好。`,
    { label: '3a 给自己看 iOS', phase: '三桶并行' }),

  // ---- 3a 给自己看 Android ----
  () => agent(`${COMMON}

【3a 给自己看 — Android】仅改 ${ROOT}/android-app/。前置：InsightEngine(domain/insight/)已就绪。
做契约 §3a B1-B7，与 iOS 逐功能对齐：
- B1 叠合时间轴：ui/trends/OverlayTimeline.kt，复用 TrendChartPrimitives 自绘。
- B2 共现提示：ui/insights/InsightCardsScreen.kt(或挂 trends/dashboard)，渲染 cooccurrence/baseline 卡 + 「和医生聊聊」出口，文案走 InsightTemplates。
- B3/B5/B7 消费对应卡；B4 自定义区间；B6 标签输入(复用 MultiSelectChipGroup, tags 字段已加)+筛选。
新增 ViewModel 配单测。Routes + NavHost 接入口。与 iOS 行为对齐。`,
    { label: '3a 给自己看 Android', phase: '三桶并行' }),

  // ---- 3b 给他人看 iOS ----
  () => agent(`${COMMON}

【3b 给他人看 — iOS】仅改 ${ROOT}/ios-app/。
做契约 §3b C1-C7：
- C1 复查包结构重构 + AD4 导出管线插件化：把 Services/Report/ReportGenerator.swift 重构为「选数据→脱敏→排版→渲染」管线，报告结构改为 主诉摘要→时间线→用药沟通表→趋势图→问诊清单→安全提示。**保持现有 ReportGenerator 测试通过**，新结构作为增强。
- C2 临床可视化：发作频率热力/用药变更时间线/睡眠-状态缩略(复用趋势)。
- C3 问诊清单：用 ExportProfile/新模型? 否——C3 用模板化问题(QuestionListItem 可不进备份, 内存生成即可)，按近期记录列「想问医生的问题」，守 R5/R6。
- C4 多受众导出：用 ExportProfile 模型(已建) + ExportRedactionOptions + SafetyTextPolicy，医生/家长/自己三档走同一管线。
- C5 复查时间线：用药变更(DoseChange)+发作+复查节点纵向时间线。
- C7 复查前准备：复查前提醒(复用通知)+整理 checklist。
新增逻辑配单测，尤其 C1 管线和 C4 脱敏档位。导航入口接好。`,
    { label: '3b 给他人看 iOS', phase: '三桶并行' }),

  // ---- 3b 给他人看 Android ----
  () => agent(`${COMMON}

【3b 给他人看 — Android】仅改 ${ROOT}/android-app/。与 iOS 对齐做契约 §3b C1-C7：
- C1+AD4：重构 domain/service/ReportGenerator.kt 为插件化管线，报告临床摘要结构。保持现有 ReportGeneratorTest 通过。
- C2 临床可视化(复用 trends 自绘)；C3 问诊清单(模板化问题,内存生成,守R5/R6)；C4 多受众导出(ExportProfile 模型已建 + 脱敏档位)；C5 复查时间线；C7 复查前准备。
新增逻辑配单测。Routes+NavHost 接入口。与 iOS 行为对齐。`,
    { label: '3b 给他人看 Android', phase: '三桶并行' }),

  // ---- 3c 危机时刻 iOS ----
  () => agent(`${COMMON}

【3c 危机时刻 — iOS】仅改 ${ROOT}/ios-app/。最高安全优先级(R7)。
做契约 §3c D1/D3/D4/D5/D6：
- D1 一键求助 + D4 极简危机界面：新建 Views/Safety/CrisisView.swift，一屏直达 安全计划卡+紧急联系人快拨+急救号码+grounding引导。大字高对比最少选项，「立即联系医生/急救」永远置顶(R7)。Dashboard 显著入口。
- D3 紧急联系人快拨：tel:/sms: URL 一键拨号/短信，预填求助文案，复用 AppSettings.emergencyContact*。号码缺失→引导去填，不崩(R12)。
- D5 安全计划增强：用 SafetyCard 模型(已建)多卡片，按触发场景标签分组、随手编辑。现有 SafetyPlanDTO 单计划数据迁移进 SafetyCard。
- D6 离线急救信息卡：用 EmergencyInfoCard 模型(已建)，完全本地展示病史/过敏/用药/紧急联系人。
所有危机文案守 R7(急救置顶)，不充当干预者。新增逻辑配单测(如号码缺失降级、SafetyCard 排序)。`,
    { label: '3c 危机时刻 iOS', phase: '三桶并行' }),

  // ---- 3c 危机时刻 Android ----
  () => agent(`${COMMON}

【3c 危机时刻 — Android】仅改 ${ROOT}/android-app/。最高安全优先级(R7)。与 iOS 对齐做 §3c D1/D3/D4/D5/D6：
- D1+D4：ui/safety/CrisisScreen.kt 一屏直达，「立即联系医生/急救」置顶，大字高对比。Dashboard 入口。
- D3 快拨：Intent.ACTION_DIAL / ACTION_SENDTO 预填文案，复用 AppSettings.emergencyContact*，缺号码引导不崩。
- D5 安全计划增强：SafetyCard 模型(已建)多卡片分组编辑，旧单计划迁移进 SafetyCard。
- D6 离线急救卡：EmergencyInfoCard 模型(已建)本地展示。
危机文案守 R7。新增逻辑配单测。Routes+NavHost 接入口。与 iOS 行为对齐。`,
    { label: '3c 危机时刻 Android', phase: '三桶并行' }),
])

log(`三桶并行完成：${features.filter(Boolean).length}/6`)

// ============ Phase 3: 门禁验证 ============
phase('门禁验证')

const verify = await parallel([
  () => agent(`Care Cockpit iOS Wave 3 门禁验证。仓库根：${ROOT}，契约 ${C}。
多个 agent 刚加了 3 个新模型(SafetyCard/EmergencyInfoCard/ExportProfile, 已注册进 ModelContainerFactory.schema)、备份v6、B桶洞察UI、C桶复查重构、D桶危机界面。
1. cd "${ROOT}/ios-app" && xcodegen generate && xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -quiet
2. 修复编译/测试失败直到 BUILD 成功+全绿。守红线：新模型必须在 schema 里注册(否则 insert 崩)；测试用 in-memory container 要强引用住(Wave1 教训)；B桶文案不得现因果词；备份兼容旧版本；危机急救置顶不破坏。
3. 报告最终测试数 + 修复项。反复失败>3次说明根因。只管 iOS。`,
    { label: 'iOS 验证', phase: '门禁验证' }),

  () => agent(`Care Cockpit Android Wave 3 门禁验证。仓库根：${ROOT}，契约 ${C}。
多个 agent 刚加了 3 个新 Room entity + MIGRATION_2_3 + 备份v6 + B/C/D 桶 UI。
1. cd "${ROOT}/android-app" && ./gradlew :app:testDebugUnitTest 再 ./gradlew :app:assembleDebug
2. 修复编译/测试失败直到全绿。守：Room version=3 + MIGRATION_2_3 SQL 正确、新 DAO/entity 注册、Hilt 绑定不冲突、备份兼容、B桶禁词、危机降级。
3. 报告最终测试数 + 修复项。只管 Android。`,
    { label: 'Android 验证', phase: '门禁验证' }),
])

return {
  wave: 3,
  foundation: foundation.map(r => r ? 'ok' : 'failed'),
  features: features.map(r => r ? 'ok' : 'failed'),
  iosVerify: verify[0],
  androidVerify: verify[1],
}
