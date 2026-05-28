import Foundation

enum AppError: LocalizedError, Equatable {
    case exportFailed
    case importFailed
    case invalidInput(String)

    var errorDescription: String? {
        switch self {
        case .exportFailed:
            return "导出失败，请稍后再试。"
        case .importFailed:
            return "导入过程中发生错误，现有数据未被修改。"
        case .invalidInput(let message):
            return message
        }
    }
}
