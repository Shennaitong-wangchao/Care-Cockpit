# QA Checklist v0.3.1

## 睡眠记录

- [ ] Records 首页出现“睡眠记录”入口。
- [ ] 可新增、编辑、删除睡眠记录。
- [ ] 列表按开始时间倒序显示。
- [ ] 表单支持开始时间、结束时间、睡眠类型、睡眠质量、醒后精力、醒后情绪、入睡前状态、醒来后状态、关联用药/焦虑/身体不适和备注。
- [ ] “记录一次午睡”“记录一次白天补觉”“记录一次药后睡眠”只预填类型，不自动保存。
- [ ] 结束时间早于开始时间时给出温和错误。
- [ ] 页面不出现睡眠疾病诊断或用药建议。

## DailyCheckIn 兼容

- [ ] 今日状态仍可填写昨夜大致睡眠。
- [ ] 今日状态睡眠区域提示“更详细的夜间睡眠、午睡和白天补觉，请在睡眠记录中填写。”
- [ ] 旧 DailyCheckIn 记录可继续展示和编辑。

## Dashboard

- [ ] 首页显示睡眠卡片。
- [ ] 有今日 SleepSession 时显示今日睡眠总时长、今日白天睡眠时长、最近一次睡眠。
- [ ] 无今日 SleepSession 时显示空状态：“今天还没有睡眠片段记录。夜间睡眠、午睡和补觉都可以记在这里。”
- [ ] 睡眠卡片只展示事实，不评价睡多或睡少。

## 趋势与复查包

- [ ] 趋势页出现睡眠趋势。
- [ ] 最近 7/14/30 天都能显示每日总睡眠、白天睡眠、片段数量、睡眠质量和醒后精力。
- [ ] 无 SleepSession 时睡眠时长可回退 DailyCheckIn 的旧 sleepHours。
- [ ] 复查包包含“睡眠与恢复”板块。
- [ ] 复查问题清单使用“可向医生确认/反馈”表达。
- [ ] 报告不包含“睡眠障碍”“建议服药”“病情加重”等禁用表达。

## 备份恢复与示例数据

- [ ] 新备份 JSON 包含 `sleepSessions` 和 `recordCounts.sleepSessions`。
- [ ] 旧备份缺少 `sleepSessions` 时可正常导入。
- [ ] 合并导入 SleepSession 时跳过重复记录。
- [ ] 替换导入会包含 SleepSession。
- [ ] 添加示例数据会增加夜间睡眠、午睡、药后睡眠、焦虑后恢复性睡眠。
- [ ] 清除示例数据能删除示例 SleepSession，不影响真实记录。

## 验证命令

```bash
xcodegen generate
xcodebuild -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'generic/platform=iOS Simulator' build
xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17'
```
