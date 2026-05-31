import SwiftUI

struct ReportPreviewView: View {
    let markdown: String

    var body: some View {
        ScrollView {
            Text(markdown)
                .font(.callout.monospaced())
                .textSelection(.enabled)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(14)
        }
        .background(Color(uiColor: .secondarySystemGroupedBackground))
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityLabel("复查包预览")
    }
}

#Preview {
    ReportPreviewView(markdown: "# Care Cockpit 复查包\n\n- 焦虑发作次数：2 次")
        .padding()
}
