package com.shennaitong.carecockpit.domain.smartdefaults

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.RecordTemplate
import com.shennaitong.carecockpit.domain.model.RecordTemplateKind
import com.shennaitong.carecockpit.domain.model.RecordTemplatePayload
import java.time.Instant

// A8 模板存取与一键带出（契约 WS-4.5）。逐函数对齐 iOS Services/Templates/RecordTemplateService.swift（R9）。
// 负责：① 从一条已有记录抽出模板负载（存模板）；② 构造模板对象（落库由 RecordTemplateStore 负责）。
// 抽取为纯逻辑，便于单测。「带出」到表单由各 ViewModel 读取 payload 字段完成（payload 非空字段才覆盖）。
object RecordTemplateService {

    // ---- 从已有记录抽取负载（存模板用）。空字符串/空列表归一为 null，避免「带出」时清空用户输入。----

    fun payload(from: MedicationLog): RecordTemplatePayload =
        RecordTemplatePayload(
            medicineName = from.medicineName,
            doseText = from.doseText,
            reason = from.reason,
            sideEffects = from.sideEffects.ifEmpty { null },
            note = from.note.ifEmpty { null },
            tags = from.tags.ifEmpty { null }
        )

    fun payload(from: AnxietyEpisode): RecordTemplatePayload =
        RecordTemplatePayload(
            intensity = from.intensity,
            symptoms = from.symptoms.ifEmpty { null },
            triggers = from.triggers.ifEmpty { null },
            copingActions = from.copingActions.ifEmpty { null },
            note = from.note.ifEmpty { null },
            tags = from.tags.ifEmpty { null }
        )

    // ---- 构造模板对象（落库由调用方走 RecordTemplateStore.upsert）。逐行对齐 iOS createTemplate 的归一化。----
    // name 去空白后为空则回退到 kind.displayName。
    fun makeTemplate(
        name: String,
        kind: RecordTemplateKind,
        payload: RecordTemplatePayload,
        sortOrder: Int = 0,
        now: Instant = Instant.now()
    ): RecordTemplate {
        val trimmed = name.trim()
        return RecordTemplate(
            name = trimmed.ifEmpty { kind.displayName },
            kind = kind,
            payload = payload,
            sortOrder = sortOrder,
            createdAt = now,
            updatedAt = now
        )
    }
}
