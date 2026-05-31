import Foundation

enum StringArrayCoding {
    // 解码失败时回退到空数组，避免老数据或脏数据导致整个 SwiftData 对象加载崩溃。
    static func decode(_ value: String) -> [String] {
        if value.isEmpty { return [] }
        guard let data = value.data(using: .utf8) else { return [] }
        do {
            return try JSONDecoder().decode([String].self, from: data)
        } catch {
            assertionFailure("StringArrayCoding decode failed for value: \(value), error: \(error)")
            return []
        }
    }

    static func encode(_ values: [String]) -> String {
        guard
            let data = try? JSONEncoder().encode(values),
            let string = String(data: data, encoding: .utf8)
        else {
            return "[]"
        }
        return string
    }
}

