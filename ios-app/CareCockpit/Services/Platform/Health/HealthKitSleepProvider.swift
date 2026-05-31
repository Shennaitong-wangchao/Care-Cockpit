import Foundation

// MARK: - HealthKit 睡眠适配器（A1 / 契约 §1.1，AD1 平台隔离）
// 用 HKHealthStore + HKSampleQuery 读 HKCategoryType.sleepAnalysis，把「睡着」阶段重建成整觉。
//
// 红线遵守：
// - R1/R2：只读不写、只落本机。仅向 HealthKit 请求**读**权限（toShare 传空集），绝不写健康库。
// - R12：无 HealthKit 框架（如某些模拟器/测试目标）→ 整类降级为「不可用」，read 返回空不抛、不崩。
//        框架在但能力不可用/未授权 → 同样优雅降级。
// - R9：与 Android HealthConnectSleepProvider 行为对齐，合并逻辑共用 SleepSampleMerger 规格。
//
// Service 层只依赖 HealthDataProviding 协议，本类是其唯一真实实现；能力缺失时上层回退 NoopHealthDataProvider。

#if canImport(HealthKit)
import HealthKit

struct HealthKitSleepProvider: HealthDataProviding {
    private let store: HKHealthStore

    init() {
        self.store = HKHealthStore()
    }

    /// 睡眠分析类别类型。设备不支持健康数据时，HKHealthStore 也无法提供，故配合 isAvailable 一起判断。
    private var sleepType: HKCategoryType? {
        HKCategoryType.categoryType(forIdentifier: .sleepAnalysis)
    }

    /// 设备是否支持 HealthKit 数据读取（iPad 部分机型不支持）。
    func isAvailable() -> Bool {
        HKHealthStore.isHealthDataAvailable()
    }

    /// 查询睡眠类型的授权状态并映射到双端统一枚举。
    /// 注意：出于隐私，HealthKit 对**读**权限不暴露「已授权」与「已拒绝」的区别——
    /// 未拒绝时一律回 .notDetermined（不能据此判断是否真授权，只能据此决定是否还值得弹窗）。
    func authorizationStatus() async -> HealthAuthStatus {
        guard isAvailable(), let sleepType else { return .unavailable }
        switch store.authorizationStatus(for: sleepType) {
        case .sharingAuthorized:
            return .authorized
        case .sharingDenied:
            return .denied
        case .notDetermined:
            return .notDetermined
        @unknown default:
            return .notDetermined
        }
    }

    /// 发起授权请求：只读睡眠分析（toShare 为空集，确保绝不申请写权限）。
    /// 返回是否「拿到可用的读权限」——以请求后能否真正读到（或被系统判定不可读）为准。
    /// 因 HealthKit 不直接暴露读授权结果，这里以「请求调用未抛错」近似为成功，真正能否读由 readSleepSessions 决定。
    func requestAuthorization() async -> Bool {
        guard isAvailable(), let sleepType else { return false }
        let readTypes: Set<HKObjectType> = [sleepType]
        do {
            try await store.requestAuthorization(toShare: [], read: readTypes)
            return true
        } catch {
            // 授权流程异常（用户取消、系统错误）→ 视为未授权，交由上层降级（R12）。
            return false
        }
    }

    /// 读取自 `since` 起的睡眠片段，过滤出「睡着」阶段后用 SleepSampleMerger 合并成整觉。
    /// 不可用/无类型时返回空数组（不抛），让上层回退纯手录路径（R12）。
    func readSleepSessions(since: Date) async throws -> [ImportedSleepSample] {
        guard isAvailable(), let sleepType else { return [] }

        let predicate = HKQuery.predicateForSamples(withStart: since, end: nil, options: [.strictStartDate])
        let sort = NSSortDescriptor(key: HKSampleSortIdentifierStartDate, ascending: true)

        let samples: [HKCategorySample] = try await withCheckedThrowingContinuation { continuation in
            let query = HKSampleQuery(
                sampleType: sleepType,
                predicate: predicate,
                limit: HKObjectQueryNoLimit,
                sortDescriptors: [sort]
            ) { _, results, error in
                if let error {
                    continuation.resume(throwing: error)
                    return
                }
                continuation.resume(returning: (results as? [HKCategorySample]) ?? [])
            }
            store.execute(query)
        }

        // 仅保留 asleep* 阶段（inBed/awake 不计睡眠时长，契约 §1.1）。
        let intervals = samples
            .filter { Self.isAsleepValue($0.value) }
            .map {
                SleepSampleMerger.RawInterval(
                    start: $0.startDate,
                    end: $0.endDate,
                    sourceApp: $0.sourceRevision.source.name
                )
            }

        return SleepSampleMerger.merge(intervals)
    }

    /// 判断 sleepAnalysis 的原始 value 是否属于「睡着」阶段。
    /// 部署目标 iOS 17，直接用细分阶段 Core/Deep/REM/Unspecified；.inBed/.awake 一律排除（契约 §1.1）。
    static func isAsleepValue(_ value: Int) -> Bool {
        switch value {
        case HKCategoryValueSleepAnalysis.asleepUnspecified.rawValue,
             HKCategoryValueSleepAnalysis.asleepCore.rawValue,
             HKCategoryValueSleepAnalysis.asleepDeep.rawValue,
             HKCategoryValueSleepAnalysis.asleepREM.rawValue:
            return true
        default:
            return false
        }
    }
}

#else

// MARK: - 无 HealthKit 框架时的降级占位（R12）
// 某些构建目标/平台不含 HealthKit。为保证 Service 层始终能引用 HealthKitSleepProvider 名称、
// 且全局可编译，这里提供一个恒「不可用」的同名实现，行为等同 NoopHealthDataProvider。
struct HealthKitSleepProvider: HealthDataProviding {
    init() {}
    func isAvailable() -> Bool { false }
    func authorizationStatus() async -> HealthAuthStatus { .unavailable }
    func requestAuthorization() async -> Bool { false }
    func readSleepSessions(since: Date) async throws -> [ImportedSleepSample] { [] }
}

#endif
