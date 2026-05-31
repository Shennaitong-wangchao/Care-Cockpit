import SwiftUI

struct ScorePickerView: View {
    let title: String
    let caption: String?
    @Binding var score: Int

    // 滑块内部持有连续值，拖动时跟手无级移动；显示与 score 取四舍五入后的整数。
    @State private var sliderValue: Double

    private let bounds = 0...10

    init(_ title: String, score: Binding<Int>, caption: String? = nil) {
        self.title = title
        self.caption = caption
        _score = score
        _sliderValue = State(initialValue: Double(score.wrappedValue))
    }

    private var snappedScore: Int {
        Int(sliderValue.rounded())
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
                value: $sliderValue,
                in: Double(bounds.lowerBound)...Double(bounds.upperBound),
                onEditingChanged: { editing in
                    if !editing {
                        // 松手后平滑吸附到最近整数刻度。
                        withAnimation(.snappy(duration: 0.18)) {
                            sliderValue = Double(score)
                        }
                    }
                }
            )
            .accessibilityValue("\(score) 分")
            .accessibilityLabel(title) // X6：滑块朗读出对应指标名，避免 VoiceOver 只读「滑块」
            .accessibilityAdjustableAction { direction in
                switch direction {
                case .increment:
                    score = min(bounds.upperBound, score + 1)
                case .decrement:
                    score = max(bounds.lowerBound, score - 1)
                default:
                    break
                }
            }

            Stepper("调整到 \(score) 分", value: $score, in: bounds)
                .font(.callout)
        }
        .padding(.vertical, 4)
        // 拖动中连续值四舍五入实时更新 score（贴靠最近整数）。
        .onChange(of: sliderValue) {
            let newScore = snappedScore
            if newScore != score {
                score = newScore
            }
        }
        // 外部修改 score（Stepper、无障碍步进、初始化）时同步滑块位置。
        .onChange(of: score) {
            if Int(sliderValue.rounded()) != score {
                sliderValue = Double(score)
            }
        }
        // 每跨过一个整数刻度给一次轻触感。
        .sensoryFeedback(.selection, trigger: score)
    }
}

#Preview {
    @Previewable @State var score = 5
    return ScorePickerView("焦虑分", score: $score, caption: "0 表示很低，10 表示很高")
        .padding()
}
