import SwiftUI

struct MultiSelectChipGroup: View {
    let title: String?
    let options: [String]
    @Binding var selected: Set<String>

    init(title: String? = nil, options: [String], selected: Binding<Set<String>>) {
        self.title = title
        self.options = options
        _selected = selected
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let title {
                Text(title)
                    .font(.headline)
            }

            LazyVGrid(columns: [GridItem(.adaptive(minimum: 96), spacing: 8)], alignment: .leading, spacing: 8) {
                ForEach(options, id: \.self) { option in
                    Button {
                        toggle(option)
                    } label: {
                        Text(option)
                            .font(.callout)
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)
                            .frame(maxWidth: .infinity)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 8)
                            .background(selected.contains(option) ? Color.accentColor.opacity(0.16) : Color.secondary.opacity(0.10))
                            .foregroundStyle(selected.contains(option) ? Color.accentColor : Color.primary)
                            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(selected.contains(option) ? .isSelected : [])
                }
            }
        }
        .padding(.vertical, 4)
    }

    private func toggle(_ option: String) {
        if selected.contains(option) {
            selected.remove(option)
        } else {
            selected.insert(option)
        }
    }
}

#Preview {
    @Previewable @State var selected: Set<String> = ["心慌"]
    return MultiSelectChipGroup(
        title: "症状",
        options: ["心慌", "胸闷", "手抖", "头晕", "其他"],
        selected: $selected
    )
    .padding()
}

