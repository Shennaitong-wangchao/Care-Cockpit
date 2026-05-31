import Foundation

// MARK: - 睡眠导入去重收敛入口（A1 / 契约 §1.2，AD3）
// 健康库读到的样本与本地已有记录的「新增 / 更新 / 跳过」决策**全部收敛在这一处**，
// 避免 Dashboard、设置页、后台同步各写各的去重逻辑导致数据错乱（RK3）。
//
// 设计要点：
// - 纯逻辑、provider 通过协议注入：核心 resolve 不依赖 HealthKit，可直接单测（R11）。
// - 去重键 externalId：已存在 → 更新而非新增，保证幂等增量同步。
// - 手录优先：导入片段与 source=manual 的记录时间重叠 → 跳过、不覆盖、不静默删手录（契约 §1.2）。
// - 归日不另写：导入的 session 落库后由现有 SleepSessionAggregator 自然归日，本服务只负责生成对象。
// - 降级不崩：provider 不可用/未授权/读出错 → 返回空决策（R12）。
enum SleepImportService {

    /// 跳过原因（便于上层向用户解释，也便于测试断言）。
    enum SkipReason: Equatable {
        /// 与已有手录记录时间重叠，手录优先，导入不覆盖。
        case overlapsManual
    }

    /// 单条导入决策。引用现有 session 用其 UUID，保持 Equatable 友好、可测。
    enum Decision: Equatable {
        /// 新增：本地没有相同 externalId、也不与手录重叠。
        case insert(ImportedSleepSample)
        /// 更新：本地已有相同 externalId（幂等重入），刷新起止时间与 importedAt。
        case update(existingID: UUID, sample: ImportedSleepSample)
        /// 跳过：与手录重叠等原因，不落库。
        case skip(ImportedSleepSample, reason: SkipReason)
    }

    // MARK: 纯决策逻辑（可单测）

    /// 对一批健康样本与现有记录求解导入决策。无副作用、不写库。
    /// - Parameters:
    ///   - samples: provider 读到并合并后的睡眠样本。
    ///   - existing: 本地现有的全部 SleepSession（含手录与历史导入）。
    ///   - now: 当前时间，用于 importedAt（注入便于测试）。
    static func resolve(
        samples: [ImportedSleepSample],
        existing: [SleepSession],
        now: Date = Date()
    ) -> [Decision] {
        // 按 externalId 建索引，仅收录带 externalId 的记录（即历史导入；手录 externalId 为 nil）。
        var byExternalId: [String: SleepSession] = [:]
        for session in existing {
            if let externalId = session.externalId {
                byExternalId[externalId] = session
            }
        }
        // 手录区间集合，用于重叠检测（手录优先）。
        let manualIntervals = existing
            .filter { $0.source == .manual }
            .compactMap { interval(of: $0) }

        return samples.map { sample in
            // 1) externalId 命中 → 更新（幂等增量同步），优先于重叠判断。
            if let matched = byExternalId[sample.externalId] {
                return .update(existingID: matched.id, sample: sample)
            }
            // 2) 与任一手录区间重叠 → 跳过，手录优先。
            let sampleRange = sample.start..<sample.end
            if manualIntervals.contains(where: { overlaps($0, sampleRange) }) {
                return .skip(sample, reason: .overlapsManual)
            }
            // 3) 其余 → 新增。
            return .insert(sample)
        }
    }

    // MARK: 决策落库辅助（在 ModelContext 内由调用方使用）

    /// 由导入样本构造一条 healthImport 的 SleepSession。
    /// sleepType 默认夜间睡眠；主观分（质量/精力/情绪）用中性默认 5，因为健康库无主观数据（契约 §1.2）。
    /// 归日不在此处理——落库后由 SleepSessionAggregator 自然归到醒来日。
    static func makeSession(from sample: ImportedSleepSample, now: Date = Date()) -> SleepSession {
        SleepSession(
            startTime: sample.start,
            endTime: sample.end,
            sleepType: "夜间睡眠",
            note: sample.sourceApp.map { "来自「\($0)」的睡眠数据" } ?? "",
            source: .healthImport,
            externalId: sample.externalId,
            importedAt: now,
            createdAt: now,
            updatedAt: now
        )
    }

    /// 将一条「更新」决策应用到已有 session：刷新起止时间与导入时间（幂等重入时数据若有微调则同步）。
    /// 不改动 source / 主观分 / 用户备注以外字段，避免覆盖用户后续在导入记录上的编辑。
    static func applyUpdate(to session: SleepSession, with sample: ImportedSleepSample, now: Date = Date()) {
        session.startTime = sample.start
        session.endTime = sample.end
        session.importedAt = now
        session.updatedAt = now
    }

    // MARK: 异步导入入口（provider 注入，处理降级）

    /// 通过注入的 provider 读取并求解导入决策。
    /// 任意环节不可用/未授权/读出错 → 返回空决策，纯手录不受影响（R12，绝不抛给上层）。
    /// - Note: 仅读不写健康库；provider 实现保证只请求读权限（R1/R2）。
    static func importSleep(
        using provider: HealthDataProviding,
        existing: [SleepSession],
        since: Date,
        now: Date = Date()
    ) async -> [Decision] {
        guard provider.isAvailable() else { return [] }
        let status = await provider.authorizationStatus()
        // 仅在「未拒绝」时尝试读取；denied/unavailable 直接降级。
        // notDetermined 也尝试读（HealthKit 读权限不暴露真实授权态，以能否读到为准）。
        guard status != .denied, status != .unavailable else { return [] }

        do {
            let samples = try await provider.readSleepSessions(since: since)
            return resolve(samples: samples, existing: existing, now: now)
        } catch {
            // 读取异常一律降级为空，不崩、不空屏。
            return []
        }
    }

    // MARK: 私有：区间与重叠

    /// 计算一条 SleepSession 的时间区间 [start, end)。
    /// 有 endTime 用之；否则用 durationMinutes 推算；都没有则退化为零长点区间（start..<start，不会与任何区间重叠）。
    private static func interval(of session: SleepSession) -> Range<Date>? {
        let start = session.startTime
        if let end = session.endTime, end > start {
            return start..<end
        }
        if let minutes = session.durationMinutes, minutes > 0 {
            return start..<start.addingTimeInterval(TimeInterval(minutes) * 60)
        }
        return nil
    }

    /// 半开区间相交判断：[aStart,aEnd) ∩ [bStart,bEnd) ≠ ∅ ⟺ aStart < bEnd 且 bStart < aEnd。
    private static func overlaps(_ a: Range<Date>, _ b: Range<Date>) -> Bool {
        a.lowerBound < b.upperBound && b.lowerBound < a.upperBound
    }
}
