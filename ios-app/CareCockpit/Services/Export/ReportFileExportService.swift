import Foundation
import CoreText
import UIKit

enum ReportFileExportService {
    static func writeMarkdownFile(markdown: String, now: Date = Date()) throws -> URL {
        let fileURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("CareCockpit_DoctorVisitPacket_\(FileDateFormatter.dayStamp(from: now)).md")
        try Data(markdown.utf8).write(to: fileURL, options: [.atomic])
        return fileURL
    }

    // C6：CSV 结构化记录导出文件（与 Markdown/PDF 同一命名规范，走同一临时目录分享）。
    static func writeCSVFile(csv: String, now: Date = Date()) throws -> URL {
        let fileURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("CareCockpit_Records_\(FileDateFormatter.dayStamp(from: now)).csv")
        try Data(csv.utf8).write(to: fileURL, options: [.atomic])
        return fileURL
    }

    // C6：FHIR-lite Observation Bundle 导出文件（标注非正式医疗交换，见 FHIRLiteExportService）。
    static func writeFHIRFile(json: String, now: Date = Date()) throws -> URL {
        let fileURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("CareCockpit_FHIRLite_\(FileDateFormatter.dayStamp(from: now)).json")
        try Data(json.utf8).write(to: fileURL, options: [.atomic])
        return fileURL
    }

    static func writePDFFile(markdown: String, now: Date = Date()) throws -> URL {
        let fileURL = FileManager.default.temporaryDirectory
            .appendingPathComponent("CareCockpit_DoctorVisitPacket_\(FileDateFormatter.dayStamp(from: now)).pdf")
        let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
        let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
        let text = markdown as NSString
        let margin: CGFloat = 36
        let footerHeight: CGFloat = 24
        let textRect = pageRect
            .insetBy(dx: margin, dy: margin)
            .insetBy(dx: 0, dy: footerHeight / 2)
        let attributes: [NSAttributedString.Key: Any] = [
            .font: UIFont.monospacedSystemFont(ofSize: 11, weight: .regular),
            .foregroundColor: UIColor.black
        ]
        let footerAttributes: [NSAttributedString.Key: Any] = [
            .font: UIFont.systemFont(ofSize: 9),
            .foregroundColor: UIColor.darkGray
        ]

        try renderer.writePDF(to: fileURL) { context in
            var remainingRange = NSRange(location: 0, length: text.length)
            while remainingRange.length > 0 {
                context.beginPage()
                AppConstants.reviewFooter.draw(
                    in: CGRect(x: margin, y: pageRect.maxY - margin + 8, width: pageRect.width - margin * 2, height: footerHeight),
                    withAttributes: footerAttributes
                )
                let framesetter = CTFramesetterCreateWithAttributedString(
                    NSAttributedString(string: text.substring(with: remainingRange), attributes: attributes)
                )
                let path = CGMutablePath()
                path.addRect(textRect)
                let frame = CTFramesetterCreateFrame(
                    framesetter,
                    CFRange(location: 0, length: remainingRange.length),
                    path,
                    nil
                )
                CTFrameDraw(frame, context.cgContext)
                let visibleRange = CTFrameGetVisibleStringRange(frame)
                if visibleRange.length == 0 {
                    break
                }
                remainingRange.location += visibleRange.length
                remainingRange.length -= visibleRange.length
            }
        }

        return fileURL
    }
}
