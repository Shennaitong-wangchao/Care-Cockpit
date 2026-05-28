# Release Notes v0.3.0

## 定位

v0.3.0 将 Care Cockpit 从自用增强版推进到 Release Candidate 雏形。核心仍然是 local-first、privacy-first，不联网、不登录、不上传、不接 AI、不接云同步。

## 新增

- 复查包：Markdown/PDF 导出、状态概览、趋势摘要、用药沟通表、焦虑发作时间线、学习启动摩擦摘要、复查问题清单
- 周回顾：最近 7 天状态观察和下周可继续观察的问题
- 安全计划：本地自定义应急信息卡，支持复制和分享
- 本地提醒：每日记录、每周回顾、复查前准备，默认关闭
- 分享前脱敏：药名、剂量、详细备注、紧急电话、精确时间
- 备份 metadata：版本、导出时间、schema、Build、设备名、recordCounts
- 导入预检：记录数量、设置、示例数据、可能重复记录
- 医疗边界测试：覆盖报告、周回顾、提醒文案和安全计划

## 改进

- 目录结构整理为 Core、DTO、Services、Views、Components、PreviewSupport
- 备份合并导入按 stable id 和保守 key 去重
- 替换导入在删除现有数据前完成 decode 和 validate
- PDF 文件名升级为 `CareCockpit_DoctorVisitPacket_yyyy-MM-dd.pdf`
- README 和 docs 更新到 v0.3

## 验证

- `xcodebuild build` 通过
- `xcodebuild test` 通过
- 57 tests，0 failures

## 已知限制

- PDF 仍为轻量文本排版，不是复杂表格排版引擎
- 安全计划和提醒设置使用本地 UserDefaults 编码保存，不改变 SwiftData schema
- 本地提醒不包含服药提醒，不根据评分触发医疗建议
