package com.shennaitong.carecockpit.ui.report

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.data.backup.CSVExportService
import com.shennaitong.carecockpit.data.backup.FHIRLiteExportService
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.ReportGenerator
import com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
import com.shennaitong.carecockpit.export.FileExportService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * 复查包页 ViewModel，对应 iOS ReportView 里的五组 @Query + ReportGenerator + 导出/分享逻辑。
 * 合并仓库五条记录流，按所选时间范围 [selectedRange] 与脱敏开关 [redactionOptions]
 * 调 ReportGenerator.generateDoctorVisitPacketMarkdown(...) 生成复查包 markdown。
 * 导出 MD/PDF 走 FileExportService.writeMarkdownFile/writePdfFile，分享 Intent 交给 Composable 拉起。
 */
@HiltViewModel
class ReportViewModel @Inject constructor(
    repository: CareCockpitRepository,
    private val fileExportService: FileExportService
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    // 时间范围与脱敏开关：用户驱动状态，默认对应 iOS @State 的 .last14 / .none。
    private val selectedRange = MutableStateFlow(DateRange.LAST14)
    private val redactionOptions = MutableStateFlow(ExportRedactionOptions.NONE)

    // 导出产物与错误：命令式状态，对应 iOS markdownFileURL / pdfFileURL / exportErrorMessage。
    private val markdownFile = MutableStateFlow<File?>(null)
    private val pdfFile = MutableStateFlow<File?>(null)
    // C6 结构化导出产物：CSV（全类合并）+ FHIR-lite Bundle。
    private val csvFile = MutableStateFlow<File?>(null)
    private val fhirFile = MutableStateFlow<File?>(null)
    private val exportError = MutableStateFlow<String?>(null)

    // 五条记录流聚合成一个快照（对应 iOS 五个 @Query）。
    private data class Records(
        val episodes: List<AnxietyEpisode>,
        val medications: List<MedicationLog>,
        val checkIns: List<DailyCheckIn>,
        val frictions: List<StudyFrictionLog>,
        val sleepSessions: List<SleepSession>
    )

    private val records: kotlinx.coroutines.flow.Flow<Records> = combine(
        repository.episodes,
        repository.medications,
        repository.checkIns,
        repository.frictions,
        repository.sleepSessions
    ) { episodes, medications, checkIns, frictions, sleepSessions ->
        Records(episodes, medications, checkIns, frictions, sleepSessions)
    }

    // 最近一次记录快照：CSV/FHIR 导出按需读取（避免在导出方法里再 combine 一次仓库流）。
    private val latestRecords: StateFlow<Records> = records.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = Records(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    )

    // markdown 与记录数量摘要：随记录/范围/脱敏任一变化重新生成（对应 iOS 计算属性 markdown + recordCountSummary）。
    private data class Derived(val markdown: String, val recordCountSummary: String)

    private val derived = combine(records, selectedRange, redactionOptions) { r, range, redaction ->
        val now = Instant.now()
        val markdown = ReportGenerator.generateDoctorVisitPacketMarkdown(
            episodes = r.episodes,
            medications = r.medications,
            checkIns = r.checkIns,
            frictions = r.frictions,
            sleepSessions = r.sleepSessions,
            range = range,
            now = now,
            zone = zone,
            redactionOptions = redaction
        )
        Derived(markdown, buildRecordCountSummary(r, range, now))
    }

    // 导出产物 + 错误聚合成一组（避免外层 combine 超过 5 个流）。
    private data class ExportState(
        val markdownFile: File?,
        val pdfFile: File?,
        val csvFile: File?,
        val fhirFile: File?,
        val error: String?
    )

    private val exportState = combine(markdownFile, pdfFile, csvFile, fhirFile, exportError) { md, pdf, csv, fhir, err ->
        ExportState(md, pdf, csv, fhir, err)
    }

    /** 复查包页 UI 状态。 */
    data class UiState(
        val markdown: String = "",
        val recordCountSummary: String = "",
        val selectedRange: DateRange = DateRange.LAST14,
        val redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE,
        val markdownFile: File? = null,
        val pdfFile: File? = null,
        val csvFile: File? = null,
        val fhirFile: File? = null,
        val exportErrorMessage: String? = null
    )

    val uiState: StateFlow<UiState> = combine(
        derived,
        selectedRange,
        redactionOptions,
        exportState
    ) { d, range, redaction, export ->
        UiState(
            markdown = d.markdown,
            recordCountSummary = d.recordCountSummary,
            selectedRange = range,
            redactionOptions = redaction,
            markdownFile = export.markdownFile,
            pdfFile = export.pdfFile,
            csvFile = export.csvFile,
            fhirFile = export.fhirFile,
            exportErrorMessage = export.error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState()
    )

    // 切换时间范围。范围变了原有导出文件即失效，清空（对应 iOS onChange(of: selectedRange) 重置 fileURL）。
    fun setRange(range: DateRange) {
        if (selectedRange.value == range) return
        selectedRange.value = range
        resetExportFiles()
    }

    // 更新脱敏开关。脱敏变了导出文件同样失效，清空（对应 iOS onChange(of: redactionOptions)）。
    fun updateRedactionOptions(options: ExportRedactionOptions) {
        if (redactionOptions.value == options) return
        redactionOptions.value = options
        resetExportFiles()
    }

    // 生成 Markdown 文件，对应 iOS exportMarkdown()。写文件可能耗时，放到 IO 线程。
    fun exportMarkdown() {
        val markdown = uiState.value.markdown
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fileExportService.writeMarkdownFile(markdown) }
                markdownFile.value = file
            } catch (e: Exception) {
                exportError.value = "Markdown 文件生成失败了：${e.localizedMessage ?: e.toString()}"
            }
        }
    }

    // 生成 PDF 文件，对应 iOS exportPDF()。PDF 逐行排版较重，放到 IO 线程。
    fun exportPdf() {
        val markdown = uiState.value.markdown
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fileExportService.writePdfFile(markdown) }
                pdfFile.value = file
            } catch (e: Exception) {
                exportError.value = "PDF 文件生成失败了：${e.localizedMessage ?: e.toString()}"
            }
        }
    }

    // C6 生成 CSV 文件（全类合并，单文件分节）。按当前时间范围过滤 + 应用脱敏档位，与报告口径一致。
    fun exportCsv() {
        val range = selectedRange.value
        val redaction = redactionOptions.value
        val r = latestRecords.value
        viewModelScope.launch {
            try {
                val now = Instant.now()
                val nowDate = now.atZone(zone).toLocalDate()
                val start = range.startDate(nowDate, zone).atStartOfDay(zone).toInstant()
                val csv = withContext(Dispatchers.IO) {
                    CSVExportService.combinedCSV(
                        checkIns = r.checkIns.filter { !it.date.isBefore(start) },
                        episodes = r.episodes.filter { !it.startTime.isBefore(start) },
                        medications = r.medications.filter { !it.time.isBefore(start) },
                        frictions = r.frictions.filter { !it.time.isBefore(start) },
                        sleepSessions = r.sleepSessions.filter { !it.startTime.isBefore(start) },
                        redaction = redaction,
                        zone = zone
                    )
                }
                val name = "CareCockpit_Records_${com.shennaitong.carecockpit.core.FileDateFormatter.dayStamp(now, zone)}.csv"
                csvFile.value = withContext(Dispatchers.IO) { fileExportService.writeTextFile(name, csv) }
            } catch (e: Exception) {
                exportError.value = "CSV 文件生成失败了：${e.localizedMessage ?: e.toString()}"
            }
        }
    }

    // C6 生成 FHIR-lite Bundle 文件（数值型 Observation，标注非正式医疗数据交换）。同样按范围过滤。
    fun exportFhir() {
        val range = selectedRange.value
        val r = latestRecords.value
        viewModelScope.launch {
            try {
                val now = Instant.now()
                val nowDate = now.atZone(zone).toLocalDate()
                val start = range.startDate(nowDate, zone).atStartOfDay(zone).toInstant()
                val fhir = withContext(Dispatchers.IO) {
                    FHIRLiteExportService.export(
                        checkIns = r.checkIns.filter { !it.date.isBefore(start) },
                        episodes = r.episodes.filter { !it.startTime.isBefore(start) },
                        sleepSessions = r.sleepSessions.filter { !it.startTime.isBefore(start) },
                        now = now
                    )
                }
                val name = "CareCockpit_FHIRLite_${com.shennaitong.carecockpit.core.FileDateFormatter.dayStamp(now, zone)}.json"
                fhirFile.value = withContext(Dispatchers.IO) { fileExportService.writeTextFile(name, fhir) }
            } catch (e: Exception) {
                exportError.value = "FHIR-lite 文件生成失败了：${e.localizedMessage ?: e.toString()}"
            }
        }
    }

    // 分享纯文本，对应 iOS ShareLink(item: markdown)。
    fun buildShareTextIntent(): Intent = fileExportService.shareText(uiState.value.markdown)

    // 分享 Markdown 文件，对应 iOS ShareLink(item: markdownFileURL)。
    fun buildShareMarkdownIntent(): Intent? =
        markdownFile.value?.let { fileExportService.shareIntent(it, "text/markdown") }

    // 分享 PDF 文件，对应 iOS ShareLink(item: pdfFileURL)。
    fun buildSharePdfIntent(): Intent? =
        pdfFile.value?.let { fileExportService.shareIntent(it, "application/pdf") }

    // 分享 CSV / FHIR-lite 文件。
    fun buildShareCsvIntent(): Intent? =
        csvFile.value?.let { fileExportService.shareIntent(it, "text/csv") }

    fun buildShareFhirIntent(): Intent? =
        fhirFile.value?.let { fileExportService.shareIntent(it, "application/fhir+json") }

    // 关闭导出失败弹窗，对应 iOS alert 的 isPresented 复位。
    fun clearExportError() {
        exportError.value = null
    }

    private fun resetExportFiles() {
        markdownFile.value = null
        pdfFile.value = null
        csvFile.value = null
        fhirFile.value = null
    }

    // 记录数量摘要文案，逐字对应 iOS recordCountSummary（按范围起始日的零点过滤，睡眠走归日聚合）。
    private fun buildRecordCountSummary(records: Records, range: DateRange, now: Instant): String {
        val nowDate = now.atZone(zone).toLocalDate()
        val start = range.startDate(nowDate, zone).atStartOfDay(zone).toInstant()
        val scopedEpisodes = records.episodes.count { !it.startTime.isBefore(start) }
        val scopedMedications = records.medications.count { !it.time.isBefore(start) }
        val scopedCheckIns = records.checkIns.count { !it.date.isBefore(start) }
        val scopedFrictions = records.frictions.count { !it.time.isBefore(start) }
        val scopedSleepSessions = SleepSessionAggregator.sessions(range, records.sleepSessions, nowDate, zone).size
        return "这份报告根据${range.title}内的 $scopedEpisodes 条焦虑记录、$scopedMedications 条用药记录、" +
            "$scopedCheckIns 条每日状态、$scopedFrictions 条启动困难记录、$scopedSleepSessions 条睡眠记录生成。"
    }
}
