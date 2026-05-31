package com.shennaitong.carecockpit.core

// 对应 iOS Core/AppConstants.swift。集中存放跨模块复用的文案与版本号。
object AppConstants {
    const val APP_NAME = "Care Cockpit"
    const val BACKUP_VERSION = 5
    const val SCHEMA_VERSION = 4
    const val PRIVACY_NOTE = "当前版本所有数据仅保存在本机，不联网、不上传、不统计。"
    const val BACKUP_PRIVACY_NOTICE = "备份文件包含个人状态、用药和复查相关记录，请只保存到可信位置。"
    const val REVIEW_FOOTER = "个人记录，仅供复查沟通参考"
    const val MEDICAL_BOUNDARY_NOTICE =
        "这里只帮你记录和整理状态，方便复查时和医生沟通，不提供诊断、处方或用药建议。具体用药方案请听医生的。"
    const val URGENT_HELP_NOTICE =
        "如果出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请马上联系家人、医生或拨打急救电话。"
}
