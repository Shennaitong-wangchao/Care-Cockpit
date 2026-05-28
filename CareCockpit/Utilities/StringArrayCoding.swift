import Foundation

enum StringArrayCoding {
    static func decode(_ value: String) -> [String] {
        guard
            let data = value.data(using: .utf8),
            let decoded = try? JSONDecoder().decode([String].self, from: data)
        else {
            return []
        }
        return decoded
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

