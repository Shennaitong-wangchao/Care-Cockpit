package com.shennaitong.carecockpit.export

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.core.FileDateFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

// 对应 iOS Services/Export/ReportFileExportService.swift + 各处 ShareLink。
// 写 Markdown / PDF 到 cache/shared，再用 FileProvider 生成可分享 URI。
// PDF：A4(595x842pt)、等宽字体、黑白优先、每页底部页脚，逐行分页（对应 iOS Core Text 分页）。
@Singleton
class FileExportService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val shareDir: File
        get() = File(context.cacheDir, "shared").apply { mkdirs() }

    fun writeMarkdownFile(markdown: String, now: Instant = Instant.now()): File {
        val file = File(shareDir, "CareCockpit_DoctorVisitPacket_${FileDateFormatter.dayStamp(now)}.md")
        file.writeText(markdown, Charsets.UTF_8)
        return file
    }

    fun writeTextFile(name: String, content: String): File {
        val file = File(shareDir, name)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun writePdfFile(markdown: String, now: Instant = Instant.now()): File {
        val file = File(shareDir, "CareCockpit_DoctorVisitPacket_${FileDateFormatter.dayStamp(now)}.pdf")

        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val footerHeight = 24f

        val textPaint = Paint().apply {
            typeface = Typeface.MONOSPACE
            textSize = 11f
            color = android.graphics.Color.BLACK
            isAntiAlias = true
        }
        val footerPaint = Paint().apply {
            textSize = 9f
            color = android.graphics.Color.DKGRAY
            isAntiAlias = true
        }

        val lineHeight = textPaint.fontSpacing
        val usableWidth = pageWidth - margin * 2
        val firstBaseline = margin + lineHeight
        val maxBaseline = pageHeight - margin - footerHeight

        // 先按页宽把每个逻辑行做软换行，得到待渲染的显示行序列。
        val displayLines = markdown.split("\n").flatMap { wrapLine(it, textPaint, usableWidth) }

        val document = PdfDocument()
        var lineIndex = 0
        var pageNumber = 1
        while (lineIndex < displayLines.size) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            var y = firstBaseline
            while (lineIndex < displayLines.size && y <= maxBaseline) {
                canvas.drawText(displayLines[lineIndex], margin, y, textPaint)
                y += lineHeight
                lineIndex++
            }
            // 页脚（对应 iOS reviewFooter）。
            canvas.drawText(AppConstants.REVIEW_FOOTER, margin, pageHeight - margin + 8, footerPaint)
            document.finishPage(page)
            pageNumber++
        }
        // 空内容时仍输出一页，避免生成 0 页 PDF。
        if (displayLines.isEmpty()) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = document.startPage(pageInfo)
            page.canvas.drawText(AppConstants.REVIEW_FOOTER, margin, pageHeight - margin + 8, footerPaint)
            document.finishPage(page)
        }

        file.outputStream().use { document.writeTo(it) }
        document.close()
        return file
    }

    // 按可用宽度对单行做字符级软换行（中文无空格，按字符断行最稳）。
    private fun wrapLine(line: String, paint: Paint, maxWidth: Float): List<String> {
        if (line.isEmpty()) return listOf("")
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        for (ch in line) {
            sb.append(ch)
            if (paint.measureText(sb.toString()) > maxWidth) {
                sb.deleteCharAt(sb.length - 1)
                result.add(sb.toString())
                sb.clear()
                sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) result.add(sb.toString())
        return result
    }

    fun uriFor(file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    // 生成分享 Intent（对应 iOS ShareLink / UIActivityViewController）。
    fun shareIntent(file: File, mimeType: String): Intent {
        val uri = uriFor(file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun shareText(text: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
}
