# Wave 5/6 契约（打磨收口 + 发布候选）

> 依赖 Wave 0-4 全部落地。这是 1.0 RC 前的最后两波。
> 红线全程适用，尤其 X5 国际化的医疗措辞双语审校（R5/R6 双语都要守）、X6 无障碍达标。

## Wave 5 打磨

### WS-5.1 X5 国际化全量 + 医疗双语审校
- 文案外置：iOS 用 String Catalog (.xcstrings) / Localizable；Android 用 strings.xml（values + values-en）。
- 中英双语。**医疗/危机/洞察文案双语都要过第 6.3 审校清单**：英文同样不得出现诊断、用药建议、因果词（because/causes/leads to 等）。
- InsightTemplates 的 en 字段(Wave 2 已预留)填全并审校。
- 不漏：Onboarding、隐私叙事、危机界面、报告、洞察卡、安全计划。
- 测试：禁词扫描扩展到英文模板；关键文案 key 存在性测试。

### WS-5.2 X6 无障碍达标（双端审计 + 修复）
- 对照 `docs/ACCESSIBILITY_AUDIT_CHECKLIST.md`。
- iOS：VoiceOver 标签/值/提示、Dynamic Type 支持、对比度、最小触达 44pt、`accessibilityElement` 分组。
- Android：TalkBack contentDescription、字体缩放、对比度、最小触达 48dp、语义树。
- 重点页面：危机界面(D)、记录表单、洞察卡、报告。危机界面无障碍是最高优先(紧急时刻)。
- 修复发现的问题，记录审计结果到 docs。

### WS-5.3 C6 导出格式扩展
- 现有 Markdown/PDF 基础上加 CSV（结构化记录导出）+ 可选 FHIR-lite（基础 Observation 资源映射，标注非正式医疗数据交换）。
- 走 Wave 3 的 AD4 插件化导出管线，加格式不改主干。
- 测试：CSV 字段完整性、FHIR-lite 结构有效性。

### WS-5.4 全端集成 QA
- 写 `docs/QA_CHECKLIST_v1.0.md`：覆盖五类记录 CRUD、趋势、洞察、复查包、危机、备份导入导出、健康导入、语音、Widget、隐私锁、降级路径。
- 双端跑一遍核心流程（能自动化的自动化，UI 的列清单人工）。

## Wave 6 发布候选

### WS-6.1 双端回归测试
- 全量单测绿 + 关键路径冒烟。备份 v6 ↔ v1 全版本兼容矩阵测试。
- 双端对拍(InsightEngine/备份/脱敏)最终一致性确认。

### WS-6.2 商店素材 + 发布文档
- `docs/RELEASE_NOTES_v1.0.md`：从 0.3.3 到 1.0 的功能总览（睡眠导入、洞察、复查重构、危机、Widget、语音、双语、无障碍）。
- 隐私政策更新（数据主权叙事）、商店描述双语。
- 版本号：iOS MARKETING_VERSION 1.0.0；Android versionName 1.0.0 / versionCode 递增。

### WS-6.3 合规终审（医疗边界 + 隐私）
- 跑全量禁词扫描（中英）。
- 人工核对清单：所有洞察文案、危机流程、报告措辞过第 6.3 清单。
- 隐私核对：默认不联网、健康导入只读不外传、可全量导出/删除、数据来源透明（X2）。
- 写 `docs/COMPLIANCE_SIGNOFF_v1.0.md` 记录终审结果。

### WS-6.4 1.0 RC 打包
- iOS：archive 能跑通(或 simulator release build)；Android：assembleRelease(无签名或 debug 签名)产出。
- 双端构建+测试最终全绿。

## 门禁（Wave 5→6→发布）
- [ ] 无障碍审计清单全过
- [ ] 国际化双语审校签字（中英禁词都绿）
- [ ] 导出格式扩展测试绿
- [ ] 备份全版本兼容矩阵绿
- [ ] 合规终审签字（COMPLIANCE_SIGNOFF）
- [ ] 双端 1.0 构建+测试全绿
