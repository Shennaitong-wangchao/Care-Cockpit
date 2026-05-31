package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.domain.model.SleepSession
import javax.inject.Inject

// 睡眠导入的降级占位实现（R12），对应 iOS UnavailableSleepImporter。
// 健康能力未接入时作为 SleepImporter 的默认 Hilt 绑定：永远返回 Unavailable、不触碰任何数据。
// Wave 1 接入真实导入（HealthConnect + SleepImportService）后，在 PlatformModule 切换绑定即可。
class UnavailableSleepImporter @Inject constructor() : SleepImporter {

    override suspend fun runImport(existingSessions: List<SleepSession>): SleepImportOutcome =
        SleepImportOutcome.Unavailable
}
