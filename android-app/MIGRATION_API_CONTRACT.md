# Android Kotlin API 契约（供 UI 迁移参考）

本文件描述已经写好并编译通过的 Android 后端 API。迁移 SwiftUI 屏幕到 Compose 时，**直接使用这些类型，不要重新发明**。包根：`com.shennaitong.carecockpit`。

## 领域模型 `domain.model.*`（不可变 data class，时间用 `java.time.Instant`）
- `DailyCheckIn(id, date, moodScore, anxietyScore, energyScore, sleepHours:Double, sleepQuality, bodyStatus:String?, startupDifficulty, note, createdAt, updatedAt)`
- `AnxietyEpisode(id, startTime, endTime:Instant?, intensity, symptoms:List<String>, triggers, copingActions, medicationTaken:Boolean, note, createdAt, updatedAt:Instant?)`
- `MedicationLog(id, time, medicineName, doseText, reason, effectOnsetMinutes:Int?, sedationLevel, sedationDurationHours:Double?, sideEffects:List<String>, note, createdAt, updatedAt:Instant?)`
- `StudyFrictionLog(id, time, subject:String?, plannedTask, frictionTypes:List<String>, minimumNextStep, completedMinimumStep:Boolean, note, createdAt, updatedAt:Instant?)`
- `SleepSession(id, startTime, endTime:Instant?, durationMinutes:Int?, sleepType, sleepQuality, wakeEnergy, wakeMood, preSleepState:List<String>, afterWakeState:List<String>, relatedMedication, relatedAnxiety, relatedIllness, note, isSampleData:Boolean?, createdAt, updatedAt)`；计算属性 `effectiveDurationMinutes:Int?`
- `AppSettings(id, emergencyContactName:String?, emergencyContactPhone:String?, doctorNote:String?, hasAcceptedDisclaimer:Boolean, isAppLockEnabled:Boolean?, createdAt, updatedAt)`
- `MedicationItem(id, name, currentDose, note, isArchived, sortOrder, createdAt, updatedAt, doseChanges:List<DoseChange>)`；计算属性 `sortedDoseHistory`, `firstDose:String?`
- `DoseChange(id, dose, changedAt, itemId:UUID?)`
- `SafetyPlanDTO(...9 个文本字段..., updatedAt)`：`isEmpty:Boolean`、`exportText(redactionOptions):String`
- `ReminderSettingsDTO(isDailyCheckInEnabled, dailyHour, dailyMinute, isWeeklyReviewEnabled, weeklyWeekday, weeklyHour, weeklyMinute, isDoctorVisitReminderEnabled, doctorVisitDate:Instant?)`
- 选项常量：`data.local.entity.SleepSessionOptions.{sleepTypes, daytimeSleepTypes, preSleepStates, afterWakeStates}`、`isDaytimeSleepType(s)`

## 仓库 `data.repository.CareCockpitRepository`（Hilt @Singleton，注入即用）
- 观察流（`Flow<List<…>>`）：`checkIns, episodes, medications, frictions, sleepSessions, medicationItems`，`settings:Flow<AppSettings?>`
- 一次性读取（suspend）：`getCheckIns()/getEpisodes()/getMedications()/getFrictions()/getSleepSessions()/getMedicationItems()/getSettings()`
- 写（suspend）：每种模型 `upsert(x)` 与 `delete(x)`；`upsertSettings(s)`；`upsertMedicationItem/deleteMedicationItem`；`applyDose(item, newDose, at)`
- 示例数据：`insertSampleData()` / `deleteSampleData()`
- 备份落库：`applyBackup(result)`、`importAppSettings(...)`

## 校验 `domain.validation.*`（object，返回 `List<ValidationMessage>`）
- `DailyCheckInValidator.validate(moodScore, anxietyScore, energyScore, sleepHours, sleepQuality, startupDifficulty, note)`
- `AnxietyEpisodeValidator.validate(startTime, endTime, intensity, symptoms:Set, triggers:Set, copingActions:Set)`
- `MedicationLogValidator.validate(medicineName, doseText, sedationLevel, sedationDurationHoursText)`
- `StudyFrictionValidator.validate(plannedTask, minimumNextStep)`
- `SleepSessionValidator.validate(startTime, endTime, durationMinutes, sleepQuality, wakeEnergy, wakeMood, note)`
- `ValidationMessage{severity:ValidationSeverity(WARNING/ERROR), text}`，`List<ValidationMessage>.hasErrors`

## 领域服务 `domain.service.*`（object）
- `TrendAggregator.aggregate(checkIns, episodes, medications, frictions, sleepSessions, range:DateRange, now:LocalDate, zone) -> TrendSummary`；TrendSummary 含 `dailyScores/episodes/medications/studyFrictions/sleep/topFrictionTypes`，各 *TrendPoint 见 TrendAggregator.kt
- `SleepSessionAggregator.{attributionDate, sessions, groupedByDay, totalMinutes, daytimeMinutes, latest}`
- `ReportGenerator.generateDoctorVisitPacketMarkdown(...) -> String`（也有 `generateMarkdown` 别名）
- `WeeklyReviewGenerator.generate(...) -> WeeklyReviewSummary{markdown, recordDays, topTriggers, topCopingActions, topFrictionTypes}`

## 备份/导出 `data.backup.*`
- `BackupExportService.makeBackup(...) -> CareCockpitBackupDTO`，`encode(dto) -> String`，`fileName(instant)`
- `BackupImportService.decodeBackup(jsonText)`、`validate`、`preflight(...) -> BackupImportPreflight`、`apply(...,mode:BackupImportMode) -> BackupApplyResult`
- `JSONExportService.export(...) -> String`
- `BackupImportError`（sealed，有 errorDescription）、`BackupImportMode.{MERGE,REPLACE}`

## 平台服务（Hilt 注入）
- `export.FileExportService`：`writeMarkdownFile/writePdfFile/writeTextFile/uriFor/shareIntent(file,mime)/shareText(text)`
- `reminders.ReminderScheduler`：`reschedule(settings)/cancelAll()/ensureChannel()`
- `privacy.BiometricAuthenticator.{canAuthenticate(activity), authenticate(activity, onResult)}`
- `data.preferences.{SafetyPlanStore, ReminderSettingsStore, EntitlementStore}`（suspend load/save，及 observe() Flow）
- `di.EntitlementManager`：`isUnlocked(Feature)`（本期恒 true）、`bootstrap()`

## 常量/工具
- `core.AppConstants`：APP_NAME, PRIVACY_NOTE, MEDICAL_BOUNDARY_NOTICE, URGENT_HELP_NOTICE, REVIEW_FOOTER 等
- `core.DateRange.{LAST7,LAST14,LAST30}`：`title`, `days`, `startDate(now:LocalDate, zone)`
- `core.ExportRedactionOptions(hidesMedicineName, hidesDose, hidesDetailedNotes, hidesEmergencyPhone, hidesExactTime)`，`NONE`，`isRedacted`
- `core.ResultMessage(text, kind:Kind{SUCCESS,NOTICE,ERROR})`
- `ui.util.DateUiFormatter.{dateTime, dateMedium, dateShort, timeShort}(instant)`

## 已就绪的 Compose 组件 `ui.components.*`
- `SafetyBanner(text, style:SafetyBannerStyle{CALM,NOTICE,MEDICATION,URGENT})`
- `ValidationMessageList(messages)`
- `EmptyStateView(icon:ImageVector, title, message)`
- `MultiSelectChipGroup(options, selected:Set<String>, onToggle:(String)->Unit, title:String?)`
- `ScorePickerView(title, score:Int, onScoreChange:(Int)->Unit, caption:String?)`
- 主题：`ui.theme.CareCockpitTheme { }`

## 导航 `ui.navigation.Routes`
路由常量已定义（DASHBOARD/RECORDS/REPORT/SETTINGS + 各列表/表单/工具页）。`Routes.form(base, id)` 生成带可选 id 的表单路由。

## 约定
- ViewModel 用 `@HiltViewModel`，构造注入 Repository/服务，`SavedStateHandle` 取导航参数 id。
- UI 状态用 `StateFlow<UiState>`，Compose 侧 `collectAsStateWithLifecycle()`。
- 屏幕 Composable 命名 `XxxScreen`，无状态可预览部分拆 `XxxContent`。
- 所有中文文案逐字保留 iOS 原文。
- 时间选择：`Instant` ↔ UI 用 `DateUiFormatter` 显示；编辑用 Material3 DatePicker/TimePicker。
