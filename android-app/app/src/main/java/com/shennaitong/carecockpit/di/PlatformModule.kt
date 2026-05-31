package com.shennaitong.carecockpit.di

import com.shennaitong.carecockpit.platform.health.HealthConnectSleepProvider
import com.shennaitong.carecockpit.platform.health.HealthDataProvider
import com.shennaitong.carecockpit.domain.service.SleepImporter
import com.shennaitong.carecockpit.domain.service.UnavailableSleepImporter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// Platform 适配器的 DI 绑定（WS-0.3 / AD1）。
// 与 DataModule 分离，避免数据层与平台能力层耦合。
// Wave 1：把 HealthDataProvider 绑定到真实的 HealthConnectSleepProvider。
// 该实现「自降级」——Health Connect 不可用（系统过低 / 未安装 / 需更新 / 未授权）时
// isAvailable=false、读取返回空列表、绝不抛异常（R12）。因此直接绑定即可在能力缺失时优雅降级，
// 且能响应运行时变化（用户事后安装 Health Connect），优于「注入时按 isAvailable 二选一」会留下的过期单例。
// NoopHealthDataProvider 仍保留在代码库，作为单测与极端兜底的降级实现。
@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {

    @Binds
    @Singleton
    abstract fun bindHealthDataProvider(impl: HealthConnectSleepProvider): HealthDataProvider

    // X2 数据源中心的「立即同步」入口。本波默认绑降级占位实现（永远 Unavailable）；
    // A1 SleepImportService adapter 落地后切换到真实实现即可（见 SleepImporter 顶部 TODO）。
    @Binds
    @Singleton
    abstract fun bindSleepImporter(impl: UnavailableSleepImporter): SleepImporter
}
