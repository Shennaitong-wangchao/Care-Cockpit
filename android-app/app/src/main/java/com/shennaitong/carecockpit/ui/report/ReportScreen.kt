package com.shennaitong.carecockpit.ui.report

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.R
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.ui.review.WeeklyReviewScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// 顶部「显示内容」分段：复查包 / 趋势 / 周回顾，对应 iOS ReportMode。
// 趋势与周回顾沿用各自已迁移的 Screen，复查包内容在本文件内实现。
private enum class ReportMode(val title: String) {
    REPORT("复查包"),
    INSIGHTS("洞察"),
    TRENDS("趋势"),
    WEEKLY("周回顾")
}

/**
 * 复查包页，对应 iOS ReportView。
 * 顶部两个分段选择器：显示内容（复查包/趋势/周回顾）与时间范围（最近 7/14/30 天）。
 * 复查包模式下展示脱敏开关、markdown 预览，并提供复制文本、分享文本、生成/分享 MD 与 PDF。
 * 趋势与周回顾分别委托给 TrendsScreen / WeeklyReviewScreen（趋势页尚未迁移时给占位提示）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    viewModel: ReportViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // 显示内容分段为纯 UI 状态，对应 iOS @State selectedMode。
    var selectedMode by remember { mutableStateOf(ReportMode.REPORT) }

    Scaffold(
        topBar = {
            // 对应 iOS navigationTitle("复查包")。
            TopAppBar(title = { Text("复查包") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 「显示内容」分段选择器，对应 iOS Picker(.segmented) selectedMode。
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            ) {
                ReportMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(index, ReportMode.entries.size)
                    ) { Text(mode.title) }
                }
            }

            // 「时间范围」分段选择器，对应 iOS Picker(.segmented) selectedRange。
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                DateRange.entriesList.forEachIndexed { index, range ->
                    SegmentedButton(
                        selected = state.selectedRange == range,
                        onClick = { viewModel.setRange(range) },
                        shape = SegmentedButtonDefaults.itemShape(index, DateRange.entriesList.size)
                    ) { Text(range.title) }
                }
            }

            // 内容区占据分段选择器下方的剩余高度（嵌套 Screen 用 fillMaxSize，需有界约束）。
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedMode) {
                    ReportMode.REPORT -> ReportContent(
                        state = state,
                        onToggleHideMedicineName = {
                            viewModel.updateRedactionOptions(state.redactionOptions.copy(hidesMedicineName = it))
                        },
                        onToggleHideDose = {
                            viewModel.updateRedactionOptions(state.redactionOptions.copy(hidesDose = it))
                        },
                        onToggleHideDetailedNotes = {
                            viewModel.updateRedactionOptions(state.redactionOptions.copy(hidesDetailedNotes = it))
                        },
                        onToggleHideExactTime = {
                            viewModel.updateRedactionOptions(state.redactionOptions.copy(hidesExactTime = it))
                        },
                        onExportMarkdown = viewModel::exportMarkdown,
                        onExportPdf = viewModel::exportPdf,
                        onExportCsv = viewModel::exportCsv,
                        onExportFhir = viewModel::exportFhir,
                        buildShareTextIntent = viewModel::buildShareTextIntent,
                        buildShareMarkdownIntent = viewModel::buildShareMarkdownIntent,
                        buildSharePdfIntent = viewModel::buildSharePdfIntent,
                        buildShareCsvIntent = viewModel::buildShareCsvIntent,
                        buildShareFhirIntent = viewModel::buildShareFhirIntent,
                        onDismissExportError = viewModel::clearExportError
                    )
                    // 趋势页（对应 iOS TrendsView），复用已迁移的 TrendsScreen。
                    ReportMode.TRENDS -> com.shennaitong.carecockpit.ui.trends.TrendsScreen()
                    // B 桶自我洞察聚合页（叠合时间轴 + 洞察卡 + 月度回顾）。
                    // 「和医生聊聊」出口此处导回复查包模式，引导整理材料就诊（R7）。
                    ReportMode.INSIGHTS -> com.shennaitong.carecockpit.ui.insights.InsightCardsScreen(
                        onTalkToDoctor = { selectedMode = ReportMode.REPORT }
                    )
                    // 周回顾页，复用已迁移的 WeeklyReviewScreen。
                    ReportMode.WEEKLY -> WeeklyReviewScreen(onBack = {})
                }
            }
        }
    }
}

/**
 * 复查包内容区，对应 iOS ReportView.reportContent（无状态，便于预览）。
 * 自上而下：引导语 → 记录数量摘要 → 脱敏折叠区 → markdown 预览 → 复制/分享文本 → 生成/分享 MD/PDF。
 */
@Composable
private fun ReportContent(
    state: ReportViewModel.UiState,
    onToggleHideMedicineName: (Boolean) -> Unit,
    onToggleHideDose: (Boolean) -> Unit,
    onToggleHideDetailedNotes: (Boolean) -> Unit,
    onToggleHideExactTime: (Boolean) -> Unit,
    onExportMarkdown: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onExportFhir: () -> Unit,
    buildShareTextIntent: () -> Intent,
    buildShareMarkdownIntent: () -> Intent?,
    buildSharePdfIntent: () -> Intent?,
    buildShareCsvIntent: () -> Intent?,
    buildShareFhirIntent: () -> Intent?,
    onDismissExportError: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // 「已复制」临时态，对应 iOS @State copied。markdown 变化（切范围/脱敏）时复位为 false。
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(state.markdown) { copied = false }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 引导语，外置 strings.xml。
        Text(
            text = stringResource(R.string.report_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 记录数量摘要，对应 iOS recordCountSummary。
        Text(
            text = state.recordCountSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 「分享前脱敏」折叠区，对应 iOS DisclosureGroup。
        RedactionDisclosure(
            options = state.redactionOptions,
            onToggleHideMedicineName = onToggleHideMedicineName,
            onToggleHideDose = onToggleHideDose,
            onToggleHideDetailedNotes = onToggleHideDetailedNotes,
            onToggleHideExactTime = onToggleHideExactTime
        )

        // markdown 预览，对应 iOS ReportPreviewView().frame(minHeight: 360)。
        ReportPreviewScreen(
            markdown = state.markdown,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 360.dp)
        )

        // 复制文本 / 分享文本，对应 iOS HStack 里的按钮。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = {
                // 对应 iOS UIPasteboard.general.string = markdown。
                clipboard.setText(AnnotatedString(state.markdown))
                copied = true
                scope.launch { delay(2000); copied = false }
            }) {
                Icon(
                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    contentDescription = null
                )
                Text(
                    text = if (copied) stringResource(R.string.report_copied) else stringResource(R.string.report_copy_text),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            OutlinedButton(onClick = {
                // 对应 iOS ShareLink(item: markdown)。
                context.startActivity(Intent.createChooser(buildShareTextIntent(), context.getString(R.string.report_share_text)))
            }) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(text = stringResource(R.string.report_share_text), modifier = Modifier.padding(start = 8.dp))
            }
        }

        // 文件导出区，对应 iOS 末尾 VStack（生成 + 条件分享）。
        ExportFilesSection(
            hasMarkdownFile = state.markdownFile != null,
            hasPdfFile = state.pdfFile != null,
            hasCsvFile = state.csvFile != null,
            hasFhirFile = state.fhirFile != null,
            onExportMarkdown = onExportMarkdown,
            onExportPdf = onExportPdf,
            onExportCsv = onExportCsv,
            onExportFhir = onExportFhir,
            buildShareMarkdownIntent = buildShareMarkdownIntent,
            buildSharePdfIntent = buildSharePdfIntent,
            buildShareCsvIntent = buildShareCsvIntent,
            buildShareFhirIntent = buildShareFhirIntent
        )
    }

    // 导出失败弹窗，逐字对应 iOS alert("导出失败")。
    state.exportErrorMessage?.let { message ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissExportError,
            title = { Text(stringResource(R.string.report_export_failed_title)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = onDismissExportError) { Text(stringResource(R.string.report_export_ok)) }
            }
        )
    }
}

/**
 * 「分享前脱敏」折叠区，对应 iOS DisclosureGroup + 四个 Toggle + 说明文案。
 * 折叠标题随是否脱敏切换眼睛/划掉眼睛图标（对应 iOS Label systemImage eye/eye.slash）。
 */
@Composable
private fun RedactionDisclosure(
    options: ExportRedactionOptions,
    onToggleHideMedicineName: (Boolean) -> Unit,
    onToggleHideDose: (Boolean) -> Unit,
    onToggleHideDetailedNotes: (Boolean) -> Unit,
    onToggleHideExactTime: (Boolean) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 折叠标题行，点击展开/收起。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (options.isRedacted) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.report_redaction_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            )
            Text(
                text = if (expanded) stringResource(R.string.report_redaction_collapse) else stringResource(R.string.report_redaction_expand),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RedactionToggleRow(stringResource(R.string.report_redaction_hide_medicine), options.hidesMedicineName, onToggleHideMedicineName)
                RedactionToggleRow(stringResource(R.string.report_redaction_hide_dose), options.hidesDose, onToggleHideDose)
                RedactionToggleRow(stringResource(R.string.report_redaction_hide_notes), options.hidesDetailedNotes, onToggleHideDetailedNotes)
                RedactionToggleRow(stringResource(R.string.report_redaction_hide_time), options.hidesExactTime, onToggleHideExactTime)
                // 说明文案随是否脱敏切换，外置 strings.xml。
                Text(
                    text = if (options.isRedacted) {
                        stringResource(R.string.report_redaction_on_note)
                    } else {
                        stringResource(R.string.report_redaction_off_note)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// 单个脱敏开关行：左文案 + 右 Switch，对应 iOS Toggle。
@Composable
private fun RedactionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * 文件导出区，对应 iOS reportContent 末尾 VStack。
 * 「生成 Markdown 文件」「生成 PDF 文件」始终可点；生成成功后才出现对应的「分享 …文件」按钮
 * （对应 iOS if let markdownFileURL / pdfFileURL 的条件 ShareLink）。
 */
@Composable
private fun ExportFilesSection(
    hasMarkdownFile: Boolean,
    hasPdfFile: Boolean,
    hasCsvFile: Boolean,
    hasFhirFile: Boolean,
    onExportMarkdown: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onExportFhir: () -> Unit,
    buildShareMarkdownIntent: () -> Intent?,
    buildSharePdfIntent: () -> Intent?,
    buildShareCsvIntent: () -> Intent?,
    buildShareFhirIntent: () -> Intent?
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 生成 Markdown 文件。
        OutlinedButton(onClick = onExportMarkdown, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Description, contentDescription = null)
            Text(text = stringResource(R.string.report_export_markdown), modifier = Modifier.padding(start = 8.dp))
        }
        // 生成成功后才出现：分享 Markdown 文件。
        if (hasMarkdownFile) {
            OutlinedButton(
                onClick = {
                    buildShareMarkdownIntent()?.let {
                        context.startActivity(Intent.createChooser(it, context.getString(R.string.report_share_markdown)))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(text = stringResource(R.string.report_share_markdown), modifier = Modifier.padding(start = 8.dp))
            }
        }

        // 生成 PDF 文件。
        OutlinedButton(onClick = onExportPdf, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
            Text(text = stringResource(R.string.report_export_pdf), modifier = Modifier.padding(start = 8.dp))
        }
        // 生成成功后才出现：分享 PDF 文件。
        if (hasPdfFile) {
            OutlinedButton(
                onClick = {
                    buildSharePdfIntent()?.let {
                        context.startActivity(Intent.createChooser(it, context.getString(R.string.report_share_pdf)))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(text = stringResource(R.string.report_share_pdf), modifier = Modifier.padding(start = 8.dp))
            }
        }

        // C6 生成 CSV 文件（结构化记录，逐类分节，可在表格软件打开）。
        OutlinedButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Description, contentDescription = null)
            Text(text = stringResource(R.string.report_export_csv), modifier = Modifier.padding(start = 8.dp))
        }
        if (hasCsvFile) {
            OutlinedButton(
                onClick = {
                    buildShareCsvIntent()?.let {
                        context.startActivity(Intent.createChooser(it, context.getString(R.string.report_share_csv)))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(text = stringResource(R.string.report_share_csv), modifier = Modifier.padding(start = 8.dp))
            }
        }

        // C6 生成 FHIR-lite 文件（基础 Observation 资源，非正式医疗数据交换）。
        OutlinedButton(onClick = onExportFhir, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Description, contentDescription = null)
            Text(text = stringResource(R.string.report_export_fhir), modifier = Modifier.padding(start = 8.dp))
        }
        if (hasFhirFile) {
            OutlinedButton(
                onClick = {
                    buildShareFhirIntent()?.let {
                        context.startActivity(Intent.createChooser(it, context.getString(R.string.report_share_fhir)))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(text = stringResource(R.string.report_share_fhir), modifier = Modifier.padding(start = 8.dp))
            }
        }
        // FHIR-lite 标注：非正式医疗数据交换，仅个人记录粗略导出参考。
        Text(
            text = stringResource(R.string.report_fhir_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
// 趋势页尚未迁移时的占位提示。迁移完成后由 TrendsScreen 替换。
@Composable
private fun PlaceholderContent(name: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "「$name」页面正在迁移中。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
