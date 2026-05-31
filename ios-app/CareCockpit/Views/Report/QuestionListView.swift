import SwiftUI
import UIKit

// C3 问诊清单视图：按近期记录生成模板化问题，用户勾选后可复制/分享带进复查。
// 问题文案全部来自模板（守 R5/R6），内存态、不落库。
struct QuestionListView: View {
    @State var items: [QuestionListItem]
    @State private var copied = false

    private var exportText: String {
        QuestionListGenerator.exportChecked(items)
    }

    private var hasChecked: Bool {
        items.contains(where: \.isChecked)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: Spacing.md) {
            Text("根据你最近的记录整理了一些可以问医生的问题，勾选想问的，复查时带上。")
                .font(.footnote)
                .foregroundStyle(.secondary)

            ForEach($items) { $item in
                Button {
                    item.isChecked.toggle()
                    copied = false
                } label: {
                    HStack(alignment: .top, spacing: Spacing.sm) {
                        Image(systemName: item.isChecked ? "checkmark.circle.fill" : "circle")
                            .foregroundStyle(item.isChecked ? DesignTokens.Colors.Light.accent : Color.secondary)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(item.text)
                                .font(.callout)
                                .foregroundStyle(.primary)
                                .multilineTextAlignment(.leading)
                            Text("来源：\(item.sourceReference)")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                    }
                    .padding(Spacing.md)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(uiColor: .secondarySystemGroupedBackground))
                    .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.sm, style: .continuous))
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(item.isChecked ? .isSelected : [])
            }

            if hasChecked {
                HStack {
                    Button {
                        UIPasteboard.general.string = exportText
                        copied = true
                    } label: {
                        Label(copied ? "已复制" : "复制勾选的问题", systemImage: copied ? "checkmark" : "doc.on.doc")
                    }
                    .buttonStyle(.borderedProminent)

                    ShareLink(item: exportText) {
                        Label("分享", systemImage: "square.and.arrow.up")
                    }
                    .buttonStyle(.bordered)
                }
            }
        }
    }
}
