# Accessibility Audit Results — iOS (Wave 5 / X6)

> 对照 `ACCESSIBILITY_AUDIT_CHECKLIST.md` 的 iOS 端审计与修复记录。重点页面：危机界面（最高优先）、记录表单、洞察卡、报告。
> 标注：[已修] 本波改动；[已达标] 既有实现已满足；[待人工] 需在模拟器/真机用 VoiceOver、放大字号人工复核。

## 危机界面 CrisisView（最高优先）
- [已修] VoiceOver：grounding 步骤把「序号 + 内容」合并为一句朗读（`accessibilityElement(.combine)` + 合成 `accessibilityLabel`），避免数字与文本割裂。
- [已达标] 急救/拨打/发短信按钮 `minHeight: 60`，远超 44pt 触达；置顶提示 `accessibilityAddTraits(.isHeader)`。
- [已达标] 各分区标题 `sectionTitle` 带 `.isHeader`，VoiceOver 可按标题跳转。
- [已修] 屏显文案经 String Catalog 双语（顶部提示、急救按钮、分区标题、grounding 步骤、急救信息字段名）。
- [待人工] 大字号下按钮文字换行不裁切、深色模式下 error/accent 底色对比度复核。

## 记录表单（ScorePickerView 等共享控件）
- [已修] 评分滑块补 `accessibilityLabel(title)`，VoiceOver 朗读指标名而非仅「滑块」；已有 `accessibilityValue` 与 `accessibilityAdjustableAction` 支持上下滑步进。
- [已达标] Stepper 文案「调整到 N 分」语义清晰；`sensoryFeedback` 提供触觉反馈。
- [待人工] 多行备注输入在键盘弹出时是否被遮挡（表单焦点）需真机滚动验证。

## 洞察卡 InsightCardsView
- [已修] 整卡 `accessibilityElement(.combine)` + 合成 label「分类。内容」，VoiceOver 连读；「和医生聊聊」按钮补 `minHeight: 44` 满足触达，并保留 `accessibilityHint`。
- [已达标] 文字全部来自 InsightTemplates（R5/R6），`fixedSize` 保证大字号不截断。

## 报告 / 多受众导出 MultiAudienceExportView
- [已达标] 预览可滚动长文本；复制/分享按钮为标准 Label 按钮，VoiceOver 可读。
- [已修] 新增结构化导出（CSV / FHIR-lite）按钮为标准 `ShareLink`，带文字标签。
- [待人工] 报告预览（等宽字体）在大字号下的可读性复核。

## 通用项（清单逐条）
- [待人工] Dynamic Type：各表单/列表/复查包预览在最大字号下可滚动、不严重裁切。
- [已达标] 空状态文案中性、不诊断（EmptyStateView / 洞察空态不挂载）。
- [已达标] 错误提示说明发生了什么且强调数据安全（ResultMessage / AppError 文案）。
- [待人工] 深色模式整体对比度、小屏（iPhone SE）底部按钮不遮挡输入。

## 备注
- 自动化测试覆盖：英文文案禁词/诊断词扫描（LocalizationComplianceTests）、洞察模板中英禁词扫描（InsightEngineTests）。
- VoiceOver 实际朗读顺序、对比度比值、Dynamic Type 截断等需人工用辅助技术验证，无法纯单测保证（见 WCAG 说明）。
