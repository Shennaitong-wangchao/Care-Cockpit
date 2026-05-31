package com.shennaitong.carecockpit.core

// 对应 iOS Core/AppError.swift。本地化错误信息，文案与 iOS 保持一致。
sealed class AppError(override val message: String) : Exception() {
    data object ExportFailed : AppError("导出没成功，稍后再试一次。")
    data object ImportFailed : AppError("导入出了点问题，你原来的数据都还在，没被改动。")
    data class InvalidInput(val reason: String) : AppError(reason)

    val errorDescription: String get() = message
}
