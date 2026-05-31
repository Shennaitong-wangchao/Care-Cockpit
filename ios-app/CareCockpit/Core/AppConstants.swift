import Foundation

enum AppConstants {
    static let appName = "Care Cockpit"
    // Wave 3：新增 SafetyCard/EmergencyInfoCard/ExportProfile 三个模型进备份，版本号统一抬升。
    static let backupVersion = 6
    static let schemaVersion = 5
    // X1 隐私叙事（数据主权在你）：保留不联网核心承诺，加入「健康数据可选接入、存本机」表述。
    // 与 Android AppConstants.PRIVACY_NOTE 逐字一致（契约 §3）。
    // 注意：以下文案会写入导出报告/JSON（数据层），必须确定性中文、与 Android 逐字一致，故不走 String Catalog。
    // 报告文档的双语化作为后续工作（见 docs 审计说明），UI 屏显文案由 SwiftUI Text 自动本地化覆盖。
    static let privacyNote = "数据主权在你：默认不联网、不上传、不统计，所有记录都存在你这台设备上。健康数据可选接入、默认关闭，导入后同样只存本机、绝不外传，随时可以删除。"
    // 数据源中心专用的健康导入说明，与 Android AppConstants.HEALTH_IMPORT_PRIVACY_NOTE 逐字一致。
    static let healthImportPrivacyNote = "睡眠接入是可选的，默认关闭。开启后 App 只读取系统里的睡眠数据并存到本机，绝不写回健康库，也不会联网上传。你可以随时关掉，或删掉已导入的数据。"
    static let backupPrivacyNotice = "备份文件包含个人状态、用药和复查相关记录，请只保存到可信位置。"
    static let reviewFooter = "个人记录，仅供复查沟通参考"
    static let medicalBoundaryNotice = "这里只帮你记录和整理状态，方便复查时和医生沟通，不提供诊断、处方或用药建议。具体用药方案请听医生的。"
    static let urgentHelpNotice = "如果出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请马上联系家人、医生或拨打急救电话。"
    // 急救号码（中国大陆医疗急救）。危机界面「立即拨打急救」固定走这个号，永远置顶（R7）。
    // 号码作为常量集中管理，便于后续按地区扩展，与 Android AppConstants.EMERGENCY_SERVICE_NUMBER 对齐。
    static let emergencyServiceNumber = "120"
    // 以下两条仅用于危机界面屏显（不进报告/不被测试断言），走 String Catalog 双语。
    static var emergencyServiceLabel: String {
        String(localized: "急救电话 120", comment: "急救电话按钮文案")
    }
    // 危机界面顶部固定提示：永远把「联系医生/急救」放在最显眼处，不充当干预者（R7）。
    static var crisisTopNotice: String {
        String(localized: "如果有紧急危险，请立刻拨打急救电话或联系医生。下面是你提前为自己准备的应急信息。", comment: "危机界面顶部固定提示")
    }
}
