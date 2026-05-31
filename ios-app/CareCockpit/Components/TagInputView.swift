import SwiftUI

// MARK: - TagInputView（B6 标签输入）
// 记录表单里的标签输入：自由文本添加 + 已添加/历史标签用 MultiSelectChipGroup 点选切换。
// 标签是用户自由文本、不预设语义（契约 §B6）。这里只负责采集 Set<String>，归一化交给 TagFilterService。
struct TagInputView: View {
    // 当前已选标签（与 ViewModel 双向绑定）。
    @Binding var selected: Set<String>
    // 历史用过的标签（供快速点选复用）；与已选合并去重后作为可点选项。
    let suggestions: [String]

    @State private var draft: String = ""

    // 点选项 = 历史标签 ∪ 已选标签，去重后按字典序，保证已添加的也能在 chip 里看到/取消。
    private var options: [String] {
        Array(Set(suggestions.map(normalize) + selected.map(normalize)))
            .filter { !$0.isEmpty }
            .sorted()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                TextField("添加标签，例如：考试周、来例假", text: $draft)
                    .textInputAutocapitalization(.never)
                    .submitLabel(.done)
                    .onSubmit(addDraft)
                Button("添加", action: addDraft)
                    .buttonStyle(.bordered)
                    .disabled(normalize(draft).isEmpty)
            }

            if !options.isEmpty {
                MultiSelectChipGroup(options: options, selected: $selected)
            }

            Text("标签随你怎么用，没有预设含义，之后可以在趋势里按标签筛选。")
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
    }

    private func addDraft() {
        let tag = normalize(draft)
        guard !tag.isEmpty else { return }
        selected.insert(tag)
        draft = ""
    }

    private func normalize(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines)
    }
}

#Preview {
    @Previewable @State var selected: Set<String> = ["考试周"]
    return Form {
        Section("标签") {
            TagInputView(selected: $selected, suggestions: ["考试周", "来例假", "熬夜"])
        }
    }
}
