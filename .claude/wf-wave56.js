export const meta = {
  name: 'carecockpit-wave56',
  description: 'Care Cockpit Wave 5/6 打磨发布: 国际化/无障碍/格式扩展/合规终审/1.0 RC',
  phases: [
    { title: '打磨实现', detail: 'X5国际化双语/X6无障碍/C6格式扩展, 双端并行' },
    { title: '合规与发布', detail: '合规终审+release notes+版本号1.0, 双端' },
    { title: '门禁验证', detail: '双端1.0构建+测试+禁词扫描全绿' },
  ],
}

const ROOT = '/Users/shennaitong/Documents/Care Cockpit'
const C = `${ROOT}/docs/WAVE56_CONTRACT.md`
const TPL = `${ROOT}/docs/INSIGHT_TEMPLATES.md`

const COMMON = `你在为 Care Cockpit 做 Wave 5/6 打磨收口 + 发布候选(1.0 RC)。仓库根：${ROOT}
**先完整阅读**：${C}（Wave5/6 契约）、${ROOT}/docs/MASTER_ROADMAP.md 第 2 节红线、${ROOT}/docs/ACCESSIBILITY_AUDIT_CHECKLIST.md、${TPL}。
现状：Wave 0-4 全绿(iOS 283测试 / Android 244测试)。功能已全, 这一波是打磨+合规+发布。
铁律：R5 不诊断 / R6 禁因果(中英双语都要守, because/causes/leads to 等英文因果词同样禁) / R7 危机急救置顶 / R9 双端对齐 / R12 降级。
重要：本阶段**只编辑/新建文件，不跑完整构建**(验证 agent 统一跑)。国际化外置文案时**不要漏 key、不要破坏现有引用**——每个被外置的硬编码字符串都要有对应 key 且 UI 正确引用。中文注释英文标识符。
完成返回：文件清单 + 要点 + 给验证 agent 的注意事项。`

// ============ Phase 1: 打磨实现 ============
phase('打磨实现')

const polish = await parallel([
  () => agent(`${COMMON}

【X5 国际化 + X6 无障碍 + C6 格式扩展 — iOS】仅改 ${ROOT}/ios-app/。
1. X5 国际化：用 String Catalog(.xcstrings) 或 Localizable.strings，中英双语。把 UI 硬编码中文文案外置为 key(优先高频/关键页面: Onboarding/危机/洞察卡/报告/安全计划/设置)。**InsightTemplates 的 en 字段填全并审校**(Wave2 已预留 en)。英文医疗文案过审校清单(无诊断/无因果/含转介)。不必 100% 覆盖所有边角文案,但关键合规文案(危机/洞察/隐私)双语必须齐全且合规。
2. X6 无障碍：对照 ACCESSIBILITY_AUDIT_CHECKLIST.md 修关键页面。危机界面(CrisisView)最高优先: VoiceOver 标签/Dynamic Type/对比度/触达44pt。记录表单/洞察卡/报告补 accessibilityLabel。
3. C6 格式扩展：Services/Export/ 加 CSV 导出(结构化记录)+ 可选 FHIR-lite(基础 Observation 映射,标注非正式医疗交换),走 Wave3 AD4 管线。
4. 测试：英文禁词扫描(扩展 InsightEngineTests 扫 en 模板)、CSV 字段完整性、关键文案 key 存在性。
注意：外置文案后务必保证编译——SwiftUI 用 LocalizedStringKey/String(localized:)，别留悬空引用。`,
    { label: 'X5/X6/C6 iOS', phase: '打磨实现' }),

  () => agent(`${COMMON}

【X5 国际化 + X6 无障碍 + C6 格式扩展 — Android】仅改 ${ROOT}/android-app/。与 iOS 对齐。
1. X5：strings.xml(values 中文 + values-en 英文)外置关键文案。InsightTemplates en 字段填全审校。英文医疗文案过审校清单。stringResource() 引用。
2. X6：对照清单修无障碍。CrisisScreen 最高优先: TalkBack contentDescription/字体缩放/对比度/触达48dp。表单/洞察卡/报告补语义。
3. C6：export/ 加 CSV + 可选 FHIR-lite,走 AD4 管线。
4. 测试：英文禁词扫描、CSV 完整性、文案 key 存在性。
注意：外置文案别漏 key、别破坏现有 stringResource 引用,保证编译。`,
    { label: 'X5/X6/C6 Android', phase: '打磨实现' }),
])

log(`打磨实现完成：${polish.filter(Boolean).length}/2`)

// ============ Phase 2: 合规与发布 ============
phase('合规与发布')

const release = await parallel([
  () => agent(`${COMMON}

【合规终审 + 发布文档 + 版本号 1.0 — 文档与版本(可同时碰双端版本号)】
1. 合规终审：跑全量禁词扫描(中英)思路,人工核对所有洞察文案/危机流程/报告措辞过第6.3清单。写 ${ROOT}/docs/COMPLIANCE_SIGNOFF_v1.0.md：逐条记录 R5/R6/R7/R8 + 隐私(默认不联网/健康只读不外传/可全量导出删除/数据来源透明)的核对结果与结论。
2. 发布文档：写 ${ROOT}/docs/RELEASE_NOTES_v1.0.md：0.3.3→1.0 功能总览(睡眠导入/洞察/复查重构/危机/Widget/语音/双语/无障碍/格式扩展)。更新 ${ROOT}/README.md 到 1.0 功能现状。
3. 版本号 1.0：
   - iOS ${ROOT}/ios-app/project.yml：MARKETING_VERSION 改 1.0.0(当前0.3.3), CURRENT_PROJECT_VERSION 递增。
   - Android ${ROOT}/android-app/app/build.gradle.kts：versionName "1.0.0"(当前0.3.3), versionCode 递增(当前1→2)。
4. 写 ${ROOT}/docs/QA_CHECKLIST_v1.0.md：全端集成 QA 清单(五类记录/趋势/洞察/复查/危机/备份/健康导入/语音/Widget/隐私锁/降级)。
只写文档和改版本号,不碰功能代码。`,
    { label: '合规终审+发布文档+版本号', phase: '合规与发布' }),
])

log(`合规与发布文档完成`)

// ============ Phase 3: 门禁验证 ============
phase('门禁验证')

const verify = await parallel([
  () => agent(`Care Cockpit iOS Wave 5/6 终审门禁验证(1.0 RC)。仓库根：${ROOT}，契约 ${C}。
agent 刚做了国际化(中英)、无障碍、CSV/FHIR导出、版本号改 1.0.0。
1. cd "${ROOT}/ios-app" && xcodegen generate && xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -quiet
2. 修复编译/测试失败直到全绿。重点：① 国际化外置后无悬空文案引用、key 齐全；② 英文模板禁词扫描绿(无 because/causes/leads to 等)；③ CSV/FHIR 导出测试绿；④ 版本号 1.0.0 生效；⑤ 无障碍改动不破坏布局。
3. 报告最终测试数 + 修复项 + 确认 MARKETING_VERSION=1.0.0。只管 iOS。`,
    { label: 'iOS 1.0 验证', phase: '门禁验证' }),

  () => agent(`Care Cockpit Android Wave 5/6 终审门禁验证(1.0 RC)。仓库根：${ROOT}，契约 ${C}。
agent 刚做了国际化、无障碍、CSV/FHIR、版本号 1.0.0。
1. cd "${ROOT}/android-app" && ./gradlew :app:testDebugUnitTest 再 ./gradlew :app:assembleDebug
2. 修复直到全绿。重点：① strings.xml values/values-en 无缺 key、stringResource 引用不悬空；② 英文禁词扫描绿；③ CSV/FHIR 测试绿；④ versionName 1.0.0 + versionCode 递增；⑤ 无障碍不破坏。
3. 报告最终测试数 + 修复项 + 确认 versionName=1.0.0。只管 Android。`,
    { label: 'Android 1.0 验证', phase: '门禁验证' }),
])

return {
  wave: '5/6',
  polish: polish.map(r => r ? 'ok' : 'failed'),
  release: release.map(r => r ? 'ok' : 'failed'),
  iosVerify: verify[0],
  androidVerify: verify[1],
}
