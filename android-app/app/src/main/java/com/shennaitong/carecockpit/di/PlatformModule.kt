package com.shennaitong.carecockpit.di

import com.shennaitong.carecockpit.platform.health.HealthDataProvider
import com.shennaitong.carecockpit.platform.health.NoopHealthDataProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// Platform 适配器的 DI 绑定（WS-0.3 / AD1）。
// 与 DataModule 分离，避免数据层与平台能力层耦合。
// 本波默认把 HealthDataProvider 绑定到降级实现 NoopHealthDataProvider（R12）；
// Wave 1 接入真实 Health Connect 后，仅替换此处绑定即可，Service 层不动。
@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {

    @Binds
    @Singleton
    abstract fun bindHealthDataProvider(impl: NoopHealthDataProvider): HealthDataProvider
}
