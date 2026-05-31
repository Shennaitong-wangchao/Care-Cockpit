package com.shennaitong.carecockpit.core

// 对应 iOS Core/AppConstants.swift。集中存放跨模块复用的文案与版本号。
object AppConstants {
    const val APP_NAME = "Care Cockpit"
    // Wave 3：新增 SafetyCard/EmergencyInfoCard/ExportProfile 三个模型进备份，版本号统一抬升。
    // 与 iOS AppConstants.backupVersion / schemaVersion 逐值对齐。
    const val BACKUP_VERSION = 6
    const val SCHEMA_VERSION = 5
    // X1 隐私叙事（数据主权在你）：保留不联网核心承诺，加入「健康数据可选接入、存本机」表述。
    // 与 iOS AppConstants.privacyNote 逐字一致（契约 §3）。
    const val PRIVACY_NOTE =
        "数据主权在你：默认不联网、不上传、不统计，所有记录都存在你这台设备上。健康数据可选接入、默认关闭，导入后同样只存本机、绝不外传，随时可以删除。"
    // 数据源中心专用的健康导入说明，与 iOS AppConstants.healthImportPrivacyNote 逐字一致。
    const val HEALTH_IMPORT_PRIVACY_NOTE =
        "睡眠接入是可选的，默认关闭。开启后 App 只读取系统里的睡眠数据并存到本机，绝不写回健康库，也不会联网上传。你可以随时关掉，或删掉已导入的数据。"
    const val BACKUP_PRIVACY_NOTICE = "备份文件包含个人状态、用药和复查相关记录，请只保存到可信位置。"
    const val REVIEW_FOOTER = "个人记录，仅供复查沟通参考"
    const val MEDICAL_BOUNDARY_NOTICE =
        "这里只帮你记录和整理状态，方便复查时和医生沟通，不提供诊断、处方或用药建议。具体用药方案请听医生的。"
    const val URGENT_HELP_NOTICE =
        "如果出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请马上联系家人、医生或拨打急救电话。"
    // 急救号码（中国大陆医疗急救）。危机界面「立即拨打急救」固定走这个号，永远置顶（R7）。
    // 号码作为常量集中管理，便于后续按地区扩展，与 iOS AppConstants.emergencyServiceNumber 对齐。
    const val EMERGENCY_SERVICE_NUMBER = "120"
    const val EMERGENCY_SERVICE_LABEL = "急救电话 120"
    // 危机界面顶部固定提示：永远把「联系医生/急救」放在最显眼处，不充当干预者（R7）。
    // 与 iOS AppConstants.crisisTopNotice 逐字一致。
    const val CRISIS_TOP_NOTICE =
        "如果有紧急危险，请立刻拨打急救电话或联系医生。下面是你提前为自己准备的应急信息。"
}
