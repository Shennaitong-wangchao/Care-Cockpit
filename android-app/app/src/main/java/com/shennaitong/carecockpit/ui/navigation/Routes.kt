package com.shennaitong.carecockpit.ui.navigation

// 应用内所有导航路由集中定义。对应 iOS 的 NavigationStack push 目标与 TabView。
object Routes {
    // 底部 Tab（对应 iOS MainTab）。
    const val DASHBOARD = "dashboard"
    const val RECORDS = "records"
    const val REPORT = "report"
    const val SETTINGS = "settings"

    // 记录模块二级页（对应 RecordsHomeView push 的列表）。
    const val CHECK_IN_LIST = "checkin_list"
    const val EPISODE_LIST = "episode_list"
    const val MEDICATION_LIST = "medication_list"
    const val SLEEP_LIST = "sleep_list"
    const val FRICTION_LIST = "friction_list"
    const val PHARMACY = "pharmacy"

    // A3 语音速记：按住说话 → 设备端转写 → 草稿预览 → 确认才落库。
    const val VOICE_QUICK_NOTE = "voice_quick_note"

    // 表单页：?id= 为空表示新增，有值表示编辑（对应 iOS sheet 传入可选 model）。
    const val CHECK_IN_FORM = "checkin_form"
    const val EPISODE_FORM = "episode_form"
    const val MEDICATION_FORM = "medication_form"
    const val SLEEP_FORM = "sleep_form"
    const val FRICTION_FORM = "friction_form"

    // 其他页面。
    const val TRENDS = "trends"
    // B 桶「给自己看」自我洞察聚合页（叠合时间轴 + 洞察卡 + 月度回顾）。
    const val INSIGHTS = "insights"
    const val REPORT_PREVIEW = "report_preview"
    const val WEEKLY_REVIEW = "weekly_review"
    const val SAFETY_PLAN = "safety_plan"
    // Wave 3 危机时刻（D1/D4 一屏危机界面 / D5 安全卡多卡片 / D6 离线急救信息卡）。
    const val CRISIS = "crisis"
    const val SAFETY_CARDS = "safety_cards"
    const val EMERGENCY_INFO = "emergency_info"
    const val BACKUP_RESTORE = "backup_restore"
    const val REMINDER_SETTINGS = "reminder_settings"
    // X2 数据源与权限中心（对应 iOS DataSourceView）。
    const val DATA_SOURCE = "data_source"

    const val ARG_ID = "id"

    fun form(base: String, id: String? = null): String =
        if (id == null) base else "$base?$ARG_ID=$id"
}
