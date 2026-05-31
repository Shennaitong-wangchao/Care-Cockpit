package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.data.backup.CSVExportService
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

// C6 CSV 导出字段完整性测试。验证表头列齐全、数据行字段对齐、列表/转义/脱敏处理正确。
class CSVExportServiceTest {

    private val zone = ZoneOffset.UTC

    // 解析 CSV 一行为字段列表（支持引号转义），仅用于测试断言。
    private fun parseLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> { fields.add(sb.toString()); sb.clear() }
                else -> sb.append(c)
            }
            i++
        }
        fields.add(sb.toString())
        return fields
    }

    @Test
    fun `每日状态CSV表头与数据列数一致`() {
        val csv = CSVExportService.checkInsCSV(
            listOf(DailyCheckIn(moodScore = 6, anxietyScore = 7, note = "今天还行", tags = listOf("学校", "考试"))),
            zone = zone
        )
        val lines = csv.split("\n")
        val header = parseLine(lines[0])
        val data = parseLine(lines[1])
        assertEquals("表头列数应与数据行列数一致", header.size, data.size)
        assertEquals(11, header.size)
        // 列表字段用「; 」拼接。
        assertTrue(data[header.indexOf("tags")].contains("学校; 考试"))
    }

    @Test
    fun `发作CSV含逗号备注被正确引号转义`() {
        val csv = CSVExportService.episodesCSV(
            listOf(AnxietyEpisode(intensity = 8, note = "心慌, 手抖", symptoms = listOf("心慌"))),
            zone = zone
        )
        val lines = csv.split("\n")
        // 原始字符串含逗号，必须被双引号包裹，否则解析会错位。
        assertTrue("含逗号字段须加引号", lines[1].contains("\"心慌, 手抖\""))
        val header = parseLine(lines[0])
        val data = parseLine(lines[1])
        assertEquals(header.size, data.size)
        assertEquals("心慌, 手抖", data[header.indexOf("note")])
    }

    @Test
    fun `用药CSV最强脱敏隐藏药名剂量备注`() {
        val redaction = ExportRedactionOptions(
            hidesMedicineName = true, hidesDose = true, hidesDetailedNotes = true
        )
        val csv = CSVExportService.medicationsCSV(
            listOf(MedicationLog(medicineName = "某药", doseText = "2 片", note = "私密备注")),
            redaction = redaction,
            zone = zone
        )
        val header = parseLine(csv.split("\n")[0])
        val data = parseLine(csv.split("\n")[1])
        assertEquals("[已隐藏]", data[header.indexOf("medicineName")])
        assertEquals("[已隐藏]", data[header.indexOf("doseText")])
        assertEquals("[已隐藏]", data[header.indexOf("note")])
        // 原始药名不应出现在任何位置。
        assertFalse(csv.contains("某药"))
        assertFalse(csv.contains("私密备注"))
    }

    @Test
    fun `合并CSV只输出有记录的节`() {
        val csv = CSVExportService.combinedCSV(
            checkIns = listOf(DailyCheckIn()),
            episodes = emptyList(),
            medications = listOf(MedicationLog(medicineName = "药A")),
            frictions = emptyList(),
            sleepSessions = listOf(SleepSession(sleepType = "夜间睡眠")),
            zone = zone
        )
        assertTrue(csv.contains("# dailyCheckIns"))
        assertTrue(csv.contains("# medicationLogs"))
        assertTrue(csv.contains("# sleepSessions"))
        // 空类型不应输出对应节标记。
        assertFalse(csv.contains("# anxietyEpisodes"))
        assertFalse(csv.contains("# studyFrictionLogs"))
    }

    @Test
    fun `空数据合并CSV不崩给占位`() {
        val csv = CSVExportService.combinedCSV(
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), zone = zone
        )
        assertEquals("# (no records)", csv)
    }

    @Test
    fun `学习困难CSV列数一致`() {
        val csv = CSVExportService.frictionsCSV(
            listOf(StudyFrictionLog(subject = "数学", plannedTask = "做题", frictionTypes = listOf("拖延"))),
            zone = zone
        )
        val header = parseLine(csv.split("\n")[0])
        val data = parseLine(csv.split("\n")[1])
        assertEquals(header.size, data.size)
        assertEquals(8, header.size)
    }
}
