package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.SleepSource
import com.shennaitong.carecockpit.domain.service.SleepImportService
import com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
import com.shennaitong.carecockpit.platform.health.HealthAuthStatus
import com.shennaitong.carecockpit.platform.health.HealthDataProvider
import com.shennaitong.carecockpit.platform.health.ImportedSleepSample
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/**
 * A1 睡眠自动填充去重服务单测（契约 §1.2 / §1.4，R11）。
 * 被测：domain.service.SleepImportService 的纯去重/归日/降级逻辑，provider 用 fake 注入。
 *
 * 双端对拍：断言与输入与 iOS SleepImportServiceTests 逐条对齐（R9）。
 * 时间取自 docs/fixtures/records_sample.json 的睡眠样本，保证双端用同一份 fixture 对拍。
 */
class SleepImportServiceTest {

    // ---- 与 docs/fixtures/records_sample.json 对齐的固定时间 ----
    private val manualStart: Instant = Instant.parse("2026-03-09T23:30:00Z") // 手录短睡眠起
    private val manualEnd: Instant = Instant.parse("2026-03-10T04:30:00Z")   // 手录短睡眠止
    private val importStart: Instant = Instant.parse("2026-03-10T23:15:00Z") // 健康导入起
    private val importEnd: Instant = Instant.parse("2026-03-11T06:45:00Z")   // 健康导入止
    private val externalId = "hc-sample-0001"
    private val now: Instant = Instant.parse("2026-03-11T07:00:00Z")

    // 固定 id 工厂，让 Insert 决策可复现、可断言。
    private val fixedNewId = UUID.fromString("AAAAAAAA-0000-0000-0000-000000000001")
    private val idFactory: () -> UUID = { fixedNewId }

    // 可配置的 fake provider：注入样本与可用性，便于覆盖降级路径（不依赖真实 Health Connect）。
    private class FakeHealthDataProvider(
        private val available: Boolean = true,
        private val status: HealthAuthStatus = HealthAuthStatus.authorized,
        private val samples: List<ImportedSleepSample> = emptyList()
    ) : HealthDataProvider {
        override fun isAvailable(): Boolean = available
        override suspend fun authorizationStatus(): HealthAuthStatus = status
        override suspend fun requestAuthorization(): Boolean = status == HealthAuthStatus.authorized
        override suspend fun readSleepSessions(since: Instant): List<ImportedSleepSample> = samples
    }

    private fun service(provider: HealthDataProvider) = SleepImportService(provider)

    private fun importSample(
        id: String = externalId,
        start: Instant = importStart,
        end: Instant = importEnd
    ) = ImportedSleepSample(externalId = id, start = start, end = end, sourceApp = "com.example.sleep")

    // 已存在的 healthImport session（用于幂等更新场景）。
    private fun existingImported(id: UUID = UUID.fromString("F5555555-0000-0000-0000-000000000002")) =
        SleepSession(
            id = id,
            startTime = importStart,
            endTime = importEnd,
            sleepType = "夜间睡眠",
            sleepQuality = 7, // 用户事后改过的主观分，更新时必须保留
            wakeEnergy = 6,
            wakeMood = 6,
            note = "用户改过的备注",
            source = SleepSource.HEALTH_IMPORT,
            externalId = externalId,
            importedAt = Instant.parse("2026-03-11T06:50:00Z"),
            createdAt = Instant.parse("2026-03-11T06:50:00Z")
        )

    private fun manualSession() = SleepSession(
        id = UUID.fromString("F5555555-0000-0000-0000-000000000001"),
        startTime = manualStart,
        endTime = manualEnd,
        sleepType = "夜间睡眠",
        note = "手录的短睡眠",
        source = SleepSource.MANUAL
    )

    // ---- 1. 新增：全新 externalId、无重叠 → Insert ----
    @Test
    fun newSampleProducesInsert() {
        val plan = service(FakeHealthDataProvider()).plan(
            samples = listOf(importSample()),
            existing = emptyList(),
            now = now,
            idFactory = idFactory
        )
        assertEquals(1, plan.insertedCount)
        assertEquals(0, plan.updatedCount)
        assertEquals(0, plan.skippedCount)

        val inserted = plan.toInsert.single()
        assertEquals(fixedNewId, inserted.id)
        assertEquals(SleepSource.HEALTH_IMPORT, inserted.source)
        assertEquals(externalId, inserted.externalId)
        assertEquals(importStart, inserted.startTime)
        assertEquals(importEnd, inserted.endTime)
        assertEquals(now, inserted.importedAt)
        // 健康库无主观分 → 中性默认 5。
        assertEquals(SleepImportService.NEUTRAL_SCORE, inserted.sleepQuality)
        assertEquals(SleepImportService.NEUTRAL_SCORE, inserted.wakeEnergy)
        assertEquals(SleepImportService.NEUTRAL_SCORE, inserted.wakeMood)
        assertEquals("夜间睡眠", inserted.sleepType)
    }

    // ---- 2. 去重幂等：同 externalId 已存在 → Update（复用 id，保留主观字段）----
    @Test
    fun sameExternalIdProducesIdempotentUpdate() {
        val existing = existingImported()
        val plan = service(FakeHealthDataProvider()).plan(
            samples = listOf(importSample()),
            existing = listOf(existing),
            now = now,
            idFactory = idFactory
        )
        assertEquals(0, plan.insertedCount)
        assertEquals(1, plan.updatedCount)
        assertEquals(0, plan.skippedCount)

        val updated = plan.toUpdate.single()
        // 复用原 id 与 createdAt，幂等增量同步不产生新行。
        assertEquals(existing.id, updated.id)
        assertEquals(existing.createdAt, updated.createdAt)
        // 用户主观修正必须保留。
        assertEquals(7, updated.sleepQuality)
        assertEquals("用户改过的备注", updated.note)
        // 客观字段与导入时间被刷新。
        assertEquals(externalId, updated.externalId)
        assertEquals(now, updated.importedAt)
        assertEquals(now, updated.updatedAt)
    }

    // ---- 3. 手录重叠跳过：导入区间与手录相交 → Skip(MANUAL_OVERLAP)，手录不动 ----
    @Test
    fun overlapWithManualIsSkipped() {
        val manual = manualSession()
        // 构造一个与手录 [23:30, 次日04:30) 相交的导入样本。
        val overlapping = importSample(
            id = "hc-overlap-1",
            start = Instant.parse("2026-03-10T03:00:00Z"),
            end = Instant.parse("2026-03-10T08:00:00Z")
        )
        val plan = service(FakeHealthDataProvider()).plan(
            samples = listOf(overlapping),
            existing = listOf(manual),
            now = now,
            idFactory = idFactory
        )
        assertEquals(0, plan.insertedCount)
        assertEquals(0, plan.updatedCount)
        assertEquals(1, plan.skippedCount)

        val skip = plan.skipped.single()
        assertEquals("hc-overlap-1", skip.externalId)
        assertEquals(SleepImportService.SkipReason.MANUAL_OVERLAP, skip.reason)
        assertEquals(manual.id, skip.conflictingManualId)
    }

    // ---- 3b. 半开区间边界：导入紧接手录之后（start == manualEnd）不算重叠 → Insert ----
    @Test
    fun adjacentToManualIsNotOverlap() {
        val manual = manualSession()
        val adjacent = importSample(
            id = "hc-adjacent-1",
            start = manualEnd, // 正好接在手录结束点，[start,end) 半开区间无交集
            end = manualEnd.plusSeconds(3600)
        )
        val plan = service(FakeHealthDataProvider()).plan(
            samples = listOf(adjacent),
            existing = listOf(manual),
            now = now,
            idFactory = idFactory
        )
        assertEquals(1, plan.insertedCount)
        assertEquals(0, plan.skippedCount)
    }

    // ---- 3c. externalId 命中优先于手录重叠：已导入过 + 又与某手录重叠 → Update 而非 Skip ----
    @Test
    fun externalIdMatchTakesPriorityOverManualOverlap() {
        val existing = existingImported()
        // 再加一条与导入区间重叠的手录，验证 externalId 命中优先级更高。
        val overlappingManual = manualSession().copy(
            id = UUID.fromString("F5555555-0000-0000-0000-0000000000AA"),
            startTime = importStart.plusSeconds(600),
            endTime = importEnd.minusSeconds(600)
        )
        val plan = service(FakeHealthDataProvider()).plan(
            samples = listOf(importSample()),
            existing = listOf(existing, overlappingManual),
            now = now,
            idFactory = idFactory
        )
        assertEquals(1, plan.updatedCount)
        assertEquals(0, plan.skippedCount)
        assertEquals(existing.id, plan.toUpdate.single().id)
    }

    // ---- 4. 幂等再跑：对同一输入连跑两次，决策一致（增量同步幂等）----
    @Test
    fun planIsIdempotentAcrossRuns() {
        val svc = service(FakeHealthDataProvider())
        val first = svc.plan(listOf(importSample()), emptyList(), now, idFactory)
        // 把首次新增的 session 当作已存在，再跑一次：应转为 Update，不重复 Insert。
        val afterInsert = first.toInsert
        val second = svc.plan(listOf(importSample()), afterInsert, now, idFactory)
        assertEquals(0, second.insertedCount)
        assertEquals(1, second.updatedCount)
        // 第三次再跑仍是 Update，结果稳定。
        val third = svc.plan(listOf(importSample()), second.sessionsToUpsert, now, idFactory)
        assertEquals(1, third.updatedCount)
        assertEquals(0, third.insertedCount)
    }

    // ---- 4b. 同批内重复 externalId 去重：只产出一条决策 ----
    @Test
    fun duplicateExternalIdWithinBatchIsCollapsed() {
        val plan = service(FakeHealthDataProvider()).plan(
            samples = listOf(importSample(), importSample(), importSample()),
            existing = emptyList(),
            now = now,
            idFactory = idFactory
        )
        assertEquals(1, plan.decisions.size)
        assertEquals(1, plan.insertedCount)
    }

    // ---- 5. 归日：导入的跨午夜 session 复用 Aggregator 归到醒来日 ----
    @Test
    fun importedSessionAttributesToWakeDay() {
        val plan = service(FakeHealthDataProvider()).plan(
            samples = listOf(importSample()), // 03-10T23:15 -> 03-11T06:45（UTC）
            existing = emptyList(),
            now = now,
            idFactory = idFactory
        )
        val inserted = plan.toInsert.single()
        // 不另写归日逻辑，直接复用 SleepSessionAggregator（契约 §1.2）。固定 UTC 让结果可复现。
        val attributed = SleepSessionAggregator.attributionDate(inserted, ZoneOffset.UTC)
        assertEquals(LocalDate.of(2026, 3, 11), attributed) // 归到醒来日 03-11
    }

    // ---- 6. 降级：provider 不可用/返回空 → 空 Plan，不抛异常（R12）----
    @Test
    fun unavailableProviderProducesEmptyPlan() = runTest {
        val svc = service(FakeHealthDataProvider(available = false, status = HealthAuthStatus.unavailable, samples = emptyList()))
        val plan = svc.planFromProvider(since = Instant.EPOCH, existing = listOf(manualSession()), now = now, idFactory = idFactory)
        assertTrue(plan.decisions.isEmpty())
        assertEquals(0, plan.insertedCount)
        assertEquals(0, plan.updatedCount)
        assertEquals(0, plan.skippedCount)
    }

    // ---- 6b. 未授权（返回空样本）同样产出空 Plan，手录不受影响 ----
    @Test
    fun deniedProviderDoesNotTouchManual() = runTest {
        val svc = service(FakeHealthDataProvider(available = true, status = HealthAuthStatus.denied, samples = emptyList()))
        val plan = svc.planFromProvider(since = Instant.EPOCH, existing = listOf(manualSession()), now = now, idFactory = idFactory)
        assertTrue(plan.decisions.isEmpty())
    }

    // ---- 6c. planFromProvider 正常路径：读到样本即规划 ----
    @Test
    fun planFromProviderReadsAndPlans() = runTest {
        val svc = service(FakeHealthDataProvider(samples = listOf(importSample())))
        val plan = svc.planFromProvider(since = Instant.EPOCH, existing = emptyList(), now = now, idFactory = idFactory)
        assertEquals(1, plan.insertedCount)
        assertEquals(externalId, plan.toInsert.single().externalId)
    }
}
