import SwiftUI

struct LockView: View {
    @ObservedObject var lockManager: AppLockManager

    var body: some View {
        VStack(spacing: 22) {
            Spacer()

            Image(systemName: "lock.shield")
                .font(.system(size: 56, weight: .regular))
                .foregroundStyle(Color.accentColor)
                .accessibilityHidden(true)

            VStack(spacing: 8) {
                Text("Care Cockpit 已锁定")
                    .font(.title.bold())
                    .multilineTextAlignment(.center)

                Text("验证通过后再查看本机记录。")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)

                Text("紧急情况下请联系家人、医生或急救。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }

            if let errorMessage = lockManager.errorMessage {
                SafetyBanner(text: errorMessage, style: .notice)
                    .padding(.horizontal)
            }

            Button {
                lockManager.authenticate()
            } label: {
                Label(lockManager.isAuthenticating ? "验证中" : "解锁", systemImage: "faceid")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .disabled(lockManager.isAuthenticating)
            .padding(.horizontal)

            Spacer()
        }
        .padding()
        .background(Color(uiColor: .systemGroupedBackground))
        .onAppear {
            lockManager.authenticate()
        }
    }
}

#Preview {
    LockView(lockManager: AppLockManager())
}
