package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.ExportAudience
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.RedactionLevel
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.Instant
import java.time.ZoneId

// C4 多受众导出服务（对应 iOS ExportProfileService）。
// 把 ExportProfile（受众 + 脱敏档位 + 数据类型）翻译成具体的 ExportRedactionOptions，
// 再走同一条 AD4 报告管线（ReportGenerator）。新增受众/档位只改这里的映射，不动管线主干。
//
// 红线：脱敏档位只控制「显示/隐藏」，不改写记录内容；最强档对外分享时隐藏药名/剂量/备注/急救电话/精确时间。
object ExportProfileService {

    // 数据类型标识（与 ExportProfile.includedDataTypes 取值对齐，双端一致）。
    object DataType {
        const val ANXIETY = "anxiety"
        const val MEDICATION = "medication"
        const val CHECK_IN = "checkin"
        const val SLEEP = "sleep"
        const val FRICTION = "friction"

        val all = listOf(ANXIETY, MEDICATION, CHECK_IN, SLEEP, FRICTION)
    }

    // 脱敏档位 → 脱敏开关组合（对应 iOS redactionOptions(for:)）。
    // minimal：完全不脱敏（自己看，信息最全）。
    // standard：隐藏详细备注与急救电话（家长看，保留药名剂量便于沟通）。
    // strict：最强脱敏，药名/剂量/备注/急救电话/精确时间全隐藏（对外分享）。
    fun redactionOptions(level: RedactionLevel): ExportRedactionOptions = when (level) {
        RedactionLevel.MINIMAL -> ExportRedactionOptions.NONE
        RedactionLevel.STANDARD -> ExportRedactionOptions(
            hidesDetailedNotes = true,
            hidesEmergencyPhone = true
        )
        RedactionLevel.STRICT -> ExportRedactionOptions(
            hidesMedicineName = true,
            hidesDose = true,
            hidesDetailedNotes = true,
            hidesEmergencyPhone = true,
            hidesExactTime = true
        )
    }

    // 受众 → 默认脱敏档位（对应 iOS defaultRedactionLevel(for:)）。
    // 新建 ExportProfile 时用它给个合理默认，用户可再调。
    fun defaultRedactionLevel(audience: ExportAudience): RedactionLevel = when (audience) {
        ExportAudience.MYSELF -> RedactionLevel.MINIMAL
        ExportAudience.DOCTOR -> RedactionLevel.MINIMAL
        ExportAudience.FAMILY -> RedactionLevel.STANDARD
    }

    // 受众 → 默认包含的数据类型（对应 iOS defaultDataTypes(for:)）。
    // 医生/自己看全量；家长默认收敛到焦虑+睡眠+状态（弱化具体用药细节，仍可手动加回）。
    fun defaultDataTypes(audience: ExportAudience): List<String> = when (audience) {
        ExportAudience.MYSELF, ExportAudience.DOCTOR -> DataType.all
        ExportAudience.FAMILY -> listOf(DataType.ANXIETY, DataType.CHECK_IN, DataType.SLEEP)
    }

    // 用受众默认值构造一个新 ExportProfile（对应 iOS ExportProfile.make(for:)）。
    fun makeProfile(audience: ExportAudience, now: Instant = Instant.now()): ExportProfile =
        ExportProfile(
            audience = audience,
            redactionLevel = defaultRedactionLevel(audience),
            includedDataTypes = defaultDataTypes(audience),
            createdAt = now
        )

    // 按 ExportProfile 生成复查包 Markdown（AD4 管线入口）。
    // includedDataTypes 控制「带哪些数据」：未包含的类型在进管线前置空，等价于该类无记录（管线据此自然收敛）。
    // useClinicalStructure=true 时走 C1 临床摘要增强结构（默认沿用历史结构，保持兼容）。
    fun generateMarkdown(
        profile: ExportProfile,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession>,
        range: DateRange,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        useClinicalStructure: Boolean = false
    ): String {
        val included = profile.includedDataTypes.toSet()
        fun <T> filterByType(type: String, items: List<T>): List<T> =
            if (included.contains(type)) items else emptyList()

        val redaction = redactionOptions(profile.redactionLevel)
        val generate = if (useClinicalStructure) {
            ReportGenerator::generateClinicalSummaryMarkdown
        } else {
            ReportGenerator::generateDoctorVisitPacketMarkdown
        }
        return generate(
            filterByType(DataType.ANXIETY, episodes),
            filterByType(DataType.MEDICATION, medications),
            filterByType(DataType.CHECK_IN, checkIns),
            filterByType(DataType.FRICTION, frictions),
            filterByType(DataType.SLEEP, sleepSessions),
            range,
            now,
            zone,
            redaction
        )
    }
}
