export const meta = {
  name: 'carecockpit-wave4',
  description: 'Care Cockpit Wave 4 系统能力: HRV spike/语音/智能录入/Widget/Intents',
  phases: [
    { title: 'HRV spike', detail: 'A2 双端可行性调研, 写决策文档, 决定 A2 是否上' },
    { title: '能力实现', detail: '语音速记/智能默认值A6A7A8/Widget/App Intents 并行' },
    { title: '门禁验证', detail: '双端构建+测试+修复, 验证 on-device 与降级' },
  ],
}

const ROOT = '/Users/shennaitong/Documents/Care Cockpit'
const C = `${ROOT}/docs/WAVE4_CONTRACT.md`

const COMMON = `你在为 Care Cockpit 做 Wave 4 系统能力深化。仓库根：${ROOT}
**先完整阅读**：${C}（Wave4 契约）、${ROOT}/docs/MASTER_ROADMAP.md 第 2 节红线。
现状：Wave 0-3 已绿。iOS SwiftData/SwiftUI，Android Room/Compose/Hilt。健康适配器在 Services/Platform/Health(iOS) 与 platform/health(Android)。
铁律：R1 设备端优先——语音转写必须 on-device 不走云；R12 能力缺失/被拒优雅降级不崩；R9 双端对齐；R11 测试随码；R7 危机 Widget 急救置顶。
重要：本阶段**只编辑/新建文件，不跑完整构建**（验证 agent 统一跑）。新增 build target/模块要确保**主 App 仍能独立构建**，Widget/语音能力缺失不影响主流程。中文注释英文标识符。
完成返回：文件清单 + 要点 + 给验证 agent 的注意事项（尤其新 target/权限/降级点）。`

// ============ Phase 1: HRV spike（决策门禁，先做） ============
phase('HRV spike')

const spike = await agent(`${COMMON}

【WS-4.0 A2 HRV 双端可行性 spike】这是调研+决策任务，**不写功能代码**。
1. 调研 iOS HealthKit heartRateVariabilitySDNN 与 Android Health Connect HeartRateVariabilityRmssdRecord 的可用性、采样粒度、读取 API、设备覆盖。
2. 关键点：iOS=SDNN，Android=RMSSD，是两个不同 HRV 指标，不能直接对齐语义（违 R9 风险，见 RK2）。
3. 写明确结论到 ${ROOT}/docs/HEALTH_HRV_SPIKE.md：给「做完整HRV / 只做心率 / 都不做」的建议 + 理由 + 若做的双端对齐方案。默认建议按 RK2 缓解：只做心率(heartRate)，HRV 暂缓，保住双端对齐。
4. 文档同时说明 WS-4.1（心率/HRV 导入 + AnxietyEpisode.physiologySnapshot）在本波是否实施、如何实施。
只产出文档，返回结论摘要。`,
  { label: 'A2 HRV 可行性 spike', phase: 'HRV spike' })

log(`HRV spike 结论已落地`)

// ============ Phase 2: 能力实现（并行） ============
phase('能力实现')

const features = await parallel([
  () => agent(`${COMMON}

【A3 语音速记 — iOS】仅改 ${ROOT}/ios-app/。契约 WS-4.2。
1. Services/Voice/VoiceTranscriber.swift：用 Speech 框架 SFSpeechRecognizer，requiresOnDeviceRecognition=true（R1 铁律，绝不走云）。protocol + 真实实现 + Noop 降级实现（不支持/未授权返回空）。
2. Models/VoiceDraft.swift（可不进备份，临时草稿）：转写文本/目标记录类型/置信度/已确认。
3. Services/Voice/VoiceIntentParser.swift：纯逻辑，从转写文本解析意图（哪类记录）+ 预填字段。可单测。
4. UI：按住说话入口 → 转写 → 草稿预览 → 用户确认才落库（不静默写入）。
5. project.yml 注入 NSSpeechRecognitionUsageDescription + NSMicrophoneUsageDescription（中文）。
6. 测试：意图解析、降级（不支持/未授权不崩）。用 fake transcriber 注入。
不碰 Widget/Intents/智能默认值（其他 agent）。`,
    { label: 'A3 语音 iOS', phase: '能力实现' }),

  () => agent(`${COMMON}

【A3 语音速记 — Android】仅改 ${ROOT}/android-app/。契约 WS-4.2，与 iOS 对齐。
1. platform/voice/VoiceTranscriber.kt：SpeechRecognizer + EXTRA_PREFER_OFFLINE（R1 设备端优先）。interface + 真实实现 + Noop 降级。
2. domain/voice/VoiceDraft.kt + VoiceIntentParser.kt（纯逻辑解析意图，可测）。
3. UI：按住说话 → 转写 → 草稿预览 → 确认才落库。RECORD_AUDIO 权限 Manifest 声明 + 运行时请求。
4. 测试：意图解析(与 iOS 对齐)、降级不崩。fake 注入。
不碰 Widget/Intents/智能默认值。`,
    { label: 'A3 语音 Android', phase: '能力实现' }),

  () => agent(`${COMMON}

【A6/A7/A8 智能录入 — iOS】仅改 ${ROOT}/ios-app/。契约 WS-4.5。纯降摩擦逻辑，本机。
1. A6 智能默认值：Services/SmartDefaults/SmartDefaultsService.swift，按时间/历史/上次输入给表单预填值（纯函数可测）。各记录表单 ViewModel 接入预填。
2. A7 事后补录：一键记最小记录（只填必填项即可保存），事后可编辑补细节（复用现有更新逻辑，确保最小记录合法）。
3. A8 模板复用：Models/RecordTemplate.swift 或本地存储，把高频记录存模板一键带出。首版可不进备份。
4. 测试：智能默认值逻辑、最小记录合法性、模板带出。
不碰语音/Widget/Intents。`,
    { label: 'A6A7A8 智能录入 iOS', phase: '能力实现' }),

  () => agent(`${COMMON}

【A6/A7/A8 智能录入 — Android】仅改 ${ROOT}/android-app/。契约 WS-4.5，与 iOS 对齐。
1. A6：domain/smartdefaults/SmartDefaultsService.kt 预填逻辑(纯函数可测)，表单 ViewModel 接入。
2. A7：最小记录一键保存 + 事后编辑补全。
3. A8：domain/model 加 RecordTemplate + 存储，模板一键带出。
4. 测试：与 iOS 对齐。
不碰语音/Widget/Intents。`,
    { label: 'A6A7A8 智能录入 Android', phase: '能力实现' }),

  () => agent(`${COMMON}

【A4+D2 Widget + A5 App Intents — iOS】仅改 ${ROOT}/ios-app/。契约 WS-4.3/4.4。**主 App 必须仍能独立构建**。
1. A5 App Intents：Services/Intents/ 下 AppIntent 实现（「记一次发作」「记一次用药」），落成记录草稿复用现有逻辑。App Intents 不需要独立 target，可在主 App。
2. A4+D2 Widget：新建 WidgetKit extension target（在 project.yml 加 target + 在 Info 配置）。A4 主屏快记 Widget(深链进表单)；D2 危机 Widget(直达危机界面/急救, 复用 Wave3 CrisisView 内容, 守 R7)。
   - Widget 与主 App 共享必要的轻量代码（用 App Group 或只读快照），避免重依赖。
   - 若 WidgetKit target 配置复杂/有风险，至少把 App Intents + 深链做扎实，Widget 以可编译为底线，降级不影响主 App。
3. project.yml：加 widget target，确保 xcodegen generate 后主 scheme 仍能 build+test。
4. 给验证 agent 写清楚 target 结构与潜在 codesign/bundle 问题。`,
    { label: 'A4D2 Widget+A5 Intents iOS', phase: '能力实现' }),

  () => agent(`${COMMON}

【A4+D2 Widget(Glance) + A5 Assistant — Android】仅改 ${ROOT}/android-app/。契约 WS-4.3/4.4。**主 App 必须仍能独立构建**。
1. A4+D2 Glance Widget：加 androidx.glance:glance-appwidget 依赖(version catalog)。A4 快记 Widget(深链 PendingIntent 进表单)；D2 危机 Widget(直达危机界面/急救, 守 R7)。AppWidgetProvider + GlanceAppWidget + Manifest receiver 声明。
2. A5：App Actions/快捷方式(shortcuts.xml 深链)，平台 Assistant 支持弱则降级为静态快捷方式。
3. Glance 依赖与现有 Compose BOM 兼容；若版本冲突选可解析版本。能力缺失不影响主 App。
4. 给验证 agent 写清楚新依赖、Manifest 改动、潜在 KSP/Hilt 冲突。`,
    { label: 'A4D2 Widget+A5 Android', phase: '能力实现' }),
])

log(`能力实现完成：${features.filter(Boolean).length}/6`)

// ============ Phase 3: 门禁验证 ============
phase('门禁验证')

const verify = await parallel([
  () => agent(`Care Cockpit iOS Wave 4 门禁验证。仓库根：${ROOT}，契约 ${C}。
agent 刚加了语音速记(on-device)、智能录入A6A7A8、App Intents、WidgetKit target。
1. cd "${ROOT}/ios-app" && xcodegen generate && xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -quiet
2. 修复编译/测试失败直到 BUILD 成功+全绿。重点：① 新 Widget target 不能让主 scheme 构建失败——若 Widget target 有 codesign/配置问题导致主 App build 不过，**优先保证主 App + 测试绿**，Widget 退到能编译或最小化(向用户报告取舍)；② 语音必须 on-device(requiresOnDeviceRecognition)；③ 模型新增(VoiceDraft/RecordTemplate)若进 SwiftData 要注册 schema + 测试强引用 container(Wave1教训)；④ 降级不崩。
3. 报告最终测试数 + 修复项 + Widget target 状态。反复失败>3次说明根因。只管 iOS。`,
    { label: 'iOS 验证', phase: '门禁验证' }),

  () => agent(`Care Cockpit Android Wave 4 门禁验证。仓库根：${ROOT}，契约 ${C}。
agent 刚加了语音(离线)、智能录入、Glance Widget、App Actions。
1. cd "${ROOT}/android-app" && ./gradlew :app:testDebugUnitTest 再 ./gradlew :app:assembleDebug
2. 修复直到全绿。重点：① Glance 依赖与 Compose BOM 兼容(冲突则换可解析版本)；② RECORD_AUDIO 权限；③ Manifest widget receiver 正确；④ 新模型若进 Room 要 entity 注册 + 迁移(version 3→4 + MIGRATION_3_4)若加了表；⑤ Hilt/KSP 不冲突；⑥ 降级不崩。
3. 报告最终测试数 + 修复项 + Widget 状态。只管 Android。`,
    { label: 'Android 验证', phase: '门禁验证' }),
])

return {
  wave: 4,
  spike: spike ? 'done' : 'failed',
  features: features.map(r => r ? 'ok' : 'failed'),
  iosVerify: verify[0],
  androidVerify: verify[1],
}
