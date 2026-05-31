# Wave 4 契约（系统能力深化）

> 依赖 Wave 1（健康适配器 + 睡眠导入）、Wave 3（危机界面，D2 Widget 复用其内容）。
> 红线：R1 设备端优先不联网（语音转写必须 on-device）/ R12 能力缺失降级 / R9 双端对齐 / R11 测试随码。

## WS-4.0 A2 HRV 双端可行性 spike（**先做，是 A2 的门禁**）
- 不写功能代码，写调研结论到 `docs/HEALTH_HRV_SPIKE.md`：
  - iOS HealthKit：`heartRateVariabilitySDNN` 可用性、采样粒度、读取方式。
  - Android Health Connect：`HeartRateVariabilityRmssdRecord` 可用性（已知支持弱）、设备覆盖。
  - 关键差异：iOS 用 SDNN，Android 用 RMSSD——**两个不同指标，不可直接对齐**。
  - 结论：给「做 / 不做 / 只做心率不做 HRV」的明确建议 + 理由。若双端无法对齐语义，按 RK2 缓解：**只做心率（heartRate），HRV 暂不做**，保住 R9。
- spike 结论决定 WS-4.1 是否上、怎么上。

## WS-4.1 A2 心率/HRV 导入（spike 通过后）
- 复用 Wave 0 HealthDataProvider 接口，扩展读心率方法。
- AnxietyEpisode 加 `physiologySnapshot`（可选，关联发作时刻的心率，仅当用户开启 healthDataConsent.heartRate）。
- 备份兼容：抬版本，向后兼容。
- **若 spike 结论为「不做 HRV」，本 WS 只做心率或整体跳过，文档写明。**

## WS-4.2 A3 语音速记（设备端转写）
- iOS：Speech 框架 on-device（`SFSpeechRecognizer` + `requiresOnDeviceRecognition = true`）。
- Android：`SpeechRecognizer` 离线模型（`EXTRA_PREFER_OFFLINE`）。
- 流程：按住说话 → 设备端转写 → `VoiceDraft`（转写文本/目标记录类型/置信度/是否已确认）→ 解析意图预填表单草稿 → **用户确认才落库**（不静默写入）。
- R1 铁律：转写必须 on-device，不走云。云转写若做须显式可选+默认关+明示。
- 权限缺失/不支持 → 降级到手动输入，不崩。
- 新模型 VoiceDraft 可不进备份（临时草稿）。配单测（意图解析、降级）。

## WS-4.3 A4 + D2 Widget
- iOS：WidgetKit + App Intents。A4 主屏快记 Widget（一键记一笔，深链进对应表单）；D2 危机 Widget（锁屏/桌面直达危机界面，复用 Wave 3 CrisisView 内容）。
- Android：Glance。同样 A4 快记 + D2 危机 Widget。
- Widget 是独立 target/模块，需配置；能力缺失或未添加 Widget 时主 App 不受影响。
- 危机 Widget 守 R7：直达急救/安全计划。

## WS-4.4 A5 App Intents / 快捷指令
- iOS：App Intents（「记一次发作」「记一次用药」Siri 可触发）。
- Android：App Actions / Assistant intents（能做则做，平台支持弱可降级为深链快捷方式）。
- Intent 落成记录草稿，复用现有表单逻辑。

## WS-4.5 A6 智能默认值 / A7 事后补录 / A8 模板复用
- A6：表单按时间/历史/上次输入预填（纯逻辑，可测）。
- A7：难受时一键记最小记录（只点一下），事后补细节（记录可二次编辑，已有更新逻辑）。
- A8：高频记录存模板一键带出（新模型 RecordTemplate 或本地存储，可不进备份首版）。
- 三者都是降摩擦，纯本机，配单测。

## 门禁（Wave 4 → 5）
- [ ] HRV spike 结论落地（做/不做都写明 docs/HEALTH_HRV_SPIKE.md）
- [ ] 语音转写 on-device 验证（不联网）+ 降级路径
- [ ] Widget/语音/Intents 能力被拒/缺失时不崩（降级测试）
- [ ] 双端构建+测试全绿，备份兼容
