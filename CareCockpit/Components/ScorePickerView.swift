import SwiftUI

struct ScorePickerView: View {
    let title: String
    let caption: String?
    @Binding var score: Int

    init(_ title: String, score: Binding<Int>, caption: String? = nil) {
        self.title = title
        self.caption = caption
        _score = score
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.headline)
                    if let caption {
                        Text(caption)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                }
                Spacer()
                Text("\(score)")
                    .font(.title3.weight(.semibold))
                    .monospacedDigit()
                    .accessibilityLabel("\(title) \(score) 分")
            }

            Slider(
                value: Binding(
                    get: { Double(score) },
                    set: { score = Int($0.rounded()) }
                ),
                in: 0...10,
                step: 1
            )
            .accessibilityValue("\(score) 分")

            Stepper("调整到 \(score) 分", value: $score, in: 0...10)
                .font(.callout)
        }
        .padding(.vertical, 4)
    }
}

#Preview {
    @Previewable @State var score = 5
    return ScorePickerView("焦虑分", score: $score, caption: "0 表示很低，10 表示很高")
        .padding()
}

