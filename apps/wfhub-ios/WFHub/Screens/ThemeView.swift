import SwiftUI

/// The theme picker (opened from the settings): one look is picked and shows a check mark.
struct ThemeView: View {
  @AppStorage(AppTheme.storageKey) private var colorTheme = AppTheme.standard.rawValue

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 24) {
        Text(t("theme")).font(.system(size: 28, weight: .heavy))
        VStack(spacing: 0) {
          ForEach(Array(AppTheme.allCases.enumerated()), id: \.element) { index, theme in
            if index > 0 { Divider().padding(.leading, 74) }
            Button {
              colorTheme = theme.rawValue
            } label: {
              HStack(spacing: 14) {
                Image(systemName: theme.iconName).font(.system(size: 18, weight: .semibold)).foregroundStyle(theme.onFace)
                  .frame(width: 44, height: 44).background(theme.face).clipShape(Circle())
                Text(t(theme.nameKey)).font(.body.weight(.semibold)).foregroundStyle(Color(uiColor: .label))
                Spacer(minLength: 8)
                if colorTheme == theme.rawValue {
                  Image(systemName: "checkmark").font(.body.weight(.bold)).foregroundStyle(theme.accent)
                }
              }
              .padding(.horizontal, 16).padding(.vertical, 10).contentShape(Rectangle())
            }
            .accessibilityAddTraits(colorTheme == theme.rawValue ? .isSelected : [])
          }
        }
        .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
      }.padding(.horizontal, 16).padding(.top, 24).padding(.bottom, 32)
    }
  }
}
