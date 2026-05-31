import SwiftData
import SwiftUI

// MARK: - InsightCardsView（B2 共现 / B3 周览 / B5 基线偏离 / B7 里程碑）
// 消费 InsightEngine → InsightFeed 渲染出的 [RenderedInsightCard]，按分类摆进「洞察」区块。
// 红线：所有文字只来自 InsightTemplates（R5/R6）；共现 + 基线卡 UI 上带「和医生聊聊」出口（R7）。
// 无卡片时整块不显示（不硬凑）——由父视图根据 hasContent 决定是否挂载。
struct InsightCardsView: View {
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]

    // 「和医生聊聊」出口回调（父视图可跳转复查包 / 安全计划等）。缺省为空操作，UI 仍展示出口文案。
    var onTalkToDoctor: (() -> Void)?

    private var cards: [RenderedInsightCard] {
        InsightFeed.render(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            sleeps: sleepSessions,
            frictions: frictions,
            today: .today(),
            zone: .current
        )
    }

    var body: some View {
        let cards = self.cards
        if !cards.isEmpty {
            VStack(alignment: .leading, spacing: 12) {
                Text("洞察")
                    .font(.headline)
                Text("下面这些只根据你的记录汇总，不是诊断，也不替你下结论。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                ForEach(cards) { card in
                    InsightCardView(card: card, onTalkToDoctor: onTalkToDoctor)
                }
            }
        }
    }
}

// MARK: - 单张洞察卡
struct InsightCardView: View {
    let card: RenderedInsightCard
    var onTalkToDoctor: (() -> Void)?

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(card.categoryLabel)
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)

            Text(card.text)
                .font(.callout)
                .foregroundStyle(.primary)
                .fixedSize(horizontal: false, vertical: true)

            // 共现 / 基线卡：醒目「和医生聊聊」转介出口（R7）。描述类不带。
            if card.showsDoctorExit {
                Button {
                    onTalkToDoctor?()
                } label: {
                    Label("和医生聊聊", systemImage: "stethoscope")
                        .font(.callout.weight(.medium))
                        .frame(minHeight: 44) // X6：满足最小 44pt 触达
                }
                .buttonStyle(.bordered)
                .tint(.accentColor)
                .accessibilityHint("把这条观察带到下次复查时和医生讨论")
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemGroupedBackground))
        .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.sm, style: .continuous))
        // X6：整卡合并为一个无障碍元素，VoiceOver 连读「分类 + 内容」，转介按钮单独可点。
        .accessibilityElement(children: .combine)
        .accessibilityLabel(Text(card.categoryLabel) + Text("。") + Text(card.text))
    }
}
