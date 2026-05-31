package com.shennaitong.carecockpit.domain.validation

import java.util.UUID

// 对应 iOS Services/Validation/ValidationMessage.swift。
enum class ValidationSeverity { WARNING, ERROR }

data class ValidationMessage(
    val severity: ValidationSeverity,
    val text: String,
    val id: UUID = UUID.randomUUID()
) {
    companion object {
        fun warning(text: String) = ValidationMessage(ValidationSeverity.WARNING, text)
        fun error(text: String) = ValidationMessage(ValidationSeverity.ERROR, text)
    }
}

// 对应 iOS Array<ValidationMessage>.hasErrors。
val List<ValidationMessage>.hasErrors: Boolean
    get() = any { it.severity == ValidationSeverity.ERROR }
