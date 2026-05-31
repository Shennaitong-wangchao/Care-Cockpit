import Foundation

enum AppError: LocalizedError, Equatable {
    case exportFailed
    case importFailed
    case invalidInput(String)

    var errorDescription: String? {
        switch self {
        case .exportFailed:
            return "导出没成功，稍后再试一次。"
        case .importFailed:
            return "导入出了点问题，你原来的数据都还在，没被改动。"
        case .invalidInput(let message):
            return message
        }
    }
}
