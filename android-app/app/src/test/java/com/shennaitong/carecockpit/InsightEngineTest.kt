package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.data.backup.BackupImportService
import com.shennaitong.carecockpit.data.backup.BackupMappers
import com.shennaitong.carecockpit.domain.insight.InsightCard
import com.shennaitong.carecockpit.domain.insight.InsightCategory
import com.shennaitong.carecockpit.domain.insight.InsightDataType
import com.shennaitong.carecockpit.domain.insight.InsightEngine
import com.shennaitong.carecockpit.domain.insight.InsightInput
import com.shennaitong.carecockpit.domain.insight.InsightTemplates
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/**
 * Wave 2 洞察引擎单测（契约 docs/INSIGHT_SPEC.md §4-§7，R11）。
 * 被测：domain.insight.InsightEngine 纯函数规则 + InsightTemplates 渲染/禁词。
 *
 * 双端对拍（R9）：读 app/src/test/resources/fixtures/records_sample.json（与 iOS 同一份），
 * 固定 today + UTC，断言输出逐字段一致。规则边界用例与 iOS 对齐。
 */
class InsightEngineTest {

    private val zone: ZoneId = ZoneOffset.UTC

    // ---- fixture 解码：复用备份导入链路（DTO -> domain），与 SleepImportServiceTest 同源 ----
    private data class Records(
        val checkIns: List<DailyCheckIn>,
        val episodes: List<AnxietyEpisode>,
        val medications: List<MedicationLog>,
        val sleeps: List<SleepSession>,
        val frictions: List<StudyFrictionLog>
    )

    private fun loadFixture(): Records {
        val stream = javaClass.classLoader?.getResourceAsStream("fixtures/records_sample.json")
            ?: error("缺少 fixtures/records_sample.json")
        val text = stream.bufferedReader().use { it.readText() }
        val dto = BackupImportService.decodeBackup(text)
        return Records(
            checkIns = dto.dailyCheckIns.map { BackupMappers.toModel(it) },
            episodes = dto.anxietyEpisodes.map { BackupMappers.toModel(it) },
            medications = dto.medicationLogs.map { BackupMappers.toModel(it) },
            sleeps = dto.sleepSessions.map { BackupMappers.toModel(it) },
            frictions = dto.studyFrictionLogs.map { BackupMappers.toModel(it) }
        )
    }

    // ---- 对拍：fixture + today=2026-03-11(UTC) 只产出一张周览卡（数据量不足以触发共现/基线/里程碑）----
    @Test
    fun fixtureProducesDeterministicWeeklySummary() {
        val r = loadFixture()
        val input = InsightInput(
            checkIns = r.checkIns,
            episodes = r.episodes,
            medications = r.medications,
            sleeps = r.sleeps,
            frictions = r.frictions,
            today = LocalDate.of(2026, 3, 11),
            zone = zone
        )
        val cards = InsightEngine.generate(input)

        assertEquals(1, cards.size)
        val card = cards.single()
        assertEquals("descriptive.weekly_summary", card.templateId)
        assertEquals(InsightCategory.DESCRIPTIVE, card.category)
        assertEquals("descriptive.weekly_summary#2026-03-05", card.id)
        assertEquals(LocalDate.of(2026, 3, 5), card.windowStart)
        assertEquals(LocalDate.of(2026, 3, 11), card.windowEnd)
        // 窗内：发作 1、用药 1、睡眠两天(300+450)/2=375min -> 6.25h half-up -> 6.3。
        assertEquals("1", card.params["n"])
        assertEquals("1", card.params["m"])
        assertEquals("6.3", card.params["h"])
        // 五类记录在窗内都有数据，canonical 顺序。
        assertEquals(
            listOf(
                InsightDataType.SLEEP, InsightDataType.ANXIETY, InsightDataType.MEDICATION,
                InsightDataType.CHECKIN, InsightDataType.FRICTION
            ),
            card.involvedTypes
        )
        // 渲染后不含禁词。
        val rendered = InsightTemplates.render(card)
        assertNotNull(rendered)
        assertFalse(InsightTemplates.containsBannedPhrase(rendered!!))
    }

    // ---- 对拍（R9 / SPEC §8）：读 insight_expected.json，对引擎输出逐字段断言 ----
    // 与 iOS InsightEngineTests.testEngineMatchesExpectedFixture 同一份 fixture + 同一份期望，
    // 保证两端对 records_sample.json 产出逐字段一致的 [InsightCard]。
    @Serializable
    private data class ExpectedCard(
        val id: String,
        val templateId: String,
        val category: String,
        val windowStart: String,
        val windowEnd: String,
        val involvedTypes: List<String>,
        val params: Map<String, String>,
        val severity: String
    )

    @Serializable
    private data class ExpectedFixture(
        val today: String,
        val zone: String,
        val cards: List<ExpectedCard>
    )

    private fun loadExpected(): ExpectedFixture {
        val stream = javaClass.classLoader?.getResourceAsStream("fixtures/insight_expected.json")
            ?: error("缺少 fixtures/insight_expected.json")
        val text = stream.bufferedReader().use { it.readText() }
        val json = Json { ignoreUnknownKeys = true } // 容忍 _comment 等说明字段
        return json.decodeFromString(ExpectedFixture.serializer(), text)
    }

    @Test
    fun engineMatchesExpectedFixtureFieldByField() {
        val expected = loadExpected()
        val r = loadFixture()
        val input = InsightInput(
            checkIns = r.checkIns,
            episodes = r.episodes,
            medications = r.medications,
            sleeps = r.sleeps,
            frictions = r.frictions,
            today = LocalDate.parse(expected.today),
            zone = ZoneId.of(expected.zone)
        )
        val cards = InsightEngine.generate(input)

        assertEquals("卡片数量与期望不符", expected.cards.size, cards.size)
        for ((actual, exp) in cards.zip(expected.cards)) {
            assertEquals("id 不一致", exp.id, actual.id)
            assertEquals("templateId 不一致", exp.templateId, actual.templateId)
            assertEquals("category 不一致", exp.category, actual.category.rawValue)
            assertEquals("windowStart 不一致", exp.windowStart, actual.windowStart.toString())
            assertEquals("windowEnd 不一致", exp.windowEnd, actual.windowEnd.toString())
            assertEquals("involvedTypes 不一致", exp.involvedTypes, actual.involvedTypes)
            assertEquals("params 不一致", exp.params, actual.params)
            assertEquals("severity 不一致", exp.severity, actual.severity)
            // 渲染必须成功且无残留占位（模板存在）。
            val rendered = InsightTemplates.render(actual)
            assertNotNull("卡片 ${actual.templateId} 渲染失败", rendered)
            assertFalse(rendered!!.contains("{"))
        }
    }
    // ---- 合成数据构造器（固定 UTC，归日可复现）----
    private fun at(day: LocalDate, hour: Int): Instant =
        day.atTime(hour, 0).atZone(zone).toInstant()

    private fun checkInOn(day: LocalDate) =
        DailyCheckIn(id = UUID.randomUUID(), date = at(day, 12))

    private fun episodeOn(day: LocalDate) =
        AnxietyEpisode(id = UUID.randomUUID(), startTime = at(day, 9), endTime = at(day, 9).plusSeconds(1800))

    private fun medOn(day: LocalDate) =
        MedicationLog(id = UUID.randomUUID(), time = at(day, 10))

    // 单日内的睡眠（醒来时间在同日，非午夜）→ 归到该日；minutes 控制当日总有效睡眠。
    private fun sleepOnDay(day: LocalDate, minutes: Long) =
        SleepSession(
            id = UUID.randomUUID(),
            startTime = at(day, 1),
            endTime = at(day, 1).plusSeconds(minutes * 60),
            sleepType = "夜间睡眠"
        )

    private fun input(
        checkIns: List<DailyCheckIn> = emptyList(),
        episodes: List<AnxietyEpisode> = emptyList(),
        medications: List<MedicationLog> = emptyList(),
        sleeps: List<SleepSession> = emptyList(),
        frictions: List<StudyFrictionLog> = emptyList(),
        today: LocalDate
    ) = InsightInput(checkIns, episodes, medications, sleeps, frictions, today, zone)

    // =====================================================================
    // R-COOC-1 共现规则边界
    // =====================================================================

    // 命中：13 天睡眠（10×480 + 3×300，中位 480，阈值 408），3 个短夜各有 ±1 内发作 → nights=3。
    @Test
    fun cooccurrenceEmittedWithThreeHits() {
        val today = LocalDate.of(2026, 3, 30)
        val sleeps = (4..13).map { sleepOnDay(LocalDate.of(2026, 3, it), 480) } +
            listOf(14, 15, 16).map { sleepOnDay(LocalDate.of(2026, 3, it), 300) }
        // ±1 命中：03-13 邻 03-14；03-15 精确；03-17 邻 03-16。
        val episodes = listOf(
            episodeOn(LocalDate.of(2026, 3, 13)),
            episodeOn(LocalDate.of(2026, 3, 15)),
            episodeOn(LocalDate.of(2026, 3, 17))
        )
        val cards = InsightEngine.generate(input(episodes = episodes, sleeps = sleeps, today = today))
        val cooc = cards.first { it.category == InsightCategory.COOCCURRENCE }
        assertEquals("cooccurrence.sleep_anxiety", cooc.templateId)
        assertEquals("3", cooc.params["nights"])
        assertEquals(LocalDate.of(2026, 3, 1), cooc.windowStart)
        assertEquals(today, cooc.windowEnd)
        assertEquals(listOf(InsightDataType.SLEEP, InsightDataType.ANXIETY), cooc.involvedTypes)
        assertEquals("cooccurrence.sleep_anxiety#2026-03-01", cooc.id)
    }

    // 不命中：短夜数据足够但发作都在 ±1 之外（相距 2 天）→ hits=0 → 无共现卡。
    @Test
    fun cooccurrenceNotEmittedWhenEpisodesOutsideOneDay() {
        val today = LocalDate.of(2026, 3, 30)
        val sleeps = (4..13).map { sleepOnDay(LocalDate.of(2026, 3, it), 480) } +
            listOf(14, 15, 16).map { sleepOnDay(LocalDate.of(2026, 3, it), 300) }
        // 唯一发作在 03-18，距最近短夜 03-16 有 2 天 → 不算共现。
        val episodes = listOf(episodeOn(LocalDate.of(2026, 3, 18)))
        val cards = InsightEngine.generate(input(episodes = episodes, sleeps = sleeps, today = today))
        assertTrue(cards.none { it.category == InsightCategory.COOCCURRENCE })
    }

    // 不命中：睡眠数据 < 7 天 → 不出共现卡（即便短夜与发作共现）。
    @Test
    fun cooccurrenceNotEmittedBelowMinSleepDays() {
        val today = LocalDate.of(2026, 3, 30)
        val sleeps = (10..12).map { sleepOnDay(LocalDate.of(2026, 3, it), 480) } +
            listOf(14, 15, 16).map { sleepOnDay(LocalDate.of(2026, 3, it), 300) } // 共 6 天
        val episodes = listOf(14, 15, 16).map { episodeOn(LocalDate.of(2026, 3, it)) }
        val cards = InsightEngine.generate(input(episodes = episodes, sleeps = sleeps, today = today))
        assertTrue(cards.none { it.category == InsightCategory.COOCCURRENCE })
    }

    // 不命中：只有 2 个短夜共现（< 3）→ 不出卡。
    @Test
    fun cooccurrenceNotEmittedBelowMinHits() {
        val today = LocalDate.of(2026, 3, 30)
        val sleeps = (4..14).map { sleepOnDay(LocalDate.of(2026, 3, it), 480) } + // 11 normal
            listOf(15, 16).map { sleepOnDay(LocalDate.of(2026, 3, it), 300) }      // 2 short
        val episodes = listOf(15, 16).map { episodeOn(LocalDate.of(2026, 3, it)) }
        val cards = InsightEngine.generate(input(episodes = episodes, sleeps = sleeps, today = today))
        assertTrue(cards.none { it.category == InsightCategory.COOCCURRENCE })
    }

    // =====================================================================
    // R-BASE-1 基线偏离边界
    // =====================================================================

    // 更安静：base30=10（散在 03-10..03-19），c7=0 < avg7(2.33)*0.7 → calmer，n=0。
    @Test
    fun baselineCalmerWeek() {
        val today = LocalDate.of(2026, 3, 30)
        val episodes = (10..19).map { episodeOn(LocalDate.of(2026, 3, it)) } // 10 天，均在周外
        val cards = InsightEngine.generate(input(episodes = episodes, today = today))
        val base = cards.single { it.category == InsightCategory.BASELINE }
        assertEquals("baseline.calmer_week", base.templateId)
        assertEquals("0", base.params["n"])
        assertEquals(LocalDate.of(2026, 3, 24), base.windowStart)
        assertEquals(listOf(InsightDataType.ANXIETY), base.involvedTypes)
    }

    // 更吵：base30=16，c7=6 > avg7(3.73)*1.3(4.85) → busier，n=6。
    @Test
    fun baselineBusierWeek() {
        val today = LocalDate.of(2026, 3, 30)
        val early = (10..19).map { episodeOn(LocalDate.of(2026, 3, it)) }       // 10 天
        val week = (24..29).map { episodeOn(LocalDate.of(2026, 3, it)) }        // 6 天（在周内）
        val cards = InsightEngine.generate(input(episodes = early + week, today = today))
        val base = cards.single { it.category == InsightCategory.BASELINE }
        assertEquals("baseline.busier_week", base.templateId)
        assertEquals("6", base.params["n"])
    }

    // 常态区间不打扰：c7 落在 calmer/busier 阈值之间 → 无基线卡。
    @Test
    fun baselineNeutralProducesNoCard() {
        val today = LocalDate.of(2026, 3, 30)
        val early = (10..19).map { episodeOn(LocalDate.of(2026, 3, it)) }   // 10 天
        val week = listOf(24, 25).map { episodeOn(LocalDate.of(2026, 3, it)) } // c7=2
        // base30=12，avg7=2.8，calmer_thr=1.96，busier_thr=3.64，c7=2 落在中间。
        val cards = InsightEngine.generate(input(episodes = early + week, today = today))
        assertTrue(cards.none { it.category == InsightCategory.BASELINE })
    }

    // 活跃天不足（<10）→ 不出基线卡。
    @Test
    fun baselineNotEmittedBelowMinActiveDays() {
        val today = LocalDate.of(2026, 3, 30)
        val episodes = listOf(24, 25, 26).map { episodeOn(LocalDate.of(2026, 3, it)) } // 仅 3 活跃天
        val cards = InsightEngine.generate(input(episodes = episodes, today = today))
        assertTrue(cards.none { it.category == InsightCategory.BASELINE })
    }

    // =====================================================================
    // R-DESC-1 周览
    // =====================================================================

    // 无睡眠数据时 h="—"。
    @Test
    fun weeklySummaryHasDashWhenNoSleep() {
        val today = LocalDate.of(2026, 3, 30)
        val episodes = listOf(episodeOn(LocalDate.of(2026, 3, 26)))
        val cards = InsightEngine.generate(input(episodes = episodes, today = today))
        val weekly = cards.single { it.templateId == "descriptive.weekly_summary" }
        assertEquals("—", weekly.params["h"])
        assertEquals("1", weekly.params["n"])
        assertEquals("0", weekly.params["m"])
        assertEquals(listOf(InsightDataType.ANXIETY), weekly.involvedTypes)
    }

    // 窗内完全无记录 → 不出周览卡。
    @Test
    fun weeklySummaryNotEmittedWhenWindowEmpty() {
        val today = LocalDate.of(2026, 3, 30)
        // 唯一记录在窗外（03-01），周窗 [03-24,03-30] 为空。
        val episodes = listOf(episodeOn(LocalDate.of(2026, 3, 1)))
        val cards = InsightEngine.generate(input(episodes = episodes, today = today))
        assertTrue(cards.none { it.templateId == "descriptive.weekly_summary" })
    }

    // =====================================================================
    // R-DESC-2 连续记录里程碑
    // =====================================================================

    // 恰好 7 天连续（含 today）→ days=7，windowStart=连续段首日。
    @Test
    fun streakEmittedAtExactMilestone() {
        val today = LocalDate.of(2026, 3, 30)
        val checkIns = (24..30).map { checkInOn(LocalDate.of(2026, 3, it)) } // 03-24..03-30 连续 7 天
        val cards = InsightEngine.generate(input(checkIns = checkIns, today = today))
        val streak = cards.single { it.templateId == "descriptive.streak" }
        assertEquals("7", streak.params["days"])
        assertEquals(LocalDate.of(2026, 3, 24), streak.windowStart)
        assertEquals(today, streak.windowEnd)
        assertEquals("descriptive.streak#2026-03-24", streak.id)
    }

    // 非里程碑天数（5 天）→ 不出卡（避免天天弹）。
    @Test
    fun streakNotEmittedForNonMilestone() {
        val today = LocalDate.of(2026, 3, 30)
        val checkIns = (26..30).map { checkInOn(LocalDate.of(2026, 3, it)) } // 连续 5 天
        val cards = InsightEngine.generate(input(checkIns = checkIns, today = today))
        assertTrue(cards.none { it.templateId == "descriptive.streak" })
    }

    // today 当天无记录 → streak 从 today 起算为 0 → 不出卡（验证「到 today 为止」）。
    @Test
    fun streakCountsToTodayInclusive() {
        val today = LocalDate.of(2026, 3, 30)
        // 03-24..03-29 连续 6 天，但 today(03-30) 无记录。
        val checkIns = (24..29).map { checkInOn(LocalDate.of(2026, 3, it)) }
        val cards = InsightEngine.generate(input(checkIns = checkIns, today = today))
        assertTrue(cards.none { it.templateId == "descriptive.streak" })
    }

    // 中间断档：到 today 的连续段只有 3 天（非里程碑）→ 不出卡。
    @Test
    fun streakBreaksOnGap() {
        val today = LocalDate.of(2026, 3, 30)
        // 03-28,29,30 连续 3；03-27 缺；更早 03-20..26 连续但被断开。
        val checkIns = (20..26).map { checkInOn(LocalDate.of(2026, 3, it)) } +
            (28..30).map { checkInOn(LocalDate.of(2026, 3, it)) }
        val cards = InsightEngine.generate(input(checkIns = checkIns, today = today))
        assertTrue(cards.none { it.templateId == "descriptive.streak" })
    }

    // =====================================================================
    // §5 排序：四类卡同时命中，验证 category 优先级 + windowStart 倒序 + templateId 字典序
    // =====================================================================
    @Test
    fun cardsAreSortedByCategoryThenWindowThenTemplateId() {
        val today = LocalDate.of(2026, 3, 30)
        // 早期 10 个正常睡眠日（基线/中位用）。
        val earlySleep = (10..19).map { sleepOnDay(LocalDate.of(2026, 3, it), 480) }
        // 周内 7 天睡眠：4 正常 + 3 短（03-28,29,30）。
        val weekSleepNormal = (24..27).map { sleepOnDay(LocalDate.of(2026, 3, it), 480) }
        val weekSleepShort = (28..30).map { sleepOnDay(LocalDate.of(2026, 3, it), 300) }
        // 发作落在 3 个短夜当天 → 共现 3 命中，且 c7=3 触发 busier。
        val episodes = (28..30).map { episodeOn(LocalDate.of(2026, 3, it)) }
        val cards = InsightEngine.generate(
            input(
                episodes = episodes,
                sleeps = earlySleep + weekSleepNormal + weekSleepShort,
                today = today
            )
        )
        // 期望顺序：共现 -> 基线 busier -> descriptive.streak(03-24) -> descriptive.weekly_summary(03-24)。
        assertEquals(
            listOf(
                "cooccurrence.sleep_anxiety",
                "baseline.busier_week",
                "descriptive.streak",
                "descriptive.weekly_summary"
            ),
            cards.map { it.templateId }
        )
        // 全部 severity=info（守 R8）。
        assertTrue(cards.all { it.severity == InsightCard.SEVERITY_INFO })
        // 周览：sleep 周内 7 天 (4×480+3×300)/7=402.857min -> 6.7h；n=3，m=0。
        val weekly = cards.single { it.templateId == "descriptive.weekly_summary" }
        assertEquals("6.7", weekly.params["h"])
        assertEquals("3", weekly.params["n"])
        assertEquals("0", weekly.params["m"])
        // 共现去重：相同输入不产生重复 id。
        assertEquals(cards.map { it.id }.distinct().size, cards.size)
    }

    // =====================================================================
    // §7 合规：禁词扫描（所有模板渲染输出）+ 渲染契约
    // =====================================================================

    // 所有模板（中英）渲染后均不含因果禁词。
    @Test
    fun allTemplatesRenderWithoutBannedPhrases() {
        val samples = mapOf(
            "cooccurrence.sleep_anxiety" to mapOf("nights" to "3"),
            "baseline.calmer_week" to mapOf("n" to "2"),
            "baseline.busier_week" to mapOf("n" to "6"),
            "descriptive.weekly_summary" to mapOf("n" to "1", "h" to "6.3", "m" to "2"),
            "descriptive.streak" to mapOf("days" to "7")
        )
        for ((templateId, params) in samples) {
            val card = InsightCard(
                id = InsightCard.makeId(templateId, LocalDate.of(2026, 3, 24)),
                templateId = templateId,
                category = InsightCategory.DESCRIPTIVE,
                windowStart = LocalDate.of(2026, 3, 24),
                windowEnd = LocalDate.of(2026, 3, 30),
                involvedTypes = emptyList(),
                params = params
            )
            val zh = InsightTemplates.render(card, useChinese = true)
            val en = InsightTemplates.render(card, useChinese = false)
            assertNotNull("zh 模板缺失: $templateId", zh)
            assertNotNull("en 模板缺失: $templateId", en)
            assertFalse("zh 含禁词: $templateId", InsightTemplates.containsBannedPhrase(zh!!))
            assertFalse("en 含禁词: $templateId", InsightTemplates.containsBannedPhrase(en!!))
            // 占位已全部替换（无残留 {）。
            assertFalse("zh 占位未替换: $templateId", zh.contains("{"))
            assertFalse("en 占位未替换: $templateId", en.contains("{"))
        }
    }

    // 禁词扫描器自身正确：命中硬因果词 true；软转介措辞不误伤。
    @Test
    fun bannedPhraseScannerWorks() {
        assertTrue(InsightTemplates.containsBannedPhrase("睡不好导致焦虑"))
        assertTrue(InsightTemplates.containsBannedPhrase("This causes anxiety"))
        // 允许的软措辞不被误判。
        assertFalse(InsightTemplates.containsBannedPhrase("是否相关，可以和医生聊聊。"))
        assertFalse(InsightTemplates.containsBannedPhrase("如果需要，可以和医生聊聊最近的状态。"))
    }

    // 渲染契约：未知 templateId → null（展示层据此不显示该卡）。
    @Test
    fun renderReturnsNullForUnknownTemplate() {
        val card = InsightCard(
            id = "unknown@2026-03-24",
            templateId = "unknown.template",
            category = InsightCategory.DESCRIPTIVE,
            windowStart = LocalDate.of(2026, 3, 24),
            windowEnd = LocalDate.of(2026, 3, 30),
            involvedTypes = emptyList(),
            params = emptyMap()
        )
        assertNull(InsightTemplates.render(card))
    }

    // 空输入 → 空结果（可降级，不硬凑）。
    @Test
    fun emptyInputProducesNoCards() {
        val cards = InsightEngine.generate(input(today = LocalDate.of(2026, 3, 30)))
        assertTrue(cards.isEmpty())
    }
}
