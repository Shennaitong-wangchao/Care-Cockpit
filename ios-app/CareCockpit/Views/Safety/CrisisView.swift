import SwiftData
import SwiftUI
import UIKit

// 危机时刻一屏界面（服务 D1/D4/D3/D6）。最高安全优先级（R7）。
// 顶部永远是「立即拨打急救 + 联系医生/家人」，下面才是安全卡片、grounding 引导、离线急救信息。
// 大字、高对比、最少选项；不充当干预者，只把用户提前准备好的信息和官方求助渠道摆在最显眼处。
struct CrisisView: View {
    @Environment(\.openURL) private var openURL
    @Environment(\.dismiss) private var dismiss

    @Query private var settings: [AppSettings]
    @Query private var safetyCards: [SafetyCard]
    @Query private var emergencyInfoCards: [EmergencyInfoCard]

    // 号码缺失时弹引导，不崩（R12）。
    @State private var showingMissingNumberAlert = false

    private var appSettings: AppSettings? { settings.first }
    private var infoCard: EmergencyInfoCard? { emergencyInfoCards.first(where: { !$0.isEmpty }) }
    private var sortedCards: [SafetyCard] { SafetyCardOrganizer.sorted(safetyCards) }

    // 紧急联系人优先取急救信息卡，回退到 AppSettings（D3 复用 emergencyContact*）。
    private var contactName: String {
        let fromCard = infoCard?.emergencyContactName.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !fromCard.isEmpty { return fromCard }
        return appSettings?.emergencyContactName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    }

    private var contactPhone: String {
        let fromCard = infoCard?.emergencyContactPhone.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !fromCard.isEmpty { return fromCard }
        return appSettings?.emergencyContactPhone?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    }

    private var hasContact: Bool {
        CrisisDialService.sanitizedPhone(contactPhone) != nil
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Spacing.xl) {
                topNotice
                emergencyActions      // R7：永远置顶
                contactSection
                safetyCardsSection
                groundingSection
                emergencyInfoSection
            }
            .padding(Spacing.lg)
        }
        .background(Color(uiColor: .systemBackground))
        .navigationTitle("需要帮助")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("关闭") { dismiss() }
            }
        }
        .alert("还没有填紧急联系人电话", isPresented: $showingMissingNumberAlert) {
            Button("知道了", role: .cancel) {}
        } message: {
            Text("可以在「设置 → 紧急信息」或离线急救信息卡里填上常用联系人电话，紧急时就能一键拨打。现在也可以直接拨打急救电话。")
        }
    }

    // MARK: - 顶部固定提示（R7）
    private var topNotice: some View {
        Text(AppConstants.crisisTopNotice)
            .font(.headline)
            .foregroundStyle(.primary)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(Spacing.lg)
            .background(DesignTokens.Colors.error.opacity(0.12))
            .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.md, style: .continuous))
            .accessibilityAddTraits(.isHeader)
    }

    // MARK: - 急救动作（永远置顶，最大最显眼）
    private var emergencyActions: some View {
        VStack(spacing: Spacing.md) {
            crisisButton(
                title: String(localized: "立即拨打\(AppConstants.emergencyServiceLabel)", comment: "危机界面置顶急救按钮"),
                systemImage: "phone.fill",
                tint: DesignTokens.Colors.error
            ) {
                perform(CrisisDialService.emergencyServiceAction())
            }
        }
    }

    // MARK: - 紧急联系人快拨（D3）
    @ViewBuilder
    private var contactSection: some View {
        VStack(alignment: .leading, spacing: Spacing.md) {
            sectionTitle(String(localized: "联系信任的人", comment: "危机界面分区标题"))
            if hasContact {
                Text(contactName.isEmpty ? String(localized: "紧急联系人", comment: "未填联系人姓名时的占位") : contactName)
                    .font(.title3.weight(.semibold))
                HStack(spacing: Spacing.md) {
                    crisisButton(title: String(localized: "打电话", comment: "拨打联系人按钮"), systemImage: "phone.fill", tint: DesignTokens.Colors.success) {
                        perform(CrisisDialService.callAction(phone: contactPhone))
                    }
                    crisisButton(title: String(localized: "发短信", comment: "给联系人发短信按钮"), systemImage: "message.fill", tint: DesignTokens.Colors.Light.accent) {
                        perform(CrisisDialService.messageAction(phone: contactPhone))
                    }
                }
                Text("短信会预填一句求助的话，你可以改了再发。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            } else {
                // 号码缺失：引导去填，不崩（R12）。
                Text("还没有填紧急联系人电话。填好之后，紧急时就能一键拨打或发短信。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
                NavigationLink {
                    EmergencyInfoCardView()
                } label: {
                    Label("去填紧急联系人", systemImage: "person.crop.circle.badge.plus")
                        .frame(maxWidth: .infinity, minHeight: 52)
                }
                .buttonStyle(.bordered)
            }
        }
    }

    // MARK: - 安全卡片（D5，只读速览）
    @ViewBuilder
    private var safetyCardsSection: some View {
        if !sortedCards.isEmpty {
            VStack(alignment: .leading, spacing: Spacing.md) {
                sectionTitle(String(localized: "我的安全计划", comment: "危机界面分区标题"))
                ForEach(sortedCards) { card in
                    VStack(alignment: .leading, spacing: Spacing.xs) {
                        if !card.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            Text(card.title)
                                .font(.title3.weight(.semibold))
                        }
                        if !card.content.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            Text(card.content)
                                .font(.body)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        if !card.triggerTags.isEmpty {
                            Text(card.triggerTags.joined(separator: " · "))
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(Spacing.md)
                    .background(Color(uiColor: .secondarySystemBackground))
                    .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.md, style: .continuous))
                }
            }
        }
    }

    // MARK: - grounding 引导（固定步骤，中性、不诊断）
    private var groundingSection: some View {
        VStack(alignment: .leading, spacing: Spacing.md) {
            sectionTitle(String(localized: "先陪自己几分钟", comment: "危机界面 grounding 分区标题"))
            ForEach(Array(Self.groundingSteps.enumerated()), id: \.offset) { index, step in
                HStack(alignment: .top, spacing: Spacing.md) {
                    Text("\(index + 1)")
                        .font(.title3.weight(.bold))
                        .foregroundStyle(DesignTokens.Colors.Light.accent)
                        .frame(width: 28, alignment: .center)
                    Text(step)
                        .font(.body)
                        .fixedSize(horizontal: false, vertical: true)
                }
                // VoiceOver 合并「第 N 步 + 内容」为一句，避免数字与文本割裂朗读。
                .accessibilityElement(children: .combine)
                .accessibilityLabel(Text(String(localized: "第 \(index + 1) 步", comment: "grounding 步骤序号无障碍标签")) + Text("，") + Text(step))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Spacing.md)
        .background(DesignTokens.Colors.Light.accent.opacity(0.08))
        .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.md, style: .continuous))
    }

    // MARK: - 离线急救信息卡（D6，纯展示）
    @ViewBuilder
    private var emergencyInfoSection: some View {
        if let infoCard {
            VStack(alignment: .leading, spacing: Spacing.sm) {
                sectionTitle(String(localized: "离线急救信息", comment: "危机界面离线急救信息分区标题"))
                infoRow(String(localized: "病史", comment: "急救信息：病史"), infoCard.medicalHistory)
                infoRow(String(localized: "过敏", comment: "急救信息：过敏"), infoCard.allergies)
                infoRow(String(localized: "当前用药", comment: "急救信息：当前用药"), infoCard.currentMedications)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(Spacing.md)
            .background(Color(uiColor: .secondarySystemBackground))
            .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.md, style: .continuous))
        } else {
            NavigationLink {
                EmergencyInfoCardView()
            } label: {
                Label("准备离线急救信息卡", systemImage: "cross.case")
                    .frame(maxWidth: .infinity, minHeight: 52)
            }
            .buttonStyle(.bordered)
        }
    }

    @ViewBuilder
    private func infoRow(_ label: String, _ value: String) -> some View {
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.isEmpty {
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                Text(trimmed)
                    .font(.body)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    // MARK: - 通用组件
    private func sectionTitle(_ text: String) -> some View {
        Text(text)
            .font(.title2.weight(.bold))
            .accessibilityAddTraits(.isHeader)
    }

    private func crisisButton(title: String, systemImage: String, tint: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Label(title, systemImage: systemImage)
                .font(.title3.weight(.bold))
                .frame(maxWidth: .infinity, minHeight: 60)
        }
        .buttonStyle(.borderedProminent)
        .tint(tint)
        .accessibilityLabel(title)
    }

    // 执行快拨动作；号码缺失则弹引导，不崩（R12）。
    private func perform(_ action: CrisisDialService.Action) {
        switch action {
        case .open(let url):
            openURL(url)
        case .missingNumber:
            showingMissingNumberAlert = true
        }
    }

    // 固定 grounding 步骤：中性陈述，不诊断、不替用户决策（R5）。X5：走 String Catalog 双语。
    static let groundingSteps = [
        String(localized: "慢慢把气呼出去，比吸气更长一点，重复几次。", comment: "grounding 步骤1"),
        String(localized: "说出你现在看到的 5 样东西。", comment: "grounding 步骤2"),
        String(localized: "用手摸一个稳定的、凉一点的东西，感受它。", comment: "grounding 步骤3"),
        String(localized: "如果可以，联系一个你信任的人，告诉对方你需要陪伴。", comment: "grounding 步骤4")
    ]
}

#Preview {
    NavigationStack {
        CrisisView()
    }
    .modelContainer(for: [AppSettings.self, SafetyCard.self, EmergencyInfoCard.self], inMemory: true)
}
