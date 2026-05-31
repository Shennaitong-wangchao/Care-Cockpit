export const meta = {
  name: 'carecockpit-wave1',
  description: 'Care Cockpit Wave 1 数据管道：A1睡眠自动填充/X2数据源中心/X1隐私叙事',
  phases: [
    { title: '管道实现', detail: 'iOS HealthKit + Android Health Connect + 去重服务 + 数据源中心 + 隐私文案' },
    { title: '门禁验证', detail: '双端构建+测试，修复直到全绿' },
  ],
}

const ROOT = '/Users/shennaitong/Documents/Care Cockpit'
const CONTRACT = `${ROOT}/docs/WAVE1_CONTRACT.md`

const COMMON = `你在为 Care Cockpit 做 Wave 1 数据管道（依赖 Wave 0 已落地：SleepSession.source/externalId/importedAt、AppSettings.healthDataConsent、HealthDataProvider 适配器接口+Noop、备份v5）。
仓库根：${ROOT}
**先完整阅读**：${CONTRACT}（硬契约）和 ${ROOT}/docs/MASTER_ROADMAP.md 第 2 节红线。
铁律：R1 健康导入只落本机不外传、绝不写健康库（只读）；R9 双端去重/归日逻辑逐字段对齐；R12 能力缺失/拒绝优雅降级不崩；R11 测试随码（用 fake provider 单测核心逻辑）。
重要：本阶段**只编辑/新建文件，不运行完整构建**（验证 agent 统一跑）。中文注释，英文标识符，风格对齐现有代码。
完成返回：改动文件清单 + 每个做了什么 + 给验证 agent 的注意事项。`

phase('管道实现')

const edits = await parallel([
  () => agent(`${COMMON}

【iOS A1 睡眠自动填充 + 去重服务】仅改 ${ROOT}/ios-app/。
1. Services/Platform/Health/HealthKitSleepProvider.swift：实现 HealthDataProviding（契约 §1.1），HKHealthStore + HKSampleQuery 读 sleepAnalysis，映射 asleep* 阶段为睡眠样本，合并连续片段为 ImportedSleepSample。只请求读权限。用 #if canImport(HealthKit) 包裹，确保模拟器/测试可编译。
2. Services/Sleep/SleepImportService.swift（新建）：纯逻辑去重收敛入口（契约 §1.2）——输入 [ImportedSleepSample] + 现有 [SleepSession]，输出新增/更新/跳过决策。externalId 去重、与手录重叠则跳过（手录优先）、source=healthImport/importedAt=now、归日复用 SleepSessionAggregator。不直接依赖 HealthKit，provider 通过协议注入。
3. project.yml：注入 INFOPLIST_KEY_NSHealthShareUsageDescription（说明读睡眠用途，中文）。
4. 测试 CareCockpitTests/SleepImportServiceTests.swift：fake provider，覆盖 去重幂等/手录重叠跳过/归日/降级返回空不崩。
不要碰数据源中心 UI 和隐私文案（其他 agent）。`,
    { label: 'iOS A1 导入+去重', phase: '管道实现' }),

  () => agent(`${COMMON}

【Android A1 睡眠自动填充 + 去重服务】仅改 ${ROOT}/android-app/。
1. version catalog (gradle/libs.versions.toml) + app/build.gradle.kts：加 androidx.health.connect:connect-client（用稳定版，如 1.1.0-alpha 系列里较新的稳定 alpha；若拉不到则用 1.0.0-alpha11 这类已发布版本）。
2. platform/health/HealthConnectSleepProvider.kt：实现 HealthDataProvider（契约 §1.1），HealthConnectClient.readRecords(SleepSessionRecord)，getSdkStatus 检测可用性，READ_SLEEP 权限。AndroidManifest 加权限声明。
3. domain/service/SleepImportService.kt（新建，@Singleton 或 object）：纯逻辑去重入口（契约 §1.2），逐字段对齐 iOS：externalId 去重、手录重叠跳过、source=healthImport、归日复用 SleepSessionAggregator。provider 注入便于测试。
4. di：用真实 provider 替换默认 Noop 绑定（或保留 Noop 作降级，运行时按 isAvailable 选）。Health Connect 不可用时回退 Noop。
5. 测试 app/src/test/SleepImportServiceTest.kt：fake provider，与 iOS 同样的断言（去重幂等/重叠跳过/归日/降级）。尽量用与 docs/fixtures 一致的输入，保证双端对拍。
不要碰数据源中心 UI 和隐私文案（其他 agent）。`,
    { label: 'Android A1 导入+去重', phase: '管道实现' }),

  () => agent(`${COMMON}

【X2 数据源与权限中心（双端）+ X1 隐私叙事文案】
A. iOS ${ROOT}/ios-app/：
   1. Views/Settings/DataSourceView.swift + DataSourceViewModel：契约 §2 面板（手动/导入占比、睡眠接入开关绑 healthDataConsent.sleep、权限状态、立即同步、删除所有导入数据带二次确认）。导入调 SleepImportService（若该文件还没就绪，用占位协议/TODO 注入点，保证编译）。
   2. 挂到设置页入口（Views/Settings 现有 SettingsView 加一行导航）。
B. Android ${ROOT}/android-app/：
   1. ui/settings/datasource/DataSourceScreen.kt + DataSourceViewModel（@HiltViewModel）：同上面板。导航路由加进 Routes + NavHost。
C. X1 隐私文案（双端口径逐字一致，契约 §3）：
   1. ${ROOT}/README.md：隐私段落改「数据主权在你」叙事。
   2. iOS OnboardingView / Android onboarding：隐私说明文案同步。
   3. 两端 AppConstants 的 privacyNote 可保留核心不联网承诺，新增「健康数据可选接入、存本机」表述（两端同字）。
注意：数据源中心依赖 SleepImportService（另两 agent 在建），用其公开签名；若签名未定，按契约 §1.2 的「新增/更新/跳过决策」接口假设，留清晰 TODO，保证编译不依赖未完成符号（可先注入一个最简协议）。`,
    { label: 'X2数据源中心+X1隐私文案', phase: '管道实现' }),
])

log(`管道实现完成：${edits.filter(Boolean).length}/3`)

phase('门禁验证')

const verify = await parallel([
  () => agent(`Care Cockpit iOS Wave 1 门禁验证。仓库根：${ROOT}，契约 ${CONTRACT}。
1. cd "${ROOT}/ios-app" && xcodegen generate
2. xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -quiet
3. 编译错误/测试失败则修复（守契约与红线：健康只读、降级不崩、去重逻辑对、不删现有功能），重跑到 BUILD 成功+测试全绿。HealthKit 代码需能在模拟器编译（#if canImport 或条件编译）。
4. 报告最终测试数与修复项。只管 iOS。`,
    { label: 'iOS 验证', phase: '门禁验证' }),

  () => agent(`Care Cockpit Android Wave 1 门禁验证。仓库根：${ROOT}，契约 ${CONTRACT}。
1. cd "${ROOT}/android-app" && ./gradlew :app:testDebugUnitTest 再 ./gradlew :app:assembleDebug
2. 编译错误/测试失败则修复（Health Connect 依赖能解析、Manifest 权限对、Hilt 绑定不冲突、去重逻辑对齐 iOS、降级不崩）。若 Health Connect 依赖版本拉不到，换一个能解析的已发布版本。重跑到全绿。
3. 报告最终测试数与修复项。只管 Android。`,
    { label: 'Android 验证', phase: '门禁验证' }),
])

return { wave: 1, edits: edits.map(r => r ? 'ok' : 'failed'), iosVerify: verify[0], androidVerify: verify[1] }
