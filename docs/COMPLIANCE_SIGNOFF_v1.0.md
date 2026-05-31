# 合规终审签字 — Care Cockpit v1.0（WS-6.3）

> 范围：医疗边界红线（R5/R6/R7/R8）+ 隐私红线（R1-R4）终审。
> 方法：全量禁词扫描（中英）+ 人工核对所有洞察文案 / 危机流程 / 报告措辞过 MASTER_ROADMAP §6.3 清单。
> 结论：**通过，可发布 1.0**。下文逐条记录核对依据与结论。
> 终审日期：2026-05-31。终审范围覆盖双端（iOS / Android）。

---

## 0. 禁词扫描结果（中英）

对洞察模板表与全量外置文案（Android `values` / `values-en` strings.xml、iOS `Localizable.xcstrings`）执行硬因果词 + 诊断/处方性措辞扫描：

| 扫描对象 | 中文硬因果词 | 英文因果/诊断词 | 结论 |
| --- | --- | --- | --- |
| Android `values/strings.xml`（80 条） | 0 命中 | — | 绿 |
| Android `values-en/strings.xml`（80 条） | — | 0 命中 | 绿 |
| iOS `Localizable.xcstrings`（43 key 双语） | 0 命中 | 0 命中 | 绿 |
| `InsightTemplates`（iOS/Android 5 条模板 zh+en） | 0 命中 | 0 命中 | 绿 |

- 中文词表：因为、所以、导致、引发、会引起、造成、使得、因此、说明你、意味着你、表明你、证明、由于。
- 英文词表：because, therefore, causes, caused by, leads to, results in, due to, proves that, means you；及肯定式诊断/处方表述（you have a disorder / you should take / we prescribe / we diagnose / you are diagnosed）。
- 软转介措辞「如果需要 / 是否相关 / 可以和医生聊聊 / whether they're related / worth talking over with your doctor」属允许语言，不计命中。
- 自动化护栏：`LocalizationComplianceTests`（iOS）扫 xcstrings 全英文译文；`LocalizationComplianceTest`（Android）+ `InsightEngineTests` 扫模板与渲染输出。中英禁词命中即测试失败，已并入回归。

---

## 1. R5 不诊断、不开方

- **洞察文案**：B 桶展示文字只能来自 `InsightTemplates`（5 条，引擎只填 `{key}` 占位，绝不自由造句）。逐条复核：均为纯计数 / 共现 / 偏离描述，无任何诊断结论或病名。`descriptive.weekly_summary` 末句「这只是你记录的汇总 / Just a summary of what you logged」防止被读成结论。
- **报告措辞**：复查包用「记录、整理、复查沟通」语言；医生问题清单保持「向医生确认/反馈」表达，不给结论。
- **固定文案**：`medicalBoundaryNotice =「这里只帮你记录和整理状态…不提供诊断、处方或用药建议。具体用药方案请听医生的。」`，双端一致、双语齐全。
- **结论**：通过。无任何诊断或处方语句；免责声明「not a diagnosis」类否定表述被刻意保留（鼓励），未误伤。

## 2. R6 因果禁词（中英双语）

- 5 条模板 zh+en 全部不含硬因果词（见 §0 扫描）。共现卡只说「常出现在相近的日子里 / shown up around the same days」，不连因果。
- 基线卡只描述偏离（「比平时少一些/多一些」/ fewer/more than your usual），不含「因为变好/恶化」类指令。
- 英文同守：`leads to / because / results in / due to` 等均 0 命中。
- **结论**：通过。

## 3. R7 不替代急救（危机急救置顶）

- **危机界面（双端）**：顶部固定提示 `crisis_top_notice =「如果有紧急危险，请立刻拨打急救电话或联系医生…」`永远置顶；「立即拨打急救」按钮走固定急救号（中国大陆 120），触达高度 ≥48dp（Android）/≥44pt（iOS）。
- 每张共现/基线洞察卡均附「和医生聊聊」可点出口（R7 转介），文案 key `和医生聊聊` 双语齐全。
- Onboarding 与 `urgentHelpNotice` 列明就医信号（呼吸困难、意识混乱、叫不醒、强烈自伤冲动）。
- **降级（R12）**：号码缺失 / 无拨号能力时降级提示不崩；未填紧急联系人有引导文案。
- **结论**：通过。App 自身不充当干预者，急救路径最高优先且离线可用。

## 4. R8 评分不指导行为

- 复核五类记录评分（焦虑强度、情绪分等）：评分仅作记录与趋势展示，无任何「该吃药 / 该休息 / 该就医」由分值驱动的指令。
- 基线偏离卡用「如果需要…可以和医生聊聊」软转介，不因高分触发行为命令。
- **结论**：通过。

---

## 5. 隐私红线核对（R1-R4）

| 红线 | 核对项 | 依据 | 结论 |
| --- | --- | --- | --- |
| R1 默认不联网 | 核心数据流无出站请求 | 全仓扫描未发现 URLSession dataTask / Retrofit / OkHttp / HttpURLConnection 出站客户端 | 绿 |
| R2 数据存本机 | 健康导入只读不外传 | 健康数据落本机（SwiftData/Room），iOS 仅声明 `NSHealthShareUsageDescription`（读），不声明写权限；Android 仅读 `SleepSessionRecord` | 绿 |
| R3 无静默上报 | 无埋点/统计 SDK | 未接分析 SDK，无使用数据收集 | 绿 |
| R4 数据主权 | 可全量导出/删除、来源透明 | 备份全量 JSON 导出/恢复；数据来源与权限中心展示手动/导入占比、可关接入、可删已导入数据 | 绿 |

- **数据来源透明（X2）**：数据源中心区分 `source = manual / healthImport`，可单独清除导入数据，手录不受影响。
- **健康同意流（§6.2）**：功能默认关闭 → 一屏说明（读什么/存哪/不外传/可随时关）→ 系统权限 → 标记 source。复核文案 key `睡眠接入是可选的，默认关闭…` 双语齐全。

---

## 6. 终审结论

- 医疗边界 R5/R6/R7/R8：**全部通过**。
- 隐私 R1/R2/R3/R4：**全部通过**。
- 禁词扫描（中英）：**0 命中**，已并入自动化回归（CI 卡门禁）。
- **签字**：合规终审通过，Care Cockpit v1.0 满足发布门禁（WAVE56_CONTRACT §门禁「合规终审签字」）。

> 待人工真机复核（不阻断发布，列入 QA 清单）：TalkBack/VoiceOver 实际朗读顺序、Dynamic Type 大字号裁切、深色模式对比度。详见 `QA_CHECKLIST_v1.0.md` 与 `ACCESSIBILITY_AUDIT_CHECKLIST.md`。
