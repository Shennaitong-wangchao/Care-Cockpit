import Foundation

// 危机时刻快拨服务（服务 D3）：把「拨号 / 发短信」收敛成可测的纯逻辑。
// 只负责构造 tel:/sms: URL 与降级判断，不直接触碰 UIApplication，便于单测（守 R12：号码缺失不崩）。
// tel: URL 在 iOS 上只会打开拨号盘、不会自动拨出，安全。
enum CrisisDialService {
    // 短信预填的默认求助文案。中性、不诊断、不替对方决策（守 R5/R7）。
    static let defaultHelpMessage = "我现在状态不太好，需要你的帮助。方便的话，请尽快联系我或过来一下。"

    // 一次快拨的结果：要么给出可打开的 URL，要么提示号码缺失、引导去填。
    enum Action: Equatable {
        case open(URL)
        case missingNumber
    }

    // 清洗电话号码：保留数字与开头的 +，去掉空格、连字符、括号等。
    // 返回 nil 表示清洗后为空（视为号码缺失）。
    static func sanitizedPhone(_ phone: String?) -> String? {
        guard let phone else { return nil }
        var digits = ""
        for (index, character) in phone.enumerated() {
            if character.isNumber {
                digits.append(character)
            } else if character == "+" && index == 0 {
                // 仅允许号码最前面的国际区号 +。
                digits.append(character)
            }
        }
        return digits.isEmpty ? nil : digits
    }

    // 构造拨号动作。号码缺失 → .missingNumber（UI 据此引导去填，不崩）。
    static func callAction(phone: String?) -> Action {
        guard let sanitized = sanitizedPhone(phone),
              let url = URL(string: "tel:\(sanitized)") else {
            return .missingNumber
        }
        return .open(url)
    }

    // 构造短信动作，body 预填求助文案。号码缺失 → .missingNumber。
    static func messageAction(phone: String?, body: String = defaultHelpMessage) -> Action {
        guard let sanitized = sanitizedPhone(phone) else {
            return .missingNumber
        }
        // body 需做查询参数编码，中文/空格才能正确进入短信草稿。
        let encodedBody = body.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        guard let url = URL(string: "sms:\(sanitized)&body=\(encodedBody)") else {
            return .missingNumber
        }
        return .open(url)
    }

    // 急救号码拨号动作。急救号码是固定常量，正常不会缺失。
    static func emergencyServiceAction() -> Action {
        callAction(phone: AppConstants.emergencyServiceNumber)
    }
}
