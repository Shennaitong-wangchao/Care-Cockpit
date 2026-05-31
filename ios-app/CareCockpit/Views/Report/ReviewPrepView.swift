import SwiftUI

// C7 复查前准备视图：简单 checklist + 复查前提醒入口（复用 ReminderSettingsView 的复查提醒）。
// checklist 内存态、可勾选；不是医疗指令（守 R8）。
struct ReviewPrepView: View {
    @State var items: [ReviewPrepItem]
    let hasDoctorVisitReminder: Bool

    private var doneCount: Int {
        items.filter(\.isDone).count
    }

    var body: some View {
        VStack(alignment: .leading, spacing: Spacing.md) {
            HStack {
                Text("复查前准备")
                    .font(.headline)
                Spacer()
                Text("\(doneCount)/\(items.count)")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            ForEach($items) { $item in
                Button {
                    item.isDone.toggle()
                } label: {
                    HStack(spacing: Spacing.sm) {
                        Image(systemName: item.isDone ? "checkmark.square.fill" : "square")
                            .foregroundStyle(item.isDone ? DesignTokens.Colors.success : Color.secondary)
                        Text(item.text)
                            .font(.callout)
                            .strikethrough(item.isDone, color: .secondary)
                            .foregroundStyle(item.isDone ? .secondary : .primary)
                            .multilineTextAlignment(.leading)
                        Spacer()
                    }
                    .padding(Spacing.md)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(uiColor: .secondarySystemGroupedBackground))
                    .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.sm, style: .continuous))
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(item.isDone ? .isSelected : [])
            }

            if !hasDoctorVisitReminder {
                NavigationLink {
                    ReminderSettingsView()
                } label: {
                    Label("设置复查前提醒", systemImage: "bell.badge")
                }
                .buttonStyle(.bordered)
            }

            Text(ReviewPrepChecklist.footerNote)
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
    }
}
