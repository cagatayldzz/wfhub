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

/// The app icon picker (opened from the settings). Every icon but the usual one is unlocked once with WFHub gold.
struct AppIconView: View {
  @State private var current = UIApplication.shared.alternateIconName
  @State private var failed = false
  @ObservedObject private var shop = GoldShop.shared
  /// The locked icon that was tapped.
  @State private var unlocking: AppIconChoice?
  @State private var poor = false
  @State private var showStore = false

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 16) {
        Text(t("appIconTitle")).font(.system(size: 28, weight: .heavy))
        Text(t("appIconHint")).font(.subheadline).foregroundStyle(.secondary)
        Group {
          if StoreView.purchasesEnabled {
            Button {
              showStore = true
            } label: {
              goldBalance
            }
          } else {
            goldBalance
          }
        }
        .padding(.horizontal, 16).frame(minHeight: 52)
        .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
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
    .navigationDestination(isPresented: $showStore) { StoreView() }
    .alert(t("unlockIconTitle"), isPresented: Binding(get: { unlocking != nil }, set: { if !$0 { unlocking = nil } }), presenting: unlocking) { choice in
      Button("\(t("unlock")) (\(GoldLedger.iconPrice) \(t("gold")))") {
        if shop.unlock(icon: choice.id) { apply(choice) }
      }
      Button(t("cancel"), role: .cancel) {}
    } message: { choice in
      Text(t(choice.nameKey))
    }
    .alert(t("notEnoughGold"), isPresented: $poor) {
      if StoreView.purchasesEnabled {
        Button(t("openStore")) { showStore = true }
        Button(t("cancel"), role: .cancel) {}
      } else {
        Button(t("ok"), role: .cancel) {}
      }
    }
  }

  private var goldBalance: some View {
    HStack(spacing: 8) {
      Text(t("yourGold")).foregroundStyle(Color(uiColor: .label))
      Spacer(minLength: 8)
      GoldAmount(shop.ledger.balance).font(.body.weight(.bold))
      if StoreView.purchasesEnabled {
        Image(systemName: "plus.circle.fill").foregroundStyle(WFStyle.accent).accessibilityLabel(t("openStore"))
      }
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
        } else if !shop.ledger.owns(icon: choice.id) {
          Image(systemName: "lock.fill").font(.footnote).foregroundStyle(Color(uiColor: .secondaryLabel)).accessibilityHidden(true)
          GoldAmount(GoldLedger.iconPrice).font(.subheadline.weight(.semibold))
        }
      }
      .padding(.horizontal, 16).padding(.vertical, 10).contentShape(Rectangle())
    }
    .accessibilityAddTraits(current == choice.iconName ? .isSelected : [])
  }

  private func pick(_ choice: AppIconChoice) {
    guard current != choice.iconName else { return }
    if shop.ledger.owns(icon: choice.id) {
      apply(choice)
    } else if shop.ledger.balance >= GoldLedger.iconPrice {
      unlocking = choice
    } else {
      poor = true
    }
  }

  private func apply(_ choice: AppIconChoice) {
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
