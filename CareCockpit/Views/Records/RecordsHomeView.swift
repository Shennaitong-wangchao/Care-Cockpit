import SwiftUI

struct RecordsHomeView: View {
    var body: some View {
        List {
            Section {
                Text("这条记录是给复查用的，不是给自己定罪。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section {
                NavigationLink {
                    AnxietyEpisodeListView()
                } label: {
                    recordRow(title: "焦虑/惊恐发作记录", subtitle: "快速点选症状、触发因素和缓解方式", icon: "waveform.path.ecg")
                }

                NavigationLink {
                    MedicationLogListView()
                } label: {
                    recordRow(title: "用药记录", subtitle: "只记录，不建议调整", icon: "pills")
                }

                NavigationLink {
                    DailyCheckInListView()
                } label: {
                    recordRow(title: "睡眠与今日状态记录", subtitle: "睡眠、精力、焦虑和启动困难", icon: "calendar")
                }

                NavigationLink {
                    StudyFrictionListView()
                } label: {
                    recordRow(title: "学习启动摩擦记录", subtitle: "把卡住的地方拆小一点", icon: "rectangle.and.pencil.and.ellipsis")
                }
            }
        }
        .navigationTitle("记录")
    }

    private func recordRow(title: String, subtitle: String, icon: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundStyle(Color.accentColor)
                .frame(width: 28)
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.headline)
                Text(subtitle)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 6)
    }
}

#Preview {
    NavigationStack {
        RecordsHomeView()
    }
}
