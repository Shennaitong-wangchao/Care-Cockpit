# Wave 3 契约（三桶并行：给自己看 / 给他人看 / 危机时刻）

> 依赖 Wave 2 已落地：InsightEngine 纯函数 + InsightCard + InsightTemplates（双端对拍一致）。
> 红线：R5 不诊断 / R6 禁因果（B 桶文案只来自模板表）/ R7 危机置顶急救 / R8 评分不驱动行为 / R9 双端对齐 / R12 降级。
> 三桶互不依赖，可并行。每个功能尽量自包含、少改共享文件，降低合并冲突。

## 通用约束
- 复用 Wave 0 设计 token（iOS DesignTokens/Spacing，Android Spacing/Radii）。
- 新页面都要接进导航（iOS MainTabView/对应入口；Android Routes + NavHost）。
- 新增/改动逻辑配单测；UI 逻辑尽量下沉到可测的 ViewModel/Service。
- 所有 B 桶展示文字过 InsightTemplates，UI 上共现/基线卡带「和医生聊聊」出口。

---

## 3a 给自己看（B1–B7）

### B1 叠合时间轴（iOS Views/Trends/OverlayTimelineView + Android ui/trends/OverlayTimeline）
- 单一时间轴叠放：睡眠条 / 发作点 / 用药点 / 每日状态色带，可切 7/14/30 天。
- 复用现有趋势自绘能力（iOS Swift Charts 或现有 Canvas；Android 现有 TrendChartPrimitives）。
- 纯展示，不连因果。数据聚合走 TrendAggregator + SleepSessionAggregator。

### B2 共现提示（**高合规审查**）
- 消费 InsightEngine 输出的 `cooccurrence.*` / `baseline.*` 卡片，按 InsightTemplates 渲染。
- 卡片 UI：描述文字 + 醒目「和医生聊聊」出口。绝不加任何因果/建议措辞。
- 放在趋势页或 Dashboard 的「洞察」区块。无卡片时不显示该区块（不硬凑）。

### B3 可读状态概览
- 消费 `descriptive.weekly_summary` 卡片，做成一段可读周览文字 + 关键数字。

### B4 趋势升级
- 现有趋势图加：自定义区间（DateRange 已有）、维度叠加对比（如睡眠 vs 焦虑双轴）。不新增数据模型。

### B5 个人基线与偏离
- 消费 `baseline.*` 卡片，UI 呈现「这周比平时安静/吵」，纯描述。

### B6 标签与自由探索
- 利用 Wave 0 已加的 `tags` 字段：记录表单加标签输入（复用 MultiSelectChipGroup），列表/趋势按标签筛选。
- 标签是用户自由文本，不预设语义。

### B7 里程碑与回顾
- 消费 `descriptive.streak` 卡片 + 非评判式回顾（「这月发作比上月少 N 次」纯计数）。
- 里程碑展示一次即可（避免重复打扰），可用 featureFlags 或本地标记。

---

## 3b 给他人看（C1–C7）

### C1 复查包结构重构 + AD4 导出管线插件化
- 报告重构为临床摘要结构：主诉摘要 → 时间线 → 用药沟通表 → 趋势图 → 问诊清单 → 安全提示。
- 重构 ReportGenerator 为插件化管线（选数据 → 脱敏 → 排版 → 渲染），新增 section 只加配置。双端 ReportGenerator 同构。
- **保持现有报告测试通过**，新结构作为增强（可加开关）。

### C2 临床友好可视化
- 医生 30 秒视图：发作频率热力、用药变更时间线、睡眠-状态对照缩略图。复用趋势自绘。

### C3 问诊清单生成
- 新模型 `QuestionListItem`（来源记录引用、问题文案、是否勾选）。按近期记录用**模板化**问题（不自由生成医疗结论），用户可勾选带进复查。
- 问题文案守 R5/R6（如「最近发作较多的几天，想问医生是否需要调整」属转介，不是诊断）。

### C4 多受众导出 + 脱敏档位
- 新模型 `ExportProfile`（受众：医生/家长/自己；脱敏档位；包含数据类型）。
- 复用现有 ExportRedactionOptions + SafetyTextPolicy。三档导出走同一 AD4 管线。

### C5 复查时间线
- 用药变更（DoseChange 已有）、发作、复查节点的纵向时间线视图。

### C7 复查前准备流程
- 复查前提醒（复用通知）+ 引导整理材料的简单 checklist。

---

## 3c 危机时刻（D1–D6）

### D1 一键求助 + D4 极简危机界面
- 一屏直达：安全计划卡 + 紧急联系人快拨 + 急救号码 + grounding 引导。
- 大字、高对比、最少选项。**「立即联系医生/急救」永远置顶**（R7）。
- 入口：Dashboard 显著位置 + 可选 tab。

### D3 紧急联系人快拨
- 一键电话/短信（iOS tel:/sms: URL；Android Intent.ACTION_DIAL/SENDTO），预填求助文案。
- 复用 AppSettings.emergencyContactName/Phone。号码缺失时引导去填，不崩。

### D5 安全计划增强
- 现有 SafetyPlanDTO 扩展为多卡片：新模型 `SafetyCard`（标题、内容、触发场景标签、排序）。
- 随手编辑、按触发场景分组。**备份需含 SafetyCard**（向后兼容，旧备份无则用现有单计划迁移）。

### D6 离线急救信息卡
- 新模型 `EmergencyInfoCard`（病史、过敏、当前用药、紧急联系人），完全本地。
- 锁屏可见档位用户自选（D2 Widget 留 Wave 4，本波先做 App 内离线卡）。

---

## 新增模型的备份兼容（R10）
C3/C4/D5/D6 的新模型（QuestionListItem 可不进备份，按需；ExportProfile/SafetyCard/EmergencyInfoCard **进备份**）：
- 加进 `CareCockpitBackupDTO` 对应可选数组/字段，解码缺失即空（兼容 v5 及更早）。
- 抬 backupVersion 5→6、schemaVersion 4→5；Android Room MIGRATION_2_3。
- 双端逐字段对齐，配兼容测试。

## 门禁（Wave 3 → 4）
- [ ] 三桶核心流程双端行为对齐
- [ ] B 桶所有文案过模板表 + 禁词扫描绿
- [ ] D 桶危机流程「急救置顶」+ 降级（无号码不崩）
- [ ] 新模型进备份且向后兼容（兼容测试绿）
- [ ] 双端构建+测试全绿
