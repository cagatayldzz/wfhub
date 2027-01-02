import SwiftUI

/// How to put the widgets on the Home Screen and the Lock Screen (opened from the settings). It describes what
/// `WFHubWidgets` offers: keep the two together.
struct WidgetHelpView: View {
  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 24) {
        VStack(alignment: .leading, spacing: 8) {
          Text(t("widgetHelpTitle")).font(.system(size: 28, weight: .heavy))
          Text(t("widgetHelpIntro")).font(.subheadline).foregroundStyle(.secondary)
        }
        section("widgetHelpAvailable") {
          widget(
            "globe.europe.africa.fill", name: t("widgetCyclesName"), description: t("widgetCyclesDescription"),
            note: t("widgetHelpCyclesSizes"),
            sizes: [t("widgetSizeSmall"), t("widgetSizeMedium"), t("widgetHelpLockScreen")])
          Divider().padding(.leading, 60)
          widget(
            "cart.fill", name: "Baro Ki'Teer", description: t("widgetBaroDescription"), note: nil, sizes: [t("widgetSizeSmall")])
          Divider().padding(.leading, 60)
          widget(
            "checklist", name: t("dailyChecklist"), description: t("widgetChecklistDescription"), note: t("widgetHelpChecklistSizes"),
            sizes: [t("widgetSizeSmall"), t("widgetSizeMedium")])
        }
        section("widgetHelpHomeScreen") { steps(["widgetHelpIosHome1", "widgetHelpIosHome2", "widgetHelpIosHome3"]) }
        section("widgetHelpLockScreen") { steps(["widgetHelpIosLock1", "widgetHelpIosLock2", "widgetHelpIosLock3"]) }
        Text(t("widgetHelpTapHint")).font(.footnote).foregroundStyle(.secondary).padding(.horizontal, 4)
      }.padding(.horizontal, 16).padding(.top, 24).padding(.bottom, 32)
    }
  }

  private func section(_ titleKey: String, @ViewBuilder content: () -> some View) -> some View {
    VStack(alignment: .leading, spacing: 10) {
      Text(t(titleKey)).font(.caption.bold()).tracking(1).textCase(.uppercase).foregroundStyle(.secondary)
        .padding(.horizontal, 4).accessibilityAddTraits(.isHeader)
      VStack(spacing: 0) { content() }
        .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
    }
  }

  private func widget(_ symbol: String, name: String, description: String, note: String?, sizes: [String]) -> some View {
    HStack(alignment: .top, spacing: 14) {
      Image(systemName: symbol).font(.system(size: 20, weight: .semibold)).foregroundStyle(WFStyle.accent)
        .frame(width: 30).accessibilityHidden(true)
      VStack(alignment: .leading, spacing: 4) {
        Text(name).font(.body.weight(.semibold))
        Text(description).font(.subheadline)
        if let note { Text(note).font(.footnote).foregroundStyle(.secondary) }
        Text(sizes.joined(separator: " · ")).font(.caption.weight(.semibold)).foregroundStyle(WFStyle.accent)
      }
      Spacer(minLength: 0)
    }
    .padding(16)
    .accessibilityElement(children: .combine)
  }

  private func steps(_ keys: [String]) -> some View {
    VStack(alignment: .leading, spacing: 14) {
      ForEach(Array(keys.enumerated()), id: \.element) { index, key in
        HStack(alignment: .firstTextBaseline, spacing: 14) {
          Text("\(index + 1)").font(.subheadline.weight(.heavy)).monospacedDigit().foregroundStyle(WFStyle.accent).frame(width: 30)
          Text(t(key)).font(.subheadline)
          Spacer(minLength: 0)
        }
        .accessibilityElement(children: .combine)
      }
    }
    .padding(16)
  }
}
