package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.AppConstants
import java.net.URLEncoder

// 危机时刻快拨服务（服务 D3）：把「拨号 / 发短信」收敛成可测的纯逻辑。
// 镜像 iOS Services/Safety/CrisisDialService.swift，逐方法对齐（守 R9）。
// 只负责构造 tel:/sms: URI 字符串与降级判断，不直接触碰 Android Intent/Context，便于单测（守 R12：号码缺失不崩）。
// tel: URI 经 ACTION_DIAL 只会打开拨号盘、不会自动拨出，安全。
object CrisisDialService {
    // 短信预填的默认求助文案。中性、不诊断、不替对方决策（守 R5/R7）。与 iOS defaultHelpMessage 逐字一致。
    const val DEFAULT_HELP_MESSAGE =
        "我现在状态不太好，需要你的帮助。方便的话，请尽快联系我或过来一下。"

    // 一次快拨的结果：要么给出可打开的 URI，要么提示号码缺失、引导去填。对应 iOS Action 枚举。
    sealed interface Action {
        // 可直接交给 Intent 打开的 URI 字符串（tel:/sms:）。
        data class Open(val uri: String) : Action
        // 号码缺失：UI 据此引导用户去填，不崩。
        data object MissingNumber : Action
    }

    // 清洗电话号码：保留数字与开头的 +，去掉空格、连字符、括号等。
    // 返回 null 表示清洗后为空（视为号码缺失）。逻辑与 iOS sanitizedPhone 对齐。
    fun sanitizedPhone(phone: String?): String? {
        if (phone == null) return null
        val digits = StringBuilder()
        phone.forEachIndexed { index, character ->
            when {
                character.isDigit() -> digits.append(character)
                // 仅允许号码最前面的国际区号 +。
                character == '+' && index == 0 -> digits.append(character)
            }
        }
        return if (digits.isEmpty()) null else digits.toString()
    }

    // 构造拨号动作。号码缺失 → MissingNumber（UI 据此引导去填，不崩）。
    fun callAction(phone: String?): Action {
        val sanitized = sanitizedPhone(phone) ?: return Action.MissingNumber
        return Action.Open("tel:$sanitized")
    }

    // 构造短信动作，body 预填求助文案。号码缺失 → MissingNumber。
    // body 做查询参数编码，中文/空格才能正确进入短信草稿（对应 iOS addingPercentEncoding）。
    fun messageAction(phone: String?, body: String = DEFAULT_HELP_MESSAGE): Action {
        val sanitized = sanitizedPhone(phone) ?: return Action.MissingNumber
        val encodedBody = runCatching {
            // URLEncoder 把空格编码成 +，短信 body 需要 %20，这里替换回来与 iOS urlQueryAllowed 对齐。
            URLEncoder.encode(body, "UTF-8").replace("+", "%20")
        }.getOrDefault("")
        return Action.Open("smsto:$sanitized?body=$encodedBody")
    }

    // 急救号码拨号动作。急救号码是固定常量，正常不会缺失。对应 iOS emergencyServiceAction。
    fun emergencyServiceAction(): Action = callAction(AppConstants.EMERGENCY_SERVICE_NUMBER)
}
