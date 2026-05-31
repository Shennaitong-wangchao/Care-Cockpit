import Foundation
import SwiftData

// MARK: - 语音草稿落库（A3 / 契约 WS-4.2）
//
// 把**已确认**的 VoiceDraft 转成对应的正式 @Model 并插入 ModelContext。
// 复用现有模型构造器，不绕开校验语义；预填字段缺失即用模型默认值。
//
// 红线落点：
// - 不静默写入：compose 入口强制要求 draft.isConfirmed == true，否则拒绝（返回 false）。
//   这是「用户确认才落库」的代码级护栏。
// - unknown 类型不落库（无法判断记录类型，交还用户在预览页改选）。
// - 仅负责构造与插入，保存（save）由调用方统一处理，便于失败反馈（与各 FormViewModel 一致）。
enum VoiceDraftComposer {

    /// 落库结果（便于上层提示与测试断言）。
    enum Outcome: Equatable {
        /// 成功插入对应记录。
        case inserted(VoiceRecordType)
        /// 草稿未确认，拒绝落库（护栏命中）。
        case rejectedUnconfirmed
        /// 类型为 unknown，无法落库。
        case rejectedUnknownType
    }

    /// 把已确认草稿插入上下文。**不调用 save**，由调用方保存以便统一失败反馈。
    /// - Returns: Outcome 说明结果。
    @discardableResult
    static func insert(_ draft: VoiceDraft, into context: ModelContext, now: Date = Date()) -> Outcome {
        // 护栏 1：未确认绝不落库。
        guard draft.isConfirmed else { return .rejectedUnconfirmed }
        // 护栏 2：unknown 不落库。
        guard draft.recordType != .unknown else { return .rejectedUnknownType }

        let note = draft.prefill.note.trimmingCharacters(in: .whitespacesAndNewlines)

        switch draft.recordType {
        case .anxiety:
            let episode = AnxietyEpisode(
                startTime: now,
                intensity: draft.prefill.intensity ?? 5,
                symptoms: draft.prefill.symptoms,
                note: note,
                createdAt: now,
                updatedAt: now
            )
            context.insert(episode)

        case .medication:
            let log = MedicationLog(
                time: now,
                medicineName: draft.prefill.medicineName ?? "",
                note: note,
                createdAt: now,
                updatedAt: now
            )
            context.insert(log)

        case .dailyCheckIn:
            let checkIn = DailyCheckIn(
                date: now,
                anxietyScore: draft.prefill.intensity ?? 5,
                note: note,
                createdAt: now,
                updatedAt: now
            )
            context.insert(checkIn)

        case .sleep:
            let session = SleepSession(
                startTime: now,
                note: note,
                createdAt: now,
                updatedAt: now
            )
            context.insert(session)

        case .studyFriction:
            let log = StudyFrictionLog(
                time: now,
                note: note,
                createdAt: now,
                updatedAt: now
            )
            context.insert(log)

        case .unknown:
            // 已在上面拦截，这里仅为穷尽 switch。
            return .rejectedUnknownType
        }

        return .inserted(draft.recordType)
    }
}
