import SwiftUI

// MARK: - Color(hex:) 初始化器
// 仓库此前没有 hex 颜色初始化器，这里补一个，便于设计 Token 逐字段镜像 Android 的 Color.kt 色值。

extension Color {
    /// 用 0xRRGGBB 形式的十六进制构造颜色。
    /// - Parameters:
    ///   - hex: 形如 0xF7F5F2 的 RGB 值（高位忽略）。
    ///   - opacity: 不透明度，默认 1。
    init(hex: UInt32, opacity: Double = 1) {
        let red = Double((hex >> 16) & 0xFF) / 255.0
        let green = Double((hex >> 8) & 0xFF) / 255.0
        let blue = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: red, green: green, blue: blue, opacity: opacity)
    }
}

// MARK: - 设计 Token（WS-0.1）
// 唯一事实源 = Android ui/theme/Color.kt 的色值（见 WAVE0_CONTRACT §4），iOS 在此逐字段镜像。
// 本波只提供 Token，不替换现有 View 的硬编码颜色，避免破坏既有 UI。后续波次再逐步迁移。

enum DesignTokens {

    // MARK: 颜色（亮/暗双主题，与 Android 同值）
    enum Colors {
        /// 亮色主题。
        enum Light {
            static let accent = Color(hex: 0x4A7C8C)
            static let background = Color(hex: 0xF7F5F2)
            static let surface = Color(hex: 0xFFFFFF)
            static let surfaceVariant = Color(hex: 0xEDEAE4)
            static let onSurface = Color(hex: 0x1F2123)
            static let onSurfaceVariant = Color(hex: 0x55595E)
        }

        /// 暗色主题。
        enum Dark {
            static let accent = Color(hex: 0x7FB3C4)
            static let background = Color(hex: 0x15171A)
            static let surface = Color(hex: 0x1E2125)
            static let surfaceVariant = Color(hex: 0x2A2E33)
            static let onSurface = Color(hex: 0xE6E8EA)
            static let onSurfaceVariant = Color(hex: 0xB0B4B9)
        }

        /// 语义色（两端一致，不区分亮暗）。
        static let success = Color(hex: 0x3E8E5A)
        static let notice = Color(hex: 0xB8860B)
        static let error = Color(hex: 0xB3261E)
    }

    // MARK: 圆角（双端统一 pt/dp）
    enum CornerRadius {
        static let sm: CGFloat = 8
        static let md: CGFloat = 12
        static let lg: CGFloat = 16
    }

    // MARK: 字号（沿用 Android Type.kt 的字号刻度）
    enum FontSize {
        static let headlineSmall: CGFloat = 22
        static let titleLarge: CGFloat = 20
        static let titleMedium: CGFloat = 17
        static let bodyLarge: CGFloat = 16
        static let bodyMedium: CGFloat = 14
        static let labelMedium: CGFloat = 12
    }
}

// MARK: - 间距 Token（独立 Spacing enum，双端统一 xs..xxl）
enum Spacing {
    static let xs: CGFloat = 4
    static let sm: CGFloat = 8
    static let md: CGFloat = 12
    static let lg: CGFloat = 16
    static let xl: CGFloat = 24
    static let xxl: CGFloat = 32
}
