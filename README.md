# Care Cockpit

Care Cockpit 是一个本地优先、隐私优先的个人状态记录与复查辅助工具。它用于记录焦虑/惊恐发作、用药、睡眠、精力、学习启动困难等状态，并在复查前整理成可复制、可分享的摘要。

## 它不是什么

Care Cockpit 不提供诊断、处方、加药、减药、停药建议，也不替代医生、咨询师或急救服务。所有用药和治疗方案调整请咨询医生。

## 当前版本 v0.2

- 首启免责声明 Onboarding
- 今日状态仪表盘与快速记录
- 焦虑/惊恐发作、用药、每日状态、学习启动摩擦的新增、列表、详情、编辑、删除
- 复查报告 Markdown 生成、复制、文本分享、Markdown 文件导出、PDF 文件导出
- 趋势图：每日状态、焦虑发作、用药、学习启动摩擦
- 本地版本化 JSON 备份导出与备份导入
- 导入支持合并导入与替换导入，替换前二次确认
- 设置页紧急联系人、医生备注、JSON 导出、清空数据
- LocalAuthentication 隐私锁，支持 Face ID、Touch ID 或设备密码
- 后台和 App Switcher 隐私遮罩
- 示例数据添加与清除
- XCTest 覆盖报告、趋势、备份和表单校验

## 隐私说明

当前版本所有数据仅保存在本机，不联网、不登录、不上传、不统计，不接广告、不接 AI API、不接 HealthKit。

备份文件包含个人健康与状态记录，请只保存到可信位置。分享备份文件前，请确认接收方和保存位置安全。

## 医疗安全边界

本 App 只记录事实，辅助复查沟通，不进行医学判断。如果出现呼吸困难、意识混乱、叫不醒、胸痛明显、强烈自伤冲动等情况，请立即联系家人、医生或急救。

## 本地备份

设置页的“数据备份与恢复”支持导出完整备份文件。备份格式为版本化 JSON，包含所有本地记录和设置摘要。

导入备份前会先解析和校验文件，并展示预览。导入模式包括：

- 合并导入：保留当前本机数据，只导入备份中不存在的数据。
- 替换导入：清空当前本机记录后导入备份数据，执行前会二次确认。

## 运行方式

```bash
cd "/Users/shennaitong/Documents/Care Cockpit"
xcodegen generate
xcodebuild -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'generic/platform=iOS Simulator' build
```

也可以在 Xcode 中打开 `CareCockpit.xcodeproj`，选择 iOS 17+ 模拟器运行。

## 测试方式

```bash
cd "/Users/shennaitong/Documents/Care Cockpit"
xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17'
```

如果本机没有 iPhone 17 模拟器，可使用 `xcrun simctl list devices available` 查看可用的 iOS 17+ 模拟器后替换 destination。

## Roadmap

- v0.2.x：继续打磨备份导入体验、表单可用性、趋势图可读性
- v0.3：更细的复查摘要筛选和本地数据管理
- 暂不计划：账号系统、云同步、AI 聊天、HealthKit 读取、Apple Watch、推送通知、家长远程查看、服务器后端

## 免责声明

Care Cockpit 不提供诊断、处方、加药、减药、停药建议。以上记录和报告仅供个人整理与复查沟通参考，不能替代医生判断。所有用药和治疗方案调整请咨询医生。
