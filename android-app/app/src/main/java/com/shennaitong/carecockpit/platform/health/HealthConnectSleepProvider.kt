package com.shennaitong.carecockpit.platform.health

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

// A1 睡眠自动填充的真实 Health Connect 适配器（契约 §1.1）。
// 实现 HealthDataProvider，对应 iOS HealthKitSleepProvider，方法语义逐一对齐（R9）。
//
// 红线遵守：
// - R1/R2：仅请求 READ_SLEEP，绝不声明/请求写权限，读出的数据只交给本机 SleepImportService 落库，不外传。
// - R12：Health Connect 不可用（系统过低 / 未安装 / 需更新）时所有方法安全降级——
//   isAvailable=false、状态 unavailable、读取返回空列表、绝不抛异常导致崩溃。
//
// 兼容性说明：Health Connect SDK 自身要求 minSdk 26，本 App minSdk 24。
// manifest 用 overrideLibrary 让合并通过；运行时这里用 Build.VERSION.SDK_INT >= O 兜底，
// 低于 26 的设备直接判不可用，绝不触碰任何 Health Connect 类，规避 NoClassDefFound 风险。
@Singleton
class HealthConnectSleepProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : HealthDataProvider {

    // 仅读睡眠的权限集合。供本类与 X2 数据源中心 UI 构建权限请求合约复用（只读，绝不含写权限）。
    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    // Health Connect 要求 API 26+；低版本直接判不可用，避免加载 HC 类。
    private val isPlatformSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    // SDK 当前是否可用（已安装且无需更新）。getSdkStatus 在低版本同样安全，但仍以平台判断兜底。
    private fun sdkStatus(): Int =
        if (!isPlatformSupported) HealthConnectClient.SDK_UNAVAILABLE
        else HealthConnectClient.getSdkStatus(context)

    // 仅在确实可用时创建 client；不可用 / 创建失败一律返回 null，让上层走降级分支。
    private fun clientOrNull(): HealthConnectClient? =
        if (sdkStatus() != HealthConnectClient.SDK_AVAILABLE) null
        else try {
            HealthConnectClient.getOrCreate(context)
        } catch (e: Exception) {
            // getOrCreate 在 provider 缺失/异常时可能抛错——吞掉并降级（R12）。
            null
        }

    // 设备/系统是否具备读取健康数据的能力（已安装可用的 Health Connect）。
    override fun isAvailable(): Boolean =
        sdkStatus() == HealthConnectClient.SDK_AVAILABLE

    // 查询当前授权状态，不触发系统弹窗。
    // 不可用 → unavailable；可用但未授予睡眠读权限 → notDetermined；已授予 → authorized。
    // 说明：Health Connect 不单独暴露「用户已拒绝」态，未授予一律按 notDetermined，由 UI 引导再次请求（对齐 iOS notDetermined/denied 语义的可用子集）。
    override suspend fun authorizationStatus(): HealthAuthStatus {
        val client = clientOrNull() ?: return HealthAuthStatus.unavailable
        return try {
            val granted = client.permissionController.getGrantedPermissions()
            if (granted.containsAll(requiredPermissions)) HealthAuthStatus.authorized
            else HealthAuthStatus.notDetermined
        } catch (e: Exception) {
            HealthAuthStatus.unavailable
        }
    }

    // 「请求授权」的可降级落点：Health Connect 的权限弹窗必须由 Activity 级 ActivityResultLauncher
    // 通过 PermissionController.createRequestPermissionResultContract() 发起（这是 X2 数据源中心 UI 的职责）。
    // 本适配器无 Activity 上下文，故此处不弹 UI，只复查当前授权结果并返回是否已授予，保持 provider 无头可测。
    // 调用约定：UI 层先用上面的 requiredPermissions 启动系统合约，用户操作后再读 authorizationStatus / 本方法确认结果。
    override suspend fun requestAuthorization(): Boolean =
        authorizationStatus() == HealthAuthStatus.authorized

    // 读取自 since 起的睡眠片段。每条 SleepSessionRecord 已是一段连续睡眠，直接映射为一个 ImportedSleepSample。
    // 未授权 / 不可用 / 任何异常 → 返回空列表，绝不抛出（守 R12，调用方无需 try/catch）。
    override suspend fun readSleepSessions(since: Instant): List<ImportedSleepSample> {
        val client = clientOrNull() ?: return emptyList()
        return try {
            // 二次确认已授权，避免无权限读取抛 SecurityException。
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(requiredPermissions)) return emptyList()

            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.after(since)
                )
            )
            response.records.map { record ->
                ImportedSleepSample(
                    // metadata.id 是 Health Connect 分配的稳定唯一 ID，作为去重键（对应 iOS HK sample UUID）。
                    externalId = record.metadata.id,
                    start = record.startTime,
                    end = record.endTime,
                    // 来源 App 包名（如某睡眠 App / 手表伴侣 App），可空。
                    sourceApp = record.metadata.dataOrigin.packageName
                )
            }
        } catch (e: Exception) {
            // 权限被撤销 / IO / 远端异常等一律降级为空，不打断手录流程。
            emptyList()
        }
    }
}
