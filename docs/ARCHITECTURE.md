# Architecture

## 目录

```text
CareCockpit/
  Core/              通用常量、日期范围、错误、医疗边界、脱敏选项
  DTO/               备份 DTO
  Models/            SwiftData Model
  Services/          备份、报告、趋势、导出、校验、隐私、示例数据、周回顾、提醒、安全计划
  Views/             SwiftUI 页面
  Components/        可复用 UI 组件
  PreviewSupport/    Preview 示例数据
  Assets.xcassets/   AppIcon 与颜色资源
```

## 数据流

SwiftUI View 通过 `@Query` 读取 SwiftData 模型，并把数组传给纯服务生成报告、趋势、备份和周回顾。服务层尽量保持无 UI 依赖，方便 XCTest 覆盖。

## SwiftData

v0.3 没有新增 SwiftData 字段，避免破坏 v0.2 数据迁移。四类记录和 `AppSettings` 继续保留 stable `UUID id`。

## UserDefaults

安全计划和提醒设置使用 Codable DTO 存入 UserDefaults：

- `SafetyPlanDTO`
- `ReminderSettingsDTO`

这样可以快速提供 v0.3 能力，同时降低 SwiftData schema 变更风险。

## 备份恢复

备份使用版本化 JSON：

- 顶层保留 v0.2 字段，兼容旧文件
- 新增 `metadata`
- 每条记录保留 stable id
- 导入先 decode/validate/preflight
- merge 按 id 和保守 key 去重
- replace 在 validate 成功后才删除现有数据

## 文本安全

`SafetyTextPolicy` 集中管理禁止出现在自动生成文本中的高风险表达。报告、周回顾和通知文案均有测试覆盖。
