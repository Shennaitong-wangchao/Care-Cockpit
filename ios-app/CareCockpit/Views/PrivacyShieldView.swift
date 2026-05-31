import SwiftUI

struct PrivacyShieldView: View {
    var body: some View {
        ZStack {
            Color(uiColor: .systemGroupedBackground)
                .ignoresSafeArea()

            VStack(spacing: 14) {
                Image(systemName: "lock.fill")
                    .font(.system(size: 42, weight: .regular))
                    .foregroundStyle(Color.accentColor)
                    .accessibilityHidden(true)

                Text("已保护")
                    .font(.title3.bold())

                Text("回来后再验证一下就能继续了。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }
            .multilineTextAlignment(.center)
            .padding()
        }
    }
}

#Preview {
    PrivacyShieldView()
}
