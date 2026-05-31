export const meta = {
  name: 'carecockpit-wave2',
  description: 'Care Cockpit Wave 2 洞察规格：InsightEngine 纯函数双端实现+对拍测试',
  phases: [
    { title: '引擎实现', detail: 'iOS+Android 各实现 InsightEngine + 模板渲染 + 期望fixture' },
    { title: '对拍+门禁', detail: '生成 insight_expected.json，双端对拍一致 + 禁词扫描 + 构建测试' },
  ],
}

const ROOT = '/Users/shennaitong/Documents/Care Cockpit'
const SPEC = `${ROOT}/docs/INSIGHT_SPEC.md`
const TPL = `${ROOT}/docs/INSIGHT_TEMPLATES.md`

const COMMON = `你在为 Care Cockpit 实现 Wave 2 洞察引擎。仓库根：${ROOT}
**先完整阅读**：${SPEC}（确定性规则规格）、${TPL}（文案模板表+禁词）、${ROOT}/docs/MASTER_ROADMAP.md 第 2 节红线。
铁律：R5 不诊断不开方 / R6 禁因果词（输出只能来自模板表，引擎绝不自由造句）/ R7 含转介出口 / R8 评分不驱动行为 / R9 两端对同输入输出逐字段一致。
InsightEngine 必须是纯函数：输入记录快照+today+zone，输出 [InsightCard]，无 IO 无副作用无平台依赖。归日复用现有 SleepSessionAggregator。
重要：本阶段只编辑/新建文件，不跑完整构建（验证 agent 统一跑）。中文注释，英文标识符。
完成返回：文件清单 + 实现要点 + 注意事项。`

phase('引擎实现')

const edits = await parallel([
  () => agent(`${COMMON}

【iOS InsightEngine + 模板渲染】仅改 ${ROOT}/ios-app/。
1. 新建 Services/Insight/InsightModels.swift：InsightInput、InsightCard、InsightCategory（按 SPEC §2/§3）。
2. 新建 Services/Insight/InsightEngine.swift：enum 静态 generate(_ input:) -> [InsightCard]，实现 R-COOC-1 / R-BASE-1 / R-DESC-1 / R-DESC-2（SPEC §4），排序去重（§5），取整格式化（§6）严格按规格。
3. 新建 Services/Insight/InsightTemplates.swift：模板表（templateId -> 各语言文案，本期填 zh，en 预留），render(card) -> String? 做 {key} 替换；找不到模板返回 nil。禁词不出现在模板里。
4. 测试 CareCockpitTests/InsightEngineTests.swift：① 各规则命中/不命中边界用例；② 禁词扫描所有模板渲染输出（命中 SPEC §7/§禁词表即 fail）；③ 读 docs/fixtures/records_sample.json（若存在）跑引擎。把 records_sample.json 复制进测试 bundle 资源或内联。
不要碰 UI（Wave 3 才接 B 桶界面）。`,
    { label: 'iOS InsightEngine', phase: '引擎实现' }),

  () => agent(`${COMMON}

【Android InsightEngine + 模板渲染】仅改 ${ROOT}/android-app/。
1. 新建 domain/insight/InsightModels.kt：InsightInput / InsightCard / InsightCategory（与 iOS 同字段同语义）。
2. 新建 domain/insight/InsightEngine.kt：object generate(input): List<InsightCard>，逐条实现 SPEC §4 规则，排序去重§5、取整§6 与 iOS 完全一致（注意 half-up 取整、中位数算法、乘法阈值比较，避免浮点漂移——可用与 iOS 相同的运算顺序）。归日复用 SleepSessionAggregator。
3. 新建 domain/insight/InsightTemplates.kt：模板表 + render(card): String?，{key} 替换。
4. 测试 app/src/test/InsightEngineTest.kt：与 iOS 对齐的规则边界用例 + 禁词扫描 + 读 app/src/test/resources/fixtures/records_sample.json。
不要碰 UI。`,
    { label: 'Android InsightEngine', phase: '引擎实现' }),
])

log(`引擎实现完成：${edits.filter(Boolean).length}/2`)

phase('对拍+门禁')

// 先让 iOS 生成期望 fixture，再让两端都对它断言。串行保证 expected 先生成。
const iosVerify = await agent(`Care Cockpit iOS Wave 2 验证 + 生成对拍期望。仓库根：${ROOT}，规格 ${SPEC}。
1. cd "${ROOT}/ios-app" && xcodegen generate && xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -quiet
2. 修复编译/测试错误直到全绿（守规格与红线）。
3. 用 InsightEngine 对 docs/fixtures/records_sample.json 跑一遍，把输出的 [InsightCard]（按 SPEC §5 排序后）序列化写到 ${ROOT}/docs/fixtures/insight_expected.json（稳定字段顺序，UUID/时间用规格口径）。这是双端对拍的期望文件。加一个 iOS 测试断言引擎输出 == 该 fixture。
4. 报告测试结果、insight_expected.json 是否生成、修复项。只管 iOS。`,
  { label: 'iOS 验证+生成期望', phase: '对拍+门禁' })

const androidVerify = await agent(`Care Cockpit Android Wave 2 验证 + 对拍。仓库根：${ROOT}，规格 ${SPEC}。
前置：iOS 已生成 ${ROOT}/docs/fixtures/insight_expected.json（双端对拍期望）。
1. 复制 insight_expected.json 到 app/src/test/resources/fixtures/。
2. cd "${ROOT}/android-app" && ./gradlew :app:testDebugUnitTest（加一个测试：Android InsightEngine 对 records_sample.json 的输出 == insight_expected.json，逐字段断言）再 ./gradlew :app:assembleDebug。
3. 若 Android 输出与 iOS 期望不一致，**优先怀疑取整/排序/阈值实现差异**，对照 SPEC §5/§6 修 Android（除非确认 iOS 实现违背规格才反向修）。修到对拍一致 + 全绿。
4. 报告测试结果、对拍是否一致、修复项。只管 Android。`,
  { label: 'Android 验证+对拍', phase: '对拍+门禁' })

return { wave: 2, edits: edits.map(r => r ? 'ok' : 'failed'), iosVerify, androidVerify }
