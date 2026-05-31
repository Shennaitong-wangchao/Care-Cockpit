package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

// 对应 iOS Models/StudyFrictionLog.swift。学习启动摩擦记录。
@Entity(tableName = "study_friction_logs")
data class StudyFrictionLogEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val time: Instant = Instant.now(),
    val subject: String? = null,
    val plannedTask: String = "",
    val frictionTypes: List<String> = emptyList(),
    val minimumNextStep: String = "只打开书",
    val completedMinimumStep: Boolean = false,
    val note: String = "",
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)
