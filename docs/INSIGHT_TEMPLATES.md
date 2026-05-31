# INSIGHT_TEMPLATES — 洞察文案模板表（医疗合规核心，双端共用）

> B 桶所有展示文字**只能**来自本表。引擎只填占位，不自由造句（R5）。
> 每条模板已过 MASTER_ROADMAP.md 第 6.3 审校清单。改文案只改本表，两端同步渲染。
> 占位符用 `{key}`，与 INSIGHT_SPEC.md 的 `params` 键一一对应。

## 模板表（zh-Hans 为本期主文案，en 为 Wave 5 双语预留）

### cooccurrence.sleep_anxiety （共现，最高合规风险）
- **zh**：`你的发作记录和睡眠较短的夜晚，常出现在相近的日子里（{nights} 次）。是否相关，可以和医生聊聊。`
- **en**：`Your episode notes and shorter-sleep nights have shown up around the same days ({nights} times). Whether they're related is worth talking over with your doctor.`
- 审校：无诊断✓ 无用药暗示✓ 无因果词（只说"常出现在相近的日子"）✓ 含转介出口✓ 不驱动行为✓

### baseline.calmer_week （基线偏离·更安静）
- **zh**：`这一周你记录的发作次数（{n} 次），比你近 30 天的平时要少一些。`
- **en**：`This week you logged fewer episodes ({n}) than your usual over the past 30 days.`
- 审校：纯描述偏离，无"因为变好/继续保持"类指令✓ 无因果✓

### baseline.busier_week （基线偏离·更吵）
- **zh**：`这一周你记录的发作次数（{n} 次），比你近 30 天的平时要多一些。如果需要，可以和医生聊聊最近的状态。`
- **en**：`This week you logged more episodes ({n}) than your usual over the past 30 days. If it helps, you can share how you've been with your doctor.`
- 审校：不说"恶化/该就医了"（不诊断、不指令），用"如果需要…可以聊聊"软转介✓ 无因果✓

### descriptive.weekly_summary （描述性周览）
- **zh**：`本周：发作 {n} 次，平均每天睡眠约 {h} 小时，用药记录 {m} 次。这只是你记录的汇总。`
- **en**：`This week: {n} episodes, about {h} hours of sleep a day on average, {m} medication entries. Just a summary of what you logged.`
- 审校：纯计数，无评价✓ 末句强调"只是汇总"防止被读成结论✓

### descriptive.streak （连续记录里程碑·非评判）
- **zh**：`你已经连续记录 {days} 天了。记录这件事本身就不容易，谢谢你坚持照顾自己。`
- **en**：`You've logged {days} days in a row. Keeping a record isn't easy — thank you for looking after yourself.`
- 审校：鼓励记录行为本身，不评价健康状况、不暗示"所以你会好"✓

## 禁词表（R6，随测试扫描；命中任一即合规测试失败）
因为、所以、导致、引发、会引起、造成、使得、因此、说明你、意味着你、表明你、证明、因为…才、由于…所以
（英文对应：because, therefore, causes, leads to, results in, due to, proves that, means you）

> 例外：转介句中的「如果需要」「是否相关」「可以和医生聊聊」是允许的软措辞，不构成因果。扫描规则只匹配上面的硬因果词，不误伤这些。

## 渲染契约
- 展示层按 `card.templateId` 取本表对应语言条目，用 `card.params` 做 `{key}` 字符串替换。
- 找不到模板 → 不显示该卡（绝不显示 raw templateId 或半渲染文本）。
- 每张共现/基线卡在 UI 上都要附带「和医生聊聊」的可点出口或同义按钮（R7）。
