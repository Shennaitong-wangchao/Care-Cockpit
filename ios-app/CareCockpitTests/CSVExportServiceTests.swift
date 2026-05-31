import XCTest
@testable import CareCockpit

// C6 CSV 导出测试：字段完整性、表头与数据列对齐、RFC4180 转义、多值分号连接。
final class CSVExportServiceTests: XCTestCase {

    // 转义：含逗号/引号/换行的字段整体加引号，内部引号翻倍。
    func testEscapeQuotesFieldsWithSpecialChars() {
        XCTAssertEqual(CSVExportService.escape("plain"), "plain")
        XCTAssertEqual(CSVExportService.escape("a,b"), "\"a,b\"")
        XCTAssertEqual(CSVExportService.escape("say \"hi\""), "\"say \"\"hi\"\"\"")
        XCTAssertEqual(CSVExportService.escape("line1\nline2"), "\"line1\nline2\"")
    }

    // 每段表头列数与数据行列数一致（字段完整性核心断言）。
    func testSectionHeaderAndRowColumnsMatch() {
        let checkIn = DailyCheckIn(moodScore: 6, anxietyScore: 4, note: "今天还行", tags: ["平静"])
        let episode = AnxietyEpisode(intensity: 7, symptoms: ["心悸"], triggers: ["考试"])
        let med = MedicationLog(medicineName: "示例药", doseText: "1 片")
        let sleep = SleepSession(startTime: Date(), endTime: Date().addingTimeInterval(3600 * 8))
        let friction = StudyFrictionLog(plannedTask: "复习", frictionTypes: ["拖延"])

        let sections = [
            CSVExportService.checkInSection([checkIn]),
            CSVExportService.episodeSection([episode]),
            CSVExportService.medicationSection([med]),
            CSVExportService.sleepSection([sleep]),
            CSVExportService.frictionSection([friction])
        ]
        for section in sections {
            for row in section.rows {
                XCTAssertEqual(row.count, section.header.count,
                               "段「\(section.title)」数据列数与表头不符")
            }
        }
    }

    // 整体导出：含五段标题、BOM、含逗号的备注被正确转义。
    func testExportContainsAllSectionsAndEscapesCommas() {
        let checkIn = DailyCheckIn(note: "有逗号, 在这里")
        let csv = CSVExportService.export(
            checkIns: [checkIn], episodes: [], medications: [],
            frictions: [], sleepSessions: []
        )
        XCTAssertTrue(csv.hasPrefix("\u{FEFF}"), "应带 UTF-8 BOM")
        for title in ["# 每日打卡", "# 焦虑发作", "# 用药记录", "# 睡眠记录", "# 学习启动"] {
            XCTAssertTrue(csv.contains(title), "缺少分段标题 \(title)")
        }
        XCTAssertTrue(csv.contains("\"有逗号, 在这里\""), "含逗号字段未被引号转义")
    }

    // 多值列表用分号连接，不与 CSV 逗号分隔冲突。
    func testMultiValueListJoinedBySemicolon() {
        let episode = AnxietyEpisode(symptoms: ["心悸", "出汗"], triggers: ["考试"])
        let section = CSVExportService.episodeSection([episode])
        let rendered = CSVExportService.render(section)
        XCTAssertTrue(rendered.contains("心悸;出汗"), "多值未用分号连接：\(rendered)")
    }

    // 空数据：仍输出每段表头，结构稳定。
    func testEmptyDataStillEmitsHeaders() {
        let csv = CSVExportService.export(
            checkIns: [], episodes: [], medications: [], frictions: [], sleepSessions: []
        )
        XCTAssertTrue(csv.contains("id,date,moodScore"), "空数据应仍含每日打卡表头")
    }
}
