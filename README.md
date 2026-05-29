# Care Cockpit

Care Cockpit 是一个 local-first、privacy-first 的个人状态记录与复查沟通工具。它帮助用户记录焦虑/惊恐发作、用药情况、睡眠片段、每日状态、学习启动摩擦、近期趋势，并生成适合给医生、家长或自己复盘的材料。

## 截图占位

当前仓库暂未提交真实截图。建议后续补充：

- `docs/images/dashboard.png`：今日状态仪表盘
- `docs/images/records.png`：四类记录列表
- `docs/images/doctor-visit-packet.png`：复查包预览
- `docs/images/settings.png`：隐私、备份、安全计划与提醒设置

## 功能列表

- iOS 17+，SwiftUI，SwiftData，本地存储
- 首启 Onboarding 与医疗边界说明
- 今日状态仪表盘和快捷记录
- 焦虑/惊恐发作、用药、睡眠、每日状态、学习启动摩擦五类记录
- 五类记录新增、列表、详情、编辑、删除
- 独立睡眠记录：夜间睡眠、午睡、白天补觉、药后睡眠、焦虑后恢复和身体不适休息
- Swift Charts 趋势图，支持最近 7/14/30 天，包含每日总睡眠、白天睡眠、睡眠片段数量、睡眠质量和醒后精力
- v0.3 复查包：Markdown/PDF 导出、用药沟通表、时间线、复查问题清单
- 周回顾：最近 7 天状态观察，不评价用户表现
- 安全计划：用户自定义应急信息卡，支持复制和分享
- 本地提醒：每日记录、每周回顾、复查前准备，默认关闭
- 分享前脱敏：隐藏药名、剂量、备注、精确时间、紧急电话
- 本地 JSON 备份/恢复，含 metadata、预检、合并去重、替换导入二次确认
- 示例数据添加与清除
- LocalAuthentication 隐私锁和后台隐私遮罩
- XCTest 覆盖备份、复查包、周回顾、安全计划、提醒、脱敏和医疗边界

## 隐私设计

Care Cockpit 默认不联网、不登录、不上传、不接 AI、不接云同步、不读取 HealthKit。所有核心数据保存在本机。

备份文件是完整恢复用途文件，不是脱敏分享文件。备份包含个人状态、用药和复查相关记录，请只保存到可信位置。

## 医疗边界

Care Cockpit 不是医疗诊断工具，不提供处方，不建议加药、减药或停药，不根据任何评分建议服药，也不替代医生、咨询师或急救服务。

所有医学相关内容都使用记录、整理、复查沟通和风险提示语言。用药方案请以医生判断为准。如出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请立即联系家人、医生或急救。

## 数据模型概览

- `DailyCheckIn`：每日情绪、焦虑、精力、昨夜大致睡眠、启动困难和备注
- `SleepSession`：独立睡眠片段，支持夜间睡眠、午睡、白天补觉、药后睡眠、焦虑后恢复、身体不适休息和备注
- `AnxietyEpisode`：焦虑/惊恐发作时间、强度、症状、触发因素、应对方式和备注
- `MedicationLog`：用药时间、药名、剂量文本、原因、镇静程度、持续时间、副作用和备注
- `StudyFrictionLog`：学习任务、摩擦类型、最小动作、是否完成和备注
- `AppSettings`：Onboarding 接受状态、紧急联系人、医生备注、隐私锁开关
- `SafetyPlanDTO`：安全计划，使用本地 `UserDefaults` 编码保存，避免破坏 SwiftData 迁移
- `ReminderSettingsDTO`：本地提醒设置，默认关闭，使用本地 `UserDefaults` 编码保存

## 本地备份

v0.3.1 备份格式包含：

- `metadata`：应用名、备份版本、导出时间、schema 版本、Build、设备名、记录数量
- 五类 SwiftData 记录 DTO，保留 stable `UUID`，包含 `sleepSessions`
- App 设置、安全计划、提醒设置
- 旧备份没有 `sleepSessions` 时可正常导入，按空数组处理

导入流程：

- 先 decode 和 validate
- 展示导入预检：版本、导出时间、记录数量、是否包含设置、是否包含示例数据、可能重复数量
- 合并导入按 stable id 和保守 key 去重
- 替换导入先预检成功，再删除现有记录
- 导入失败时现有数据保持不变

## 复查包说明

复查包输出 Markdown 和 PDF，内容包括：

- 首页摘要、数据范围、安全声明、隐私声明
- 状态概览和趋势摘要
- 睡眠与恢复：睡眠片段数量、平均每日睡眠、白天睡眠、药后睡眠、焦虑后恢复、常见入睡前/醒后状态
- 用药沟通表
- 焦虑发作时间线
- 学习启动摩擦摘要
- 可向医生确认/反馈的问题清单

PDF 以黑白打印为优先，每页页脚显示“个人记录，仅供复查沟通参考”。

## 开发环境

- Xcode 17+
- iOS Simulator，iOS 17+
- XcodeGen

## Build/Test

```bash
cd "/Users/shennaitong/Documents/Care Cockpit"
xcodegen generate
xcodebuild -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'generic/platform=iOS Simulator' build
xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17'
```

如果本机没有 iPhone 17 模拟器，可用 `xcrun simctl list devices available` 查看可用 iOS 17+ 模拟器后替换 destination。

## Roadmap

- v0.3.x：复查包视觉排版、PDF 分页细节、睡眠记录手动 QA、可访问性抽查
- v0.4：更完整的本地数据管理、导出模板、手动复查日期管理
- 暂不计划：账号系统、云同步、AI 聊天、HealthKit、Apple Watch、远程查看、服务器后端、自动诊断、自动用药建议

## Changelog

- v0.3.1：独立睡眠记录模块、睡眠趋势、睡眠与恢复复查板块、备份恢复兼容 sleepSessions、测试扩展到 68 个
- v0.3.0：复查包、周回顾、安全计划、本地提醒、分享前脱敏、备份导入硬化、测试扩展到 57 个
- v0.2.0：备份恢复、趋势图、隐私锁、后台隐私遮罩、表单校验、README、QA checklist
- v0.1.x：MVP 记录流、首启说明、基础报告
