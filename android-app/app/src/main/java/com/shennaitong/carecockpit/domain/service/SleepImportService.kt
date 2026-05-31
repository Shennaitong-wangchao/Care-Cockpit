package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.SleepSource
import com.shennaitong.carecockpit.platform.health.HealthDataProvider
import com.shennaitong.carecockpit.platform.health.ImportedSleepSample
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

// A1 睡眠自动填充的去重收敛入口（契约 §1.2，AD3）。
// 纯逻辑：输入 provider 读到的样本 + 本机已有 sessions，输出「新增 / 更新 / 跳过」决策列表。
// provider 注入便于用 fake 单测；plan() 不触碰 IO/DB，可直接断言。
//
// 这是双端去重规格的「单一事实源」，iOS SleepImportService 必须逐字段对齐（R9）。逐字段口径：
//  1. 去重键 externalId：已有同 externalId 的 session → Update（复用其 id，幂等增量同步），不新增。
//  2. 与手录重叠：导入片段 [start,end) 与任一 source=manual 的 session 时间区间有交集 → 手录优先，
//     标记 Skip(MANUAL_OVERLAP) 跳过，绝不覆盖/删除手录。
//  3. 否则 → Insert 新增。
//  优先级：externalId 命中（1）> 手录重叠（2）> 新增（3）。
//  归日不在此处理：落库后由 SleepSessionAggregator.attributionDate 自然归日（契约 §1.2）。
@Singleton
class SleepImportService @Inject constructor(
    private val provider: HealthDataProvider
) {

    // 单条样本的导入决策。
    sealed interface Decision {
        // 新增：全新 externalId、无手录重叠。
        data class Insert(val session: SleepSession) : Decision
        // 更新：已存在同 externalId，刷新时间区间与 importedAt，复用原 id 与用户主观字段（幂等）。
        data class Update(val session: SleepSession) : Decision
        // 跳过：与手录重叠，手录优先。conflictingManualId 便于 UI 提示用户裁决。
        data class Skip(val externalId: String, val reason: SkipReason, val conflictingManualId: UUID?) : Decision
    }

    enum class SkipReason {
        MANUAL_OVERLAP // 与手录睡眠时间区间重叠，按手录优先跳过
    }

    // 决策列表的便捷封装：供 Repository 落库与数据源中心 UI 取计数。
    data class Plan(val decisions: List<Decision>) {
        val toInsert: List<SleepSession> get() = decisions.filterIsInstance<Decision.Insert>().map { it.session }
        val toUpdate: List<SleepSession> get() = decisions.filterIsInstance<Decision.Update>().map { it.session }
        val skipped: List<Decision.Skip> get() = decisions.filterIsInstance<Decision.Skip>()
        // 实际写库的 session（新增 + 更新），Repository 直接 upsert 这批。
        val sessionsToUpsert: List<SleepSession> get() = toInsert + toUpdate

        val insertedCount: Int get() = toInsert.size
        val updatedCount: Int get() = toUpdate.size
        val skippedCount: Int get() = skipped.size
    }

    // 纯函数核心：给定样本与已有 sessions，产出决策。now 与 idFactory 可注入，保证测试可复现。
    // 注意 decisions 顺序与去重后的 samples 顺序一致，便于双端对拍。
    fun plan(
        samples: List<ImportedSleepSample>,
        existing: List<SleepSession>,
        now: Instant = Instant.now(),
        idFactory: () -> UUID = { UUID.randomUUID() }
    ): Plan {
        // 防御：同一批内同 externalId 只取首条（provider 正常不会重复，但不信任输入）。
        val dedupedSamples = LinkedHashMap<String, ImportedSleepSample>()
        for (sample in samples) dedupedSamples.putIfAbsent(sample.externalId, sample)

        // 索引：已有 session 按 externalId 建表（仅 healthImport 才有 externalId）。
        val byExternalId: Map<String, SleepSession> =
            existing.filter { it.externalId != null }.associateBy { it.externalId!! }
        // 手录 session 用于重叠检测。
        val manualSessions: List<SleepSession> = existing.filter { it.source == SleepSource.MANUAL }

        val decisions = dedupedSamples.values.map { sample ->
            val matched = byExternalId[sample.externalId]
            when {
                // 1. externalId 命中 → 更新（复用原 id 与用户主观字段，仅刷新时间/导入时间）。
                matched != null -> Decision.Update(updateSession(matched, sample, now))

                else -> {
                    // 2. 与手录重叠 → 跳过（手录优先）。
                    val conflict = manualSessions.firstOrNull { overlaps(it, sample) }
                    if (conflict != null) {
                        Decision.Skip(sample.externalId, SkipReason.MANUAL_OVERLAP, conflict.id)
                    } else {
                        // 3. 新增。
                        Decision.Insert(newSession(sample, now, idFactory))
                    }
                }
            }
        }
        return Plan(decisions)
    }

    // 读取并规划：从 since 起读样本，再与 existing 规划。
    // 降级（R12）：provider 不可用/未授权时 readSleepSessions 返回空 → 空 Plan，不抛、不影响手录。
    suspend fun planFromProvider(
        since: Instant,
        existing: List<SleepSession>,
        now: Instant = Instant.now(),
        idFactory: () -> UUID = { UUID.randomUUID() }
    ): Plan {
        val samples = provider.readSleepSessions(since)
        return plan(samples, existing, now, idFactory)
    }

    // 映射新样本 → 全新 healthImport session。主观分用中性默认 5（健康库无主观数据，契约 §1.2）。
    private fun newSession(sample: ImportedSleepSample, now: Instant, idFactory: () -> UUID): SleepSession =
        SleepSession(
            id = idFactory(),
            startTime = sample.start,
            endTime = sample.end,
            // 有 endTime，时长由 effectiveDurationMinutes 实时算，durationMinutes 留空。
            durationMinutes = null,
            // HC SleepSessionRecord 不可靠区分白天小睡，统一默认夜间睡眠（契约 §1.2）。
            sleepType = "夜间睡眠",
            sleepQuality = NEUTRAL_SCORE,
            wakeEnergy = NEUTRAL_SCORE,
            wakeMood = NEUTRAL_SCORE,
            preSleepState = emptyList(),
            afterWakeState = emptyList(),
            relatedMedication = false,
            relatedAnxiety = false,
            relatedIllness = false,
            note = "",
            isSampleData = null,
            source = SleepSource.HEALTH_IMPORT,
            externalId = sample.externalId,
            importedAt = now,
            createdAt = now,
            updatedAt = now
        )

    // 幂等更新：复用原 id / createdAt / 用户主观字段（quality/energy/mood/状态/note/related/sleepType），
    // 仅刷新客观时间区间与 importedAt/updatedAt。保证用户对导入记录的手动修正不被重复同步覆盖。
    private fun updateSession(existing: SleepSession, sample: ImportedSleepSample, now: Instant): SleepSession =
        existing.copy(
            startTime = sample.start,
            endTime = sample.end,
            durationMinutes = null,
            source = SleepSource.HEALTH_IMPORT,
            externalId = sample.externalId,
            importedAt = now,
            updatedAt = now
        )

    // 区间重叠判定：[start,end) 半开区间有交集即重叠（契约 §1.2）。
    // 手录 session 的有效结束时间：优先 endTime；否则 start + durationMinutes；都没有则视为零长（仅 start 点）。
    private fun overlaps(manual: SleepSession, sample: ImportedSleepSample): Boolean {
        val manualStart = manual.startTime
        val manualEnd = manual.endTime
            ?: manual.durationMinutes?.let { manual.startTime.plusSeconds(it.toLong() * 60) }
            ?: manual.startTime
        // [s1,e1) 与 [s2,e2) 相交 <=> s1 < e2 且 s2 < e1。
        return manualStart.isBefore(sample.end) && sample.start.isBefore(manualEnd)
    }

    companion object {
        // 健康库无主观评分，导入记录的 sleepQuality/wakeEnergy/wakeMood 用中性默认值（契约 §1.2）。
        const val NEUTRAL_SCORE = 5
    }
}
