import Foundation
import LocalAuthentication

@MainActor
final class AppLockManager: ObservableObject {
    @Published var isUnlocked = false
    @Published var isAuthenticating = false
    @Published var errorMessage: String?

    static func canUseDeviceAuthentication() -> Bool {
        let context = LAContext()
        var error: NSError?
        return context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error)
    }

    func authenticate() {
        guard !isAuthenticating else { return }

        let context = LAContext()
        context.localizedCancelTitle = "取消"

        var error: NSError?
        guard context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) else {
            errorMessage = "这台设备还没设置 Face ID、Touch ID 或密码，暂时打不开验证。"
            isUnlocked = false
            return
        }

        isAuthenticating = true
        errorMessage = nil

        context.evaluatePolicy(
            .deviceOwnerAuthentication,
            localizedReason: "验证后才能查看记录。"
        ) { success, authenticationError in
            Task { @MainActor in
                self.isAuthenticating = false
                self.isUnlocked = success
                if !success {
                    self.errorMessage = authenticationError == nil
                        ? "验证没通过，记录还是隐藏的。"
                        : "验证没通过，记录还是隐藏的。"
                }
            }
        }
    }

    func lock() {
        isUnlocked = false
        errorMessage = nil
    }
}

