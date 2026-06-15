# 贡献指南

感谢你关注 Care Cockpit。这个项目处理心理健康、用药、睡眠和危机求助相关信息，贡献时请优先保证隐私、安全和医疗边界。

## 本地开发

### Android

```bash
cd android-app
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

需要 JDK 17、Android SDK 36、Gradle Wrapper。

### iOS

```bash
cd ios-app
xcodegen generate
xcodebuild -project CareCockpit.xcodeproj -scheme CareCockpit -destination 'generic/platform=iOS Simulator' build CODE_SIGNING_ALLOWED=NO
```

需要 Xcode、iOS 17+ SDK、XcodeGen。真机签名请使用你自己的 Apple Developer Team。

## 提交前检查

- 不提交 `.env`、签名证书、`local.properties`、Xcode 用户状态、构建产物和真实个人健康数据。
- 修改业务逻辑时，同步更新 iOS 与 Android，除非文档明确说明某端不支持。
- 修改备份格式、数据模型、导出格式时，必须补兼容测试。
- 修改危机、安全、医疗、洞察相关文案时，必须保持“不诊断、不处方、不下因果结论、不替代急救”的边界。
- 新增依赖前确认它不会引入联网、埋点、云同步或敏感数据外传行为。

## Pull Request 要求

PR 描述应包含：

- 变更目的
- 影响范围：iOS、Android、文档、CI 或共享数据契约
- 已运行的检查命令
- 与隐私、医疗边界、备份兼容相关的风险说明

如果 PR 只改文档，也请说明未运行构建的原因。

## 文案原则

Care Cockpit 的用户可能处于压力、焦虑或危机场景。请使用清晰、克制、可执行的表达：

- 可以说“记录”“整理”“复查时讨论”“联系医生或急救”
- 不要说“诊断”“治疗”“建议加药/减药/停药”“导致”“因为某记录所以应当”
- 危机场景永远把医生、家人、急救和本地紧急服务放在优先位置
