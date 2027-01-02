import SwiftUI
import UIKit

/// The icons the app can wear on the Home Screen: the usual one and recolourings that match some of the themes.
/// The pictures are made by `scripts/app/app-icons.py`; their names are also listed in `project.yml`.
private struct AppIconChoice: Identifiable {
  /// The part of the asset names after the dash; empty for the usual icon.
  let id: String
  let nameKey: String

  /// What `setAlternateIconName` takes (`nil` for the usual icon).
  var iconName: String? { id.isEmpty ? nil : "AppIcon-\(id)" }
  var preview: String { "IconPreview-\(id.isEmpty ? "Default" : id)" }

  static let all = [
    AppIconChoice(id: "", nameKey: "themeDefault"),
    AppIconChoice(id: "Tau", nameKey: "themeTau"),
    AppIconChoice(id: "Corpus", nameKey: "themeCorpus"),
    AppIconChoice(id: "Infested", nameKey: "themeInfested"),
    AppIconChoice(id: "Void", nameKey: "themeVoid"),
    AppIconChoice(id: "Stalker", nameKey: "themeStalker")
  ]
}

/// The app icon picker (opened from the settings).
struct AppIconView: View {
  @State private var current = UIApplication.shared.alternateIconName
  @State private var failed = false

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 16) {
        Text(t("appIconTitle")).font(.system(size: 28, weight: .heavy))
        Text(t("appIconHint")).font(.subheadline).foregroundStyle(.secondary)
        VStack(spacing: 0) {
          ForEach(Array(AppIconChoice.all.enumerated()), id: \.element.id) { index, choice in
            if index > 0 { Divider().padding(.leading, 90) }
            row(choice)
          }
        }
        .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
        if failed {
          Text(t("appIconFailed")).font(.footnote).foregroundStyle(.red)
        }
      }.padding(.horizontal, 16).padding(.top, 24).padding(.bottom, 32)
    }
  }

  private func row(_ choice: AppIconChoice) -> some View {
    Button {
      pick(choice)
    } label: {
      HStack(spacing: 14) {
        Image(choice.preview).resizable().frame(width: 60, height: 60)
          .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
          .accessibilityHidden(true)
        Text(t(choice.nameKey)).font(.body.weight(.semibold)).foregroundStyle(Color(uiColor: .label))
        Spacer(minLength: 8)
        if current == choice.iconName {
          Image(systemName: "checkmark").font(.body.weight(.bold)).foregroundStyle(WFStyle.accent)
        }
      }
      .padding(.horizontal, 16).padding(.vertical, 10).contentShape(Rectangle())
    }
    .accessibilityAddTraits(current == choice.iconName ? .isSelected : [])
  }

  private func pick(_ choice: AppIconChoice) {
    guard current != choice.iconName else { return }
    Task { @MainActor in
      do {
        try await UIApplication.shared.setAlternateIconName(choice.iconName)
        failed = false
      } catch {
        failed = true
      }
      current = UIApplication.shared.alternateIconName
    }
  }
}
