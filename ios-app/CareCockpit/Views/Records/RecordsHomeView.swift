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
                    recordRow(title: "用药记录", subtitle: "只记录吃了什么，不替你做决定", icon: "pills")
                }

                NavigationLink {
                    DailyCheckInListView()
                } label: {
                    recordRow(title: "每日状态", subtitle: "焦虑、精力、睡眠和启动困难", icon: "calendar")
                }

                NavigationLink {
                    SleepSessionListView()
                } label: {
                    recordRow(title: "睡眠记录", subtitle: "夜间睡眠、午睡、药后和补觉", icon: "moon.zzz")
                }

                NavigationLink {
                    StudyFrictionListView()
                } label: {
                    recordRow(title: "启动困难", subtitle: "卡住的时候，拆成最小的一步", icon: "rectangle.and.pencil.and.ellipsis")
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
