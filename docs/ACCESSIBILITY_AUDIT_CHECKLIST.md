# Accessibility Audit Checklist

- [ ] Dynamic Type：大字号下表单、按钮、列表、复查包预览可滚动且不严重裁切。
- [ ] VoiceOver：主要按钮有明确动词，图标按钮有可理解 label。
- [ ] 深色模式：文字、卡片、校验提示、图表颜色对比可读。
- [ ] 小屏设备：iPhone SE 尺寸下页面可滚动，底部按钮不遮挡输入。
- [ ] 长文本：复查包、周回顾、安全计划均可滚动阅读。
- [ ] 表单焦点：多行输入不被键盘长期遮挡。
- [ ] 空状态：不使用羞辱性或诊断性文案。
- [ ] 错误提示：说明发生了什么，以及数据是否保持安全。

## Android 审计结果（WS-5.2 / X6）

> 最高优先：危机界面（紧急时刻可用性）。以下为 Compose 端已落地的无障碍处理，TalkBack/字体缩放需在真机或模拟器人工复核。

- 危机界面 CrisisScreen：
  - 顶部急救提示加「紧急提示」语义前缀（contentDescription），TalkBack 先读出这是要点。
  - 「立即拨打急救」按钮设单一清晰动词 contentDescription（cd_call_emergency_button），装饰图标 clearAndSetSemantics 不参与朗读；触达高度 72dp（≥48dp）。
  - 各分区标题用 semantics{heading()}，TalkBack 可按标题跳转；所有出口按钮 heightIn(min=48dp)。
  - 号码缺失、无拨号能力均降级提示，不崩（R12）。
- 评分滑块 ScorePickerView（五类表单共用）：Slider 带 contentDescription=标题 + stateDescription=「N 分」，TalkBack 能读出"哪一项 + 当前分值"。
- 启动引导 OnboardingScreen：页标题 heading() 语义；装饰图标不朗读。
- 自我洞察 InsightCardsScreen：分区标题 heading()；「和医生聊聊」出口按钮文字即名称，图标不朗读。
- 共用组件 SafetyBanner / EmptyStateView：装饰图标 contentDescription=null（文字承载语义），符合 Compose 装饰图标规范。
- 文案外置 strings.xml（values + values-en），危机/隐私/洞察/报告/引导核心文案双语；英文医疗文案过禁词与越界措辞扫描（LocalizationComplianceTest）。

待人工复核项（无法自动化）：Dynamic Type 大字号裁切、深色模式对比度、TalkBack 实际朗读顺序、小屏（≈SE 等价）底部按钮遮挡。
