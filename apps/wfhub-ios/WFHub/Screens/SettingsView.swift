import SwiftUI

struct SettingsView: View {
  @EnvironmentObject private var ads: AdsManager
  /// Shows the welcome tour again, over the whole app.
  let replayTour: () -> Void
  @AppStorage("tennoName") private var storedName = "Tenno"
  @AppStorage("platform") private var storedPlatform = "pc"
  @AppStorage("appLanguage") private var language = "system"
  @AppStorage("appTheme") private var theme = "system"
  @AppStorage(AppTheme.storageKey) private var colorTheme = AppTheme.standard.rawValue
  @AppStorage(WorldState.providerKey) private var providerChoice = ""
  @AppStorage(StartTab.storageKey) private var startTab = StartTab.home.rawValue
  @ObservedObject private var removeAds = RemoveAds.shared
  @State private var name = ""
  @State private var platform = "pc"
  @FocusState private var editingName: Bool

  private let languages: [(String, String)] = [
    ("de", "Deutsch"), ("en", "English"), ("es", "Español"), ("fr", "Français"),
    ("it", "Italiano"), ("ja", "日本語"), ("ko", "한국어"), ("pl", "Polski"),
    ("pt", "Português"), ("ru", "Русский"), ("th", "ไทย"), ("tr", "Türkçe"),
    ("uk", "Українська"), ("zh", "简体中文"), ("zh-Hant", "繁體中文")
  ]
  private let platforms: [(String, String)] = [("pc", "PC"), ("xb1", "Xbox"), ("swi", "Nintendo Switch"), ("ps4", "PlayStation")]

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 22) {
        Text(t("settings")).font(.system(size: 34, weight: .bold)).padding(.horizontal, 4)

        SettingsGroup(title: "settingsProfile") {
          HStack(spacing: 12) {
            SettingsIcon(symbol: "person.fill", color: SettingColor.blue)
            Text(t("tennoName")).lineLimit(1)
            TextField("Tenno", text: $name).textInputAutocapitalization(.never).autocorrectionDisabled()
              .multilineTextAlignment(.trailing).submitLabel(.done).focused($editingName)
          }.settingsRow()
          SettingsDivider()
          PickerRow(icon: "gamecontroller.fill", color: SettingColor.purple, title: "platform", value: platforms.first { $0.0 == platform }?.1 ?? "PC") {
            Picker(t("platform"), selection: $platform) {
              ForEach(platforms, id: \.0) { code, title in Text(title).tag(code) }
            }
          }
        }

        SettingsGroup(title: "settingsLook") {
          NavigationLink {
            ThemeView()
          } label: {
            NavigationRow(icon: "paintpalette.fill", color: SettingColor.orange, title: "theme", value: t((AppTheme(rawValue: colorTheme) ?? .standard).nameKey))
          }
          SettingsDivider()
          NavigationLink {
            AppIconView()
          } label: {
            NavigationRow(icon: "app.fill", color: SettingColor.purple, title: "appIconTitle")
          }
          SettingsDivider()
          NavigationLink {
            EditHomeView()
          } label: {
            NavigationRow(icon: "square.grid.2x2.fill", color: SettingColor.blue, title: "editHomeScreen")
          }
          SettingsDivider()
          NavigationLink {
            WidgetHelpView()
          } label: {
            NavigationRow(icon: "rectangle.3.group.fill", color: SettingColor.teal, title: "widgetHelpTitle")
          }
          SettingsDivider()
          PickerRow(icon: "circle.lefthalf.filled", color: SettingColor.gray, title: "appearance", value: t(theme == "light" || theme == "dark" ? theme : "system")) {
            Picker(t("appearance"), selection: $theme) {
              ForEach(["system", "light", "dark"], id: \.self) { Text(t($0)).tag($0) }
            }
          }
        }

        SettingsGroup(title: "settingsGeneral") {
          PickerRow(icon: "globe", color: SettingColor.blue, title: "language", value: languages.first { $0.0 == language }?.1 ?? t("system")) {
            Picker(t("language"), selection: $language) {
              Text(t("system")).tag("system")
              ForEach(languages, id: \.0) { code, title in Text(title).tag(code) }
            }
          }
          SettingsDivider()
          PickerRow(icon: "server.rack", color: SettingColor.teal, title: "dataSource", value: WorldState.name(of: WorldState.provider(for: providerChoice))) {
            Picker(
              t("dataSource"),
              selection: Binding(get: { WorldState.provider(for: providerChoice) }, set: { providerChoice = providerSetting(provider: $0) })
            ) {
              ForEach(WorldState.providers, id: \.self) { Text(WorldState.name(of: $0)).tag($0) }
            }
          }
          SettingsDivider()
          PickerRow(icon: "house.fill", color: SettingColor.green, title: "startTab", value: t((StartTab(rawValue: startTab) ?? .home).nameKey)) {
            Picker(t("startTab"), selection: $startTab) {
              ForEach(StartTab.allCases) { Text(t($0.nameKey)).tag($0.rawValue) }
            }
          }
          SettingsDivider()
          NavigationLink {
            NotificationsView()
          } label: {
            NavigationRow(icon: "bell.fill", color: SettingColor.orange, title: "notifications")
          }
        }

        SettingsGroup(title: "about", footer: versionLine + "\n\n" + t("notAffiliated")) {
          Button(action: replayTour) {
            HStack(spacing: 12) {
              SettingsIcon(symbol: "play.fill", color: SettingColor.teal)
              Text(t("replayTour")).foregroundStyle(WFStyle.accent)
              Spacer(minLength: 0)
            }.settingsRow()
          }
          SettingsDivider()
          Link(destination: URL(string: ratingReviewUrl(platform: "ios"))!) {
            LinkRow(icon: "star.fill", color: SettingColor.yellow, title: "rateApp")
          }
          SettingsDivider()
          NavigationLink {
            FeedbackView()
          } label: {
            NavigationRow(icon: "envelope.fill", color: SettingColor.green, title: "feedback")
          }
          SettingsDivider()
          NavigationLink {
            WhatsNewView()
          } label: {
            NavigationRow(icon: "sparkles", color: SettingColor.purple, title: "whatsNew")
          }
          SettingsDivider()
          ShareLink(item: AboutLinks.store) {
            LinkRow(icon: "square.and.arrow.up", color: SettingColor.blue, title: "shareApp")
          }
          SettingsDivider()
          Link(destination: AboutLinks.website) {
            LinkRow(icon: "safari.fill", color: SettingColor.teal, title: "website")
          }
          SettingsDivider()
          Link(destination: AboutLinks.source) {
            LinkRow(icon: "chevron.left.forwardslash.chevron.right", color: SettingColor.gray, title: "sourceCode")
          }
          if removeAds.owned {
            SettingsDivider()
            HStack(spacing: 12) {
              SettingsIcon(symbol: "checkmark.seal.fill", color: SettingColor.green)
              Text(t("adsRemoved"))
              Spacer(minLength: 0)
            }.settingsRow()
          } else if let price = removeAds.price {
            SettingsDivider()
            Button {
              Task { await removeAds.purchase() }
            } label: {
              NavigationRow(icon: "nosign", color: SettingColor.purple, title: "removeAds", value: price)
            }.disabled(removeAds.busy)
            SettingsDivider()
            Button {
              Task { await removeAds.restore() }
            } label: {
              NavigationRow(icon: "arrow.clockwise", color: SettingColor.blue, title: "restorePurchases")
            }.disabled(removeAds.busy)
          }
          SettingsDivider()
          Link(destination: URL(string: privacyPolicyUrl())!) {
            LinkRow(icon: "hand.raised.fill", color: SettingColor.gray, title: "privacyPolicy")
          }
          if ads.privacyOptionsRequired {
            SettingsDivider()
            Button {
              Task { await ads.showPrivacyOptions() }
            } label: {
              NavigationRow(icon: "hand.raised.fill", color: SettingColor.gray, title: "privacyOptions")
            }
          }
        }
      }.padding(.horizontal, 16).padding(.top, 24).padding(.bottom, 32)
    }.scrollDismissesKeyboard(.interactively).navigationBarHidden(true)
      .onAppear {
        name = storedName; platform = storedPlatform
      }
      // Changes apply at once, so there is no save button.
      .onChange(of: name) { _, value in
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        storedName = trimmed.isEmpty ? "Tenno" : trimmed
      }
      .onChange(of: platform) { _, value in storedPlatform = value }
      // iCloud may change these while the screen is open.
      .onChange(of: storedPlatform) { _, value in platform = value }
      .onChange(of: storedName) { _, value in if !editingName { name = value } }
      .task { await removeAds.load() }
      .alert(t(removeAds.message ?? ""), isPresented: Binding(get: { removeAds.message != nil }, set: { if !$0 { removeAds.message = nil } })) {
        Button(t("ok")) {}
      }
  }

  private var versionLine: String {
    let info = Bundle.main.infoDictionary
    let version = info?["CFBundleShortVersionString"] as? String ?? ""
    let build = info?["CFBundleVersion"] as? String ?? ""
    return "WFHub · \(t("version")) \(version) (\(build))"
  }
}

/// The colours behind the pictures of the settings rows.
private enum SettingColor {
  static let blue = Color(red: 0.204, green: 0.471, blue: 0.965)
  static let purple = Color(red: 0.557, green: 0.357, blue: 0.851)
  static let orange = Color(red: 0.898, green: 0.506, blue: 0.122)
  static let yellow = Color(red: 0.851, green: 0.604, blue: 0.043)
  static let green = Color(red: 0.180, green: 0.620, blue: 0.420)
  static let teal = Color(red: 0.059, green: 0.541, blue: 0.616)
  static let gray = Color(red: 0.447, green: 0.486, blue: 0.549)
}

/// A titled group of rows in one rounded card, with a footer under it.
private struct SettingsGroup<Content: View>: View {
  let title: String
  var footer: String?
  @ViewBuilder let content: Content

  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      Text(t(title)).font(.subheadline.weight(.medium)).foregroundStyle(.secondary).padding(.horizontal, 16)
        .accessibilityAddTraits(.isHeader)
      VStack(spacing: 0) { content }
        .tint(.primary).background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
      if let footer {
        Text(footer).font(.footnote).foregroundStyle(.secondary).multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(.top, 8)
      }
    }
  }
}

private struct SettingsDivider: View {
  var body: some View { Divider().padding(.leading, 16) }
}

/// A white symbol on a small rounded square of colour, at the start of a settings row.
private struct SettingsIcon: View {
  let symbol: String
  let color: Color

  var body: some View {
    Image(systemName: symbol).font(.system(size: 15, weight: .semibold)).foregroundStyle(.white)
      .frame(width: 30, height: 30).background(color, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
      .accessibilityHidden(true)
  }
}

extension View {
  fileprivate func settingsRow() -> some View {
    padding(.horizontal, 16).padding(.vertical, 8).frame(minHeight: 52).contentShape(Rectangle())
  }
}

/// A row that picks one value from a menu: the value in the accent colour with the up-down mark.
private struct PickerRow<Options: View>: View {
  let icon: String
  let color: Color
  let title: String
  let value: String
  @ViewBuilder let options: Options

  var body: some View {
    Menu {
      options
    } label: {
      HStack(spacing: 12) {
        SettingsIcon(symbol: icon, color: color)
        Text(t(title)).foregroundStyle(Color.primary)
        Spacer(minLength: 8)
        HStack(spacing: 4) {
          Text(value).lineLimit(1)
          Image(systemName: "chevron.up.chevron.down").font(.caption.weight(.semibold))
        }.foregroundStyle(WFStyle.accent)
      }.settingsRow()
    }
  }
}

/// A row that opens a screen: its name, the value it has now and a chevron.
private struct NavigationRow: View {
  let icon: String
  let color: Color
  let title: String
  var value: String?

  var body: some View {
    HStack(spacing: 12) {
      SettingsIcon(symbol: icon, color: color)
      Text(t(title)).foregroundStyle(Color.primary)
      Spacer(minLength: 8)
      if let value { Text(value).foregroundStyle(.secondary).lineLimit(1) }
      Image(systemName: "chevron.right").font(.footnote.weight(.bold)).foregroundStyle(.secondary).accessibilityHidden(true)
    }.settingsRow()
  }
}

/// A row that opens a web page: a small arrow at the end.
private struct LinkRow: View {
  let icon: String
  let color: Color
  let title: String

  var body: some View {
    HStack(spacing: 12) {
      SettingsIcon(symbol: icon, color: color)
      Text(t(title)).foregroundStyle(Color.primary)
      Spacer(minLength: 8)
      Image(systemName: "arrow.up.right").font(.footnote.weight(.semibold)).foregroundStyle(.secondary)
    }.settingsRow()
  }
}
