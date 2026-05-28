import SwiftUI

struct SafetyBanner: View {
    enum Style {
        case calm
        case notice
        case medication
        case urgent

        var icon: String {
            switch self {
            case .calm:
                return "checkmark.circle"
            case .notice:
                return "info.circle"
            case .medication:
                return "pills"
            case .urgent:
                return "exclamationmark.triangle"
            }
        }

        var tint: Color {
            switch self {
            case .calm:
                return .green
            case .notice:
                return .blue
            case .medication:
                return .teal
            case .urgent:
                return .orange
            }
        }
    }

    let text: String
    var style: Style = .notice

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: style.icon)
                .foregroundStyle(style.tint)
                .font(.title3)
                .accessibilityHidden(true)
            Text(text)
                .font(.callout)
                .foregroundStyle(.primary)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(12)
        .background(style.tint.opacity(0.10))
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
    }
}

#Preview {
    SafetyBanner(
        text: "本 App 只记录用药情况，不提供加药、减药、停药建议。请严格遵医嘱，用药调整请咨询医生。",
        style: .medication
    )
    .padding()
}

