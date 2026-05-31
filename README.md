# Care Cockpit

Care Cockpit 是一个 local-first、privacy-first 的个人状态记录与复查沟通工具。它帮助用户记录焦虑/惊恐发作、用药情况、睡眠片段、每日状态、学习启动摩擦、近期趋势，并生成适合给医生、家长或自己复盘的材料。

本仓库包含 **iOS** 与 **Android** 两个独立 App，共享同一套产品设计、数据模型与业务逻辑（行为对齐，互相不依赖）。

## 仓库结构

```text
Care Cockpit/
├── ios-app/        iOS App（SwiftUI + SwiftData，XcodeGen 管理）
│   ├── CareCockpit/
│   ├── CareCockpitTests/
│   └── project.yml
├── android-app/    Android App（Jetpack Compose + Kotlin）
│   ├── app/
│   ├── build.gradle.kts
│   └── MIGRATION_API_CONTRACT.md
├── docs/           共享设计与 QA 文档
└── README.md
```

## 技术栈对照

| 关注点 | iOS | Android |
| --- | --- | --- |
| UI | SwiftUI | Jetpack Compose（Material 3） |
| 本地存储 | SwiftData | Room |
| 偏好/小数据 | UserDefaults | DataStore |
| 序列化 | Codable | kotlinx.serialization |
| 依赖注入 | 手动/环境对象 | Hilt |
| 本地提醒 | UserNotifications | AlarmManager + NotificationManager |
| 隐私锁 | LocalAuthentication | androidx.biometric |
| 图表 | Swift Charts | Compose Canvas 自绘 |
| 单元测试 | XCTest | JUnit4 + Robolectric |

两端数据模型、备份 JSON 格式（ISO8601 时间、稳定 UUID）、复查包/周回顾文案、校验规则与脱敏逻辑保持一致。备份文件可在两端互通。

## iOS 构建

```bash
cd ios-app
xcodegen generate
xcodebuild -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'generic/platform=iOS Simulator' build
xcodebuild test -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'platform=iOS Simulator,name=iPhone 17'
```

需要 Xcode 17+、iOS 17+ 模拟器、XcodeGen。

## Android 构建

```bash
cd android-app
./gradlew :app:assembleDebug        # 构建 debug APK
./gradlew :app:testDebugUnitTest    # 运行单元测试
```

需要 JDK 17、Android SDK（compileSdk 35）。minSdk 24（通过 core library desugaring 启用 java.time）。包名 `com.shennaitong.carecockpit`。

## 隐私设计

**数据主权在你。** Care Cockpit 默认不联网、不登录、不上传、不接 AI、不接云同步、不做使用统计。所有核心数据只保存在你这台设备上。

健康数据（如系统里的睡眠记录）是**可选接入、默认关闭**的能力。开启后，App 只会读取系统健康里的睡眠数据并存到本机，绝不写回健康库，也绝不联网上传。你可以随时在「设置 → 数据来源与权限」里关闭接入、查看手动/自动导入的占比，或一键删除已导入的数据，手动记录始终不受影响。

备份文件是完整恢复用途文件，不是脱敏分享文件。备份包含个人状态、用药和复查相关记录，请只保存到可信位置。

## 医疗边界

Care Cockpit 不是医疗诊断工具，不提供处方，不建议加药、减药或停药，不根据任何评分建议服药，也不替代医生、咨询师或急救服务。

所有医学相关内容都使用记录、整理、复查沟通和风险提示语言。用药方案请以医生判断为准。如出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请立即联系家人、医生或急救。

## 数据模型概览

- `DailyCheckIn`：每日情绪、焦虑、精力、昨夜大致睡眠、启动困难和备注
- `SleepSession`：独立睡眠片段，支持夜间睡眠、午睡、白天补觉、药后睡眠、焦虑后恢复、身体不适休息和备注
- `AnxietyEpisode`：焦虑/惊恐发作时间、强度、症状、触发因素、应对方式和备注
- `MedicationLog`：用药时间、药名、剂量文本、原因、镇静程度、持续时间、副作用和备注
- `MedicationItem` / `DoseChange`：药房菜单主条目与用量变更历史（改用量即自动存档）
- `StudyFrictionLog`：学习任务、摩擦类型、最小动作、是否完成和备注
- `AppSettings`：Onboarding 接受状态、紧急联系人、医生备注、隐私锁开关、健康数据接入同意（默认全关）、灰度功能开关
- `SafetyPlanDTO` / `ReminderSettingsDTO`：安全计划与本地提醒设置，分别用本地偏好存储（iOS UserDefaults / Android DataStore）

## 功能列表

- 首启 Onboarding 与医疗边界说明
- 今日状态仪表盘和快捷记录
- 焦虑/惊恐发作、用药、睡眠、每日状态、学习启动摩擦五类记录的新增、列表、编辑、删除
- 药房菜单：在吃的药与减药用量历史
- 趋势图，支持最近 7/14/30 天
- 复查包：Markdown/PDF 导出、用药沟通表、时间线、复查问题清单
- 周回顾：最近 7 天状态观察
- 安全计划：用户自定义应急信息卡，支持复制和分享
- 本地提醒：每日记录、每周回顾、复查前准备，默认关闭
- 分享前脱敏：隐藏药名、剂量、备注、精确时间、紧急电话
- 本地 JSON 备份/恢复，含 metadata、预检、合并去重、替换导入二次确认
- 数据来源与权限中心：睡眠数据手动/导入占比、可选健康接入开关（默认关）、立即同步、删除已导入数据
- 示例数据添加与清除
- 隐私锁（生物识别）和后台隐私遮罩
