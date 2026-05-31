package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.domain.model.SleepSession

// 睡眠导入注入点（X2 数据源中心 ↔ A1 SleepImportService 的解耦契约）。
// 与 iOS SleepImporting.swift 逐一对齐（R9）。
//
// 数据源中心（DataSourceViewModel）只依赖此高层抽象触发「立即同步」。
// 真正的去重/归日/重叠决策与落库由 A1 的 SleepImportService 实现（另一 workstream 在建，
// 见 WAVE1_CONTRACT §1.2）。本文件先定稿 UI 侧需要的最简接口 + 摘要类型 + 降级占位实现，
// 保证数据源中心可独立编译，不依赖尚未落地的符号。
//
// 红线：
// - R1/R2 健康导入只落本机、不外传；R12 能力缺失/未授权时优雅降级（占位实现即体现）。
// - 实现方负责「只读健康库、绝不回写」，本接口不提供任何写健康库的能力。
//
// TODO(A1): SleepImportService 落地后，提供一个实现本接口的 adapter（内部串联
//   HealthDataProvider 读取 → SleepImportService 决策 → Repository 落库），
//   并在 PlatformModule 把 SleepImporter 绑定切换到该实现，替换默认的 UnavailableSleepImporter。

// 一次导入的计数摘要（新增 / 更新 / 跳过），对齐 §1.2 的「新增/更新/跳过」决策口径。
data class SleepImportSummary(
    val added: Int = 0,
    val updated: Int = 0,
    val skipped: Int = 0
) {
    // 本次是否实际改动了本机数据（用于 UI 决定提示语气）。
    val didChangeData: Boolean get() = added > 0 || updated > 0
}

// 一次导入的结果。降级态（Unavailable/NotAuthorized）让数据源中心给出一句话引导，纯手录不受影响。
sealed interface SleepImportOutcome {
    // 正常完成，带计数摘要。
    data class Completed(val summary: SleepImportSummary) : SleepImportOutcome

    // 健康能力缺失（未装 Health Connect / 设备不支持）→ 降级。
    data object Unavailable : SleepImportOutcome

    // 尚未授权或被拒绝 → 降级。
    data object NotAuthorized : SleepImportOutcome

    // 读取或落库出错，携带可读原因（不外传，仅本地提示）。
    data class Failed(val message: String) : SleepImportOutcome
}

// 睡眠导入的高层入口。数据源中心调用此接口触发「立即同步」。
// 实现方负责：读 provider → 去重/归日/重叠决策（SleepImportService）→ 落库，只读健康库不回写。
interface SleepImporter {
    // 执行一次睡眠导入。
    // existingSessions：当前本机全部睡眠记录，供实现做 externalId 去重与手录重叠判断。
    suspend fun runImport(existingSessions: List<SleepSession>): SleepImportOutcome
}
