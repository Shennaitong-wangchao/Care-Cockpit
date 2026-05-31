import Foundation

// MARK: - 睡眠片段合并（A1 / 契约 §1.1）
// HealthKit 返回的是细粒度阶段样本（Core/Deep/REM 等，每段几十秒到几分钟），
// 而 Android 的 Health Connect 直接给整段 SleepSessionRecord。为了双端对齐（R9），
// iOS 侧需要把连续的「睡着」片段重建成一整觉，再交给去重/归日逻辑。
//
// 本类是**纯逻辑、零平台依赖**（不 import HealthKit），便于单测合并与稳定 externalId 生成。
// HealthKitSleepProvider 负责把 HK 样本过滤成 asleep 区间后调用这里，自身保持很薄。
enum SleepSampleMerger {

    /// 从健康库提取出的单个睡眠区间（已只含 asleep 阶段，inBed/awake 不进来）。
    struct RawInterval: Equatable {
        let start: Date
        let end: Date
        /// 来源 App 名称（如 Apple Watch、第三方睡眠 App），仅用于展示，可空。
        let sourceApp: String?

        init(start: Date, end: Date, sourceApp: String? = nil) {
            self.start = start
            self.end = end
            self.sourceApp = sourceApp
        }
    }

    /// 连续睡眠合并阈值：相邻两段间隔小于 60 分钟视为同一觉，
    /// 以容忍夜间短暂清醒（.awake 阶段被排除后留下的空档）。超过则切成两觉（如午睡与夜觉分开）。
    static let defaultMergeGap: TimeInterval = 60 * 60

    /// 把零散的 asleep 区间按时间合并成若干「整觉」。
    /// - 排除 end <= start 的非法/零长区间。
    /// - 排序后线性扫描：下一段开始时间 <= 当前合并段结束时间 + gap，则并入并取较大结束时间。
    /// - 输出按开始时间升序，每段一个 `ImportedSleepSample`，externalId 由起止时间稳定派生（幂等可重入）。
    static func merge(_ intervals: [RawInterval], gapThreshold: TimeInterval = defaultMergeGap) -> [ImportedSleepSample] {
        let valid = intervals
            .filter { $0.end > $0.start }
            .sorted { $0.start < $1.start }
        guard !valid.isEmpty else { return [] }

        var merged: [RawInterval] = []
        for interval in valid {
            guard var last = merged.last else {
                merged.append(interval)
                continue
            }
            if interval.start <= last.end.addingTimeInterval(gapThreshold) {
                // 并入当前段：结束时间取较大者，来源沿用第一段（展示用，不参与去重键）。
                last = RawInterval(
                    start: last.start,
                    end: max(last.end, interval.end),
                    sourceApp: last.sourceApp
                )
                merged[merged.count - 1] = last
            } else {
                merged.append(interval)
            }
        }

        return merged.map {
            ImportedSleepSample(
                externalId: makeExternalId(start: $0.start, end: $0.end),
                start: $0.start,
                end: $0.end,
                sourceApp: $0.sourceApp
            )
        }
    }

    /// 由起止时间稳定派生去重键：同一觉重复导入得到同一个 externalId，保证幂等增量同步（契约 §1.2）。
    /// 不掺入来源 App，避免多源（手机+手表）同夜写入导致键漂移。
    static func makeExternalId(start: Date, end: Date) -> String {
        let startSec = Int(start.timeIntervalSince1970.rounded())
        let endSec = Int(end.timeIntervalSince1970.rounded())
        return "hk-sleep-\(startSec)-\(endSec)"
    }
}
