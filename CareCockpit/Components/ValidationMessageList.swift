import SwiftUI

struct ValidationMessageList: View {
    let messages: [ValidationMessage]

    var body: some View {
        if !messages.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(messages) { message in
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: message.severity == .error ? "exclamationmark.circle" : "info.circle")
                            .foregroundStyle(message.severity == .error ? .orange : .blue)
                            .accessibilityHidden(true)
                        Text(message.text)
                            .font(.callout)
                            .foregroundStyle(.primary)
                    }
                }
            }
            .padding(.vertical, 4)
        }
    }
}

