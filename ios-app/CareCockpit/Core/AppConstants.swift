import Foundation

enum AppConstants {
    static let appName = "Care Cockpit"
    static let backupVersion = 5
    static let schemaVersion = 4
    // X1 隐私叙事（数据主权在你）：保留不联网核心承诺，加入「健康数据可选接入、存本机」表述。
    // 与 Android AppConstants.PRIVACY_NOTE 逐字一致（契约 §3）。
    static let privacyNote = "数据主权在你：默认不联网、不上传、不统计，所有记录都存在你这台设备上。健康数据可选接入、默认关闭，导入后同样只存本机、绝不外传，随时可以删除。"
    // 数据源中心专用的健康导入说明，与 Android AppConstants.HEALTH_IMPORT_PRIVACY_NOTE 逐字一致。
    static let healthImportPrivacyNote = "睡眠接入是可选的，默认关闭。开启后 App 只读取系统里的睡眠数据并存到本机，绝不写回健康库，也不会联网上传。你可以随时关掉，或删掉已导入的数据。"
    static let backupPrivacyNotice = "备份文件包含个人状态、用药和复查相关记录，请只保存到可信位置。"
    static let reviewFooter = "个人记录，仅供复查沟通参考"
    static let medicalBoundaryNotice = "这里只帮你记录和整理状态，方便复查时和医生沟通，不提供诊断、处方或用药建议。具体用药方案请听医生的。"
    static let urgentHelpNotice = "如果出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请马上联系家人、医生或拨打急救电话。"
}
