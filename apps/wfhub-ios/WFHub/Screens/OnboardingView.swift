import SwiftUI
import UserNotifications

/// The welcome screens of the first launch: the language (the one of the phone, or English when the phone's is not one of
/// ours, and it can be changed here), what the app offers, the look (theme and appearance) and the profile (Tenno name and
/// platform), with the reminders and the parts of the Home screen. A player who updates is shown what is new instead of the
/// tour. Skip goes to the last page, and everything can be changed later in the settings, where the tour can be watched again
/// (`replay`): it has nothing to set. Android: `OnboardingScreen`.
struct OnboardingView: View {
  /// Set once these screens are done. Named after the version that brought them: a new name shows them once more to everyone
  /// (the screens before 3.0 used `onboarded`).
  static let seenKey = "onboarded-3.0"

  var replay = false
  let onFinish: () -> Void
  @AppStorage("appLanguage") private var language = "system"
  @AppStorage("tennoName") private var storedName = "Tenno"
  @AppStorage("platform") private var storedPlatform = "pc"
  @AppStorage("appTheme") private var appearance = "system"
  @AppStorage(AppTheme.storageKey) private var colorTheme = AppTheme.standard.rawValue
  @AppStorage(HomeLayout.storageKey) private var storedLayout = ""
  @AppStorage(StartTab.storageKey) private var startTab = StartTab.home.rawValue
  @AppStorage(NotificationPrefs.baroKey) private var notifyBaro = false
  @AppStorage(NotificationPrefs.cetusKey) private var notifyCetus = false
  @AppStorage(NotificationPrefs.vallisKey) private var notifyVallis = false
  @AppStorage(NotificationPrefs.dailyKey) private var notifyDaily = false
  @AppStorage(NotificationPrefs.weeklyKey) private var notifyWeekly = false
  @State private var notifyDenied = false
  @State private var appIcon = UIApplication.shared.alternateIconName
  @Environment(\.accessibilityReduceMotion) private var reduceMotion
  // Development shortcut: `--onboarding --onboarding-page 2` opens that page.
  @State private var page: Int = {
    let args = ProcessInfo.processInfo.arguments
    guard let index = args.firstIndex(of: "--onboarding-page"), index + 1 < args.count, let page = Int(args[index + 1]) else { return 0 }
    return max(page, 0)
  }()
  /// Whether the player finished the welcome screens of an earlier version. Read once, as the screens open.
  @State private var returning = UserDefaults.standard.bool(forKey: "onboarded")
  @State private var name = ""
  @State private var platform = "pc"
  @State private var provider = WorldState.provider(for: UserDefaults.standard.string(forKey: WorldState.providerKey))
  @FocusState private var editingName: Bool

  private enum Step { case welcome, news, live, explore, track, widgets, notify, look, home, profile }

  private var steps: [Step] {
    if replay { return [.welcome, .live, .explore, .track, .widgets] }
    let setup: [Step] = [.widgets, .notify, .look, .home, .profile]
    return (returning ? [.welcome, .news] : [.welcome, .live, .explore, .track]) + setup
  }
  private var lastPage: Int { steps.count - 1 }

  private static let languages: [(String, String)] = [
    ("de", "Deutsch"), ("en", "English"), ("es", "Español"), ("fr", "Français"),
    ("it", "Italiano"), ("ja", "日本語"), ("ko", "한국어"), ("pl", "Polski"),
    ("pt", "Português"), ("ru", "Русский"), ("th", "ไทย"), ("tr", "Türkçe"),
    ("uk", "Українська"), ("zh", "简体中文"), ("zh-Hant", "繁體中文")
  ]
  private static let platforms: [(String, String)] = [("pc", "PC"), ("xb1", "Xbox"), ("swi", "Nintendo Switch"), ("ps4", "PlayStation")]

  private struct Feature {
    let icon: String
    let key: String
  }

  /// The language shown as chosen: the one of the phone while nothing was picked.
  private var shownLanguage: String {
    language == "system" ? resolveLanguage(preferred: Locale.preferredLanguages) : language
  }

  private var look: AppTheme { AppTheme(rawValue: colorTheme) ?? .standard }

  var body: some View {
    ZStack {
      Color(uiColor: .systemBackground).ignoresSafeArea()
      LinearGradient(colors: [look.face.opacity(0.18), .clear], startPoint: .top, endPoint: .center).ignoresSafeArea()
      ThemeOverlay(theme: look)
      VStack(spacing: 0) {
        topBar
        TabView(selection: $page) {
          ForEach(Array(steps.enumerated()), id: \.element) { index, step in
            stepView(step, active: page == index).tag(index)
          }
        }
        .tabViewStyle(.page(indexDisplayMode: .never))
        mainButton
      }
      .frame(maxWidth: 520)
    }
    .tint(look.accent)
    .onChange(of: page) { _, _ in editingName = false }
    .onAppear {
      page = min(page, lastPage)
      name = storedName == "Tenno" ? "" : storedName
      platform = storedPlatform
    }
    // iCloud can answer while these screens are up (`ProfileSync`): finishing must not write the old values over it.
    .onChange(of: storedName) { _, value in if !replay { name = value == "Tenno" ? "" : value } }
    .onChange(of: storedPlatform) { _, value in platform = value }
  }

  private func finish() {
    // Watching the tour again changes nothing.
    guard !replay else { return onFinish() }
    let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
    storedName = trimmed.isEmpty ? "Tenno" : trimmed
    storedPlatform = platform
    UserDefaults.standard.set(providerSetting(provider: provider), forKey: WorldState.providerKey)
    // On a first install, keeps the language shown here, even when it is the one of the phone. A player who updates and
    // follows the phone's language goes on following it.
    if !UserDefaults.standard.bool(forKey: "onboarded") {
      language = shownLanguage
      UserDefaults.standard.set(true, forKey: "onboarded")
    }
    onFinish()
  }

  private func go(to target: Int) {
    withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.3)) { page = target }
  }

  @ViewBuilder
  private func stepView(_ step: Step, active: Bool) -> some View {
    switch step {
    case .welcome: welcomePage(active)
    case .news:
      featurePage(
        active, title: "onboardingNewsTitle", detail: "onboardingNewsDetail",
        features: [
          Feature(icon: "square.grid.2x2.fill", key: "whatsNewWidgetsText"),
          Feature(icon: "bell.fill", key: "onboardingNewsNotify"),
          Feature(icon: "checklist", key: "onboardingChecklist"),
          Feature(icon: "antenna.radiowaves.left.and.right", key: "onboardingNightwaveTrack"),
          Feature(icon: "tag.fill", key: "onboardingMarketTools"),
          Feature(icon: "magnifyingglass", key: "onboardingSearch"),
          Feature(icon: "scope", key: "onboardingNewsStats"),
          Feature(icon: "rectangle.3.group.fill", key: "onboardingNewsHome"),
          Feature(icon: "app.fill", key: "onboardingNewsIcons")
        ]
      ) { ChecklistDemo(active: active, accent: look.accent) }
    case .live:
      featurePage(
        active, title: "onboardingLiveTitle",
        features: [
          Feature(icon: "clock.arrow.circlepath", key: "onboardingCycles"),
          Feature(icon: "bolt.fill", key: "onboardingActivities"),
          Feature(icon: "bag.badge.questionmark", key: "onboardingBaro"),
          Feature(icon: "antenna.radiowaves.left.and.right", key: "onboardingNightwave"),
          Feature(icon: "exclamationmark.triangle.fill", key: "onboardingAlerts")
        ]
      ) { CycleDemo(active: active, accent: look.accent) }
    case .explore:
      featurePage(
        active, title: "onboardingExploreTitle",
        features: [
          Feature(icon: "bag.fill", key: "onboardingMarket"),
          Feature(icon: "tag.fill", key: "onboardingMarketTools"),
          Feature(icon: "book.fill", key: "onboardingCodex"),
          Feature(icon: "scope", key: "onboardingNewsStats"),
          Feature(icon: "magnifyingglass", key: "onboardingSearch")
        ]
      ) { SearchDemo(active: active, accent: look.accent) }
    case .track:
      featurePage(
        active, title: "onboardingTrackTitle",
        features: [
          Feature(icon: "checklist", key: "onboardingChecklist"),
          Feature(icon: "plus.circle.fill", key: "onboardingObjectives"),
          Feature(icon: "antenna.radiowaves.left.and.right", key: "onboardingNightwaveTrack"),
          Feature(icon: "checkmark.seal.fill", key: "onboardingMastery"),
          Feature(icon: "iphone", key: "checklistLocalNote")
        ]
      ) { ChecklistDemo(active: active, accent: look.accent) }
    case .widgets:
      featurePage(
        active, title: "whatsNewWidgetsTitle", detail: "onboardingWidgetsHint", isNew: true,
        features: [
          Feature(icon: "globe.europe.africa.fill", key: "widgetCyclesDescription"),
          Feature(icon: "cart.fill", key: "widgetBaroDescription"),
          Feature(icon: "checklist", key: "widgetChecklistDescription"),
          Feature(icon: "lock.fill", key: "onboardingWidgetsLock")
        ]
      ) { WidgetDemo(active: active, accent: look.accent) }
    case .notify: notifyPage(active)
    case .look: lookPage(active)
    case .home: homePage(active)
    case .profile: profilePage(active)
    }
  }

  // MARK: - Chrome

  private var topBar: some View {
    HStack(spacing: 12) {
      Button {
        go(to: page - 1)
      } label: {
        Image(systemName: "chevron.left").font(.body.weight(.bold)).frame(width: 44, height: 44).contentShape(Rectangle())
      }
      .accessibilityLabel(t("onboardingBack"))
      .opacity(page == 0 ? 0 : 1)
      .disabled(page == 0)

      HStack(spacing: 5) {
        ForEach(0...lastPage, id: \.self) { index in
          Capsule().fill(index <= page ? look.accent : Color.secondary.opacity(0.25)).frame(height: 5)
        }
      }
      .animation(.easeInOut(duration: 0.25), value: page)
      .accessibilityHidden(true)

      Button {
        go(to: lastPage)
      } label: {
        Text(t("onboardingSkip")).font(.subheadline.weight(.semibold)).lineLimit(1).frame(minWidth: 44, minHeight: 44)
      }
      .opacity(page == lastPage ? 0 : 1)
      .disabled(page == lastPage)
    }
    .padding(.horizontal, 16)
  }

  private var mainButton: some View {
    Button {
      if page == lastPage { finish() } else { go(to: page + 1) }
    } label: {
      Text(page == lastPage ? t(replay ? "onboardingDone" : "onboardingStart") : t("onboardingNext")).font(.headline).foregroundStyle(look.onFace)
        .frame(maxWidth: .infinity).padding(.vertical, 16)
        .background(look.face).clipShape(RoundedRectangle(cornerRadius: 14))
    }
    .padding(.horizontal, 24).padding(.top, 12).padding(.bottom, 16)
  }

  /// A page centred when it fits, scrolling when it does not (small phones, landscape, large text).
  private func scrollingPage<Content: View>(@ViewBuilder content: () -> Content) -> some View {
    let body = content()
    return GeometryReader { proxy in
      ScrollView {
        VStack(spacing: 20) { body }
          .padding(.horizontal, 24).padding(.vertical, 16)
          .frame(maxWidth: .infinity, minHeight: proxy.size.height)
      }
      .scrollBounceBehavior(.basedOnSize)
      .scrollDismissesKeyboard(.interactively)
    }
  }

  private func pageTitle(_ key: String) -> some View {
    Text(t(key)).font(.title.bold()).multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
  }

  private func hint(_ key: String) -> some View {
    Text(t(key)).font(.subheadline).foregroundStyle(.secondary).multilineTextAlignment(.center)
  }

  // MARK: - Pages

  private func welcomePage(_ active: Bool) -> some View {
    scrollingPage {
      Image("Logo").resizable().scaledToFit()
        .frame(width: 112, height: 112).clipShape(RoundedRectangle(cornerRadius: 25))
        .shadow(color: look.face.opacity(0.45), radius: 28)
        .accessibilityHidden(true)
        .reveal(active, order: 0)
      NameTiles(active: active, accent: look.accent)
      VStack(spacing: 10) {
        Text(verbatim: "3.0").font(.caption.weight(.heavy)).foregroundStyle(look.onFace)
          .padding(.horizontal, 10).padding(.vertical, 4).background(look.face, in: Capsule())
        pageTitle("onboardingWelcome")
        hint("onboardingTagline")
      }
      .reveal(active, order: 1)
      HStack(spacing: 10) {
        stat(categoryRoutes().count, "onboardingStatCategories")
        stat(Self.languages.count, "onboardingStatLanguages")
        stat(AppTheme.allCases.count, "onboardingStatThemes")
      }
      .fixedSize(horizontal: false, vertical: true)
      .reveal(active, order: 2)
      Menu {
        ForEach(Self.languages, id: \.0) { code, title in
          Button {
            language = code
          } label: {
            if shownLanguage == code { Label(title, systemImage: "checkmark") } else { Text(title) }
          }
        }
      } label: {
        HStack(spacing: 8) {
          Image(systemName: "globe").foregroundStyle(look.accent)
          Text(Self.languages.first { $0.0 == shownLanguage }?.1 ?? "English").foregroundStyle(.primary)
          Image(systemName: "chevron.up.chevron.down").font(.caption.bold()).foregroundStyle(.secondary)
        }
        .font(.callout.weight(.semibold))
        .padding(.horizontal, 16).frame(minHeight: 48)
        .background(Color(uiColor: .secondarySystemBackground)).clipShape(Capsule())
      }
      .accessibilityLabel(t("onboardingLanguage"))
      .reveal(active, order: 3)
    }
  }

  /// A number of the app with its label under it; the text holds the number (`%lld`), which is shown large.
  private func stat(_ count: Int, _ key: String) -> some View {
    let label = t(key).replacingOccurrences(of: "%lld", with: "").trimmingCharacters(in: .whitespaces)
    return VStack(spacing: 2) {
      Text("\(count)").font(.title2.weight(.heavy)).foregroundStyle(look.accent)
      Text(label).font(.caption).foregroundStyle(.secondary).multilineTextAlignment(.center)
    }
    .frame(maxWidth: .infinity, maxHeight: .infinity).padding(.vertical, 12).padding(.horizontal, 4)
    .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
    .accessibilityElement(children: .combine)
  }

  private func featurePage<Demo: View>(
    _ active: Bool, title: String, detail: String? = nil, isNew: Bool = false, features: [Feature], @ViewBuilder demo: () -> Demo
  ) -> some View {
    let picture = demo()
    return scrollingPage {
      VStack(spacing: 8) {
        if isNew { newBadge }
        pageTitle(title)
        if let detail { hint(detail) }
      }
      .reveal(active, order: 0)
      picture.reveal(active, order: 1)
      VStack(spacing: 0) {
        ForEach(Array(features.enumerated()), id: \.element.key) { order, feature in
          if order > 0 { Divider().padding(.leading, 68) }
          HStack(spacing: 14) {
            iconTile(feature.icon)
            Text(t(feature.key)).font(.subheadline.weight(.medium)).fixedSize(horizontal: false, vertical: true)
              .frame(maxWidth: .infinity, alignment: .leading)
          }
          .padding(12)
          .accessibilityElement(children: .combine)
          .reveal(active, order: order + 2)
        }
      }
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 16))
    }
  }

  private func iconTile(_ icon: String) -> some View {
    Image(systemName: icon).font(.system(size: 18, weight: .semibold)).foregroundStyle(look.accent)
      .frame(width: 42, height: 42).background(look.accent.opacity(0.12)).clipShape(RoundedRectangle(cornerRadius: 11))
      .accessibilityHidden(true)
  }

  private var newBadge: some View {
    Text(t("onboardingNew")).font(.caption.weight(.heavy)).textCase(.uppercase).foregroundStyle(look.accent)
      .padding(.horizontal, 10).padding(.vertical, 4).background(look.accent.opacity(0.14), in: Capsule())
  }

  /// A card of rows, as the feature lists are.
  private func card<Content: View>(@ViewBuilder content: () -> Content) -> some View {
    VStack(spacing: 0) { content() }
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 16))
  }

  private func switchRow(_ icon: String, _ title: String, isOn: Binding<Bool>) -> some View {
    Toggle(isOn: isOn) {
      HStack(spacing: 14) {
        iconTile(icon)
        Text(title).font(.subheadline.weight(.medium))
      }
    }
    .tint(look.accent)
    .padding(12)
  }

  private var rowDivider: some View { Divider().padding(.leading, 68) }

  private func notifyPage(_ active: Bool) -> some View {
    scrollingPage {
      VStack(spacing: 8) {
        newBadge
        pageTitle("onboardingNotifyTitle")
        hint("onboardingNotifyHint")
      }
      .reveal(active, order: 0)
      NotificationDemo(active: active, accent: look.accent).reveal(active, order: 1)
      card {
        switchRow("cart.fill", t("notifyBaro"), isOn: asking($notifyBaro))
        rowDivider
        switchRow("moon.stars.fill", t("notifyCetus"), isOn: asking($notifyCetus))
        rowDivider
        switchRow("thermometer.sun.fill", t("notifyVallis"), isOn: asking($notifyVallis))
        rowDivider
        switchRow("sunrise.fill", t("notifyDaily"), isOn: asking($notifyDaily))
        rowDivider
        switchRow("calendar", t("notifyWeekly"), isOn: asking($notifyWeekly))
      }
      .reveal(active, order: 2)
      if notifyDenied { hint("notifyDenied") }
    }
  }

  /// A switch that stays off when the player does not allow notifications (as in `NotificationsView`).
  private func asking(_ value: Binding<Bool>) -> Binding<Bool> {
    Binding(
      get: { value.wrappedValue },
      set: { on in
        value.wrappedValue = on
        Task {
          if on {
            let granted = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
            if !granted { value.wrappedValue = false }
            notifyDenied = !granted
          }
          NotificationScheduler.shared.reschedule()
        }
      })
  }

  private func homePage(_ active: Bool) -> some View {
    scrollingPage {
      VStack(spacing: 8) {
        newBadge
        pageTitle("onboardingHomeTitle")
        hint("onboardingHomeHint")
      }
      .reveal(active, order: 0)
      card {
        let blocks = HomeLayout(stored: storedLayout).order
        ForEach(Array(blocks.enumerated()), id: \.element) { index, block in
          if index > 0 { Divider().padding(.leading, 16) }
          Toggle(block.title, isOn: shown(block)).font(.subheadline.weight(.medium)).tint(look.accent)
            .padding(.horizontal, 16).padding(.vertical, 9)
        }
      }
      .reveal(active, order: 1)
      VStack(alignment: .leading, spacing: 10) {
        Text(t("startTab")).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
        Picker(t("startTab"), selection: $startTab) {
          ForEach(StartTab.allCases) { Text(t($0.nameKey)).tag($0.rawValue) }
        }
        .pickerStyle(.segmented)
      }
      .reveal(active, order: 2)
    }
  }

  private func shown(_ block: HomeBlock) -> Binding<Bool> {
    Binding(
      get: { !HomeLayout(stored: storedLayout).hidden.contains(block) },
      set: { show in
        var changed = HomeLayout(stored: storedLayout)
        if show { changed.hidden.remove(block) } else { changed.hidden.insert(block) }
        storedLayout = changed.stored
      })
  }

  private var iconPicker: some View {
    VStack(alignment: .leading, spacing: 10) {
      Text(t("appIconTitle")).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
      ScrollView(.horizontal, showsIndicators: false) {
        HStack(spacing: 10) {
          ForEach(["", "Tau", "Corpus", "Infested", "Void", "Stalker"], id: \.self) { id in
            iconButton(id)
          }
        }
        .padding(2)
      }
    }
    .frame(maxWidth: .infinity, alignment: .leading)
  }

  private func iconButton(_ id: String) -> some View {
    let iconName = id.isEmpty ? nil : "AppIcon-\(id)"
    let chosen = appIcon == iconName
    return Button {
      guard !chosen else { return }
      Task { @MainActor in
        try? await UIApplication.shared.setAlternateIconName(iconName)
        appIcon = UIApplication.shared.alternateIconName
      }
    } label: {
      Image("IconPreview-\(id.isEmpty ? "Default" : id)").resizable().frame(width: 56, height: 56)
        .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
        .padding(3)
        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(chosen ? look.accent : .clear, lineWidth: 2.5))
    }
    .buttonStyle(.plain)
    .accessibilityLabel(t(id.isEmpty ? "themeDefault" : "theme\(id)"))
    .accessibilityAddTraits(chosen ? .isSelected : [])
  }

  private func lookPage(_ active: Bool) -> some View {
    scrollingPage {
      VStack(spacing: 8) {
        pageTitle("onboardingThemeTitle")
        hint("onboardingThemeHint")
      }
      .reveal(active, order: 0)
      Picker(t("appearance"), selection: $appearance) {
        Text(t("system")).tag("system")
        Text(t("light")).tag("light")
        Text(t("dark")).tag("dark")
      }
      .pickerStyle(.segmented)
      .reveal(active, order: 1)
      iconPicker.reveal(active, order: 2)
      LazyVGrid(columns: [GridItem(.adaptive(minimum: 72), spacing: 8, alignment: .top)], spacing: 16) {
        ForEach(AppTheme.groups.flatMap(\.themes), id: \.self) { theme in
          themeButton(theme)
        }
      }
      .reveal(active, order: 2)
    }
  }

  private func themeButton(_ theme: AppTheme) -> some View {
    let chosen = look == theme
    return Button {
      colorTheme = theme.rawValue
    } label: {
      VStack(spacing: 6) {
        Image(systemName: theme.iconName).font(.system(size: 20, weight: .semibold)).foregroundStyle(theme.onFace)
          .frame(width: 52, height: 52).background(theme.face).clipShape(Circle())
          .padding(4)
          .overlay(Circle().strokeBorder(chosen ? theme.accent : .clear, lineWidth: 2.5))
        Text(t(theme.nameKey)).font(.caption2.weight(chosen ? .bold : .regular))
          .foregroundStyle(chosen ? Color.primary : Color.secondary)
          .lineLimit(2).multilineTextAlignment(.center)
      }
      .frame(maxWidth: .infinity)
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(chosen ? .isSelected : [])
  }

  private func profilePage(_ active: Bool) -> some View {
    scrollingPage {
      VStack(spacing: 8) {
        pageTitle("onboardingProfileTitle")
        hint("onboardingProfileHint")
      }
      .reveal(active, order: 0)
      HStack(spacing: 12) {
        iconTile("person.crop.circle")
        VStack(alignment: .leading, spacing: 4) {
          Text(t("tennoName")).font(.caption).foregroundStyle(.secondary)
          TextField("Tenno", text: $name).textInputAutocapitalization(.never).autocorrectionDisabled()
            .font(.body.weight(.semibold)).focused($editingName).submitLabel(.done)
        }
      }
      .padding(14)
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
      .reveal(active, order: 1)
      VStack(alignment: .leading, spacing: 10) {
        Text(t("platform")).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
        LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible())], spacing: 10) {
          ForEach(Self.platforms, id: \.0) { code, title in
            platformButton(code, title: title)
          }
        }
      }
      .reveal(active, order: 2)
      VStack(alignment: .leading, spacing: 10) {
        Text(t("dataSource")).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
        HStack(spacing: 10) {
          ForEach(WorldState.providers, id: \.self) { option in
            choiceButton(WorldState.name(of: option), chosen: provider == option) { provider = option }
          }
        }
        Text(t("dataSourceHint")).font(.caption).foregroundStyle(.secondary)
      }
      .reveal(active, order: 3)
      Label(t("onboardingSyncIos"), systemImage: "icloud").font(.caption).foregroundStyle(.secondary)
        .reveal(active, order: 4)
    }
    .onTapGesture { editingName = false }
  }

  private func platformButton(_ code: String, title: String) -> some View {
    choiceButton(title, chosen: platform == code) { platform = code }
  }

  private func choiceButton(_ title: String, chosen: Bool, choose: @escaping () -> Void) -> some View {
    Button {
      editingName = false
      choose()
    } label: {
      HStack(spacing: 8) {
        Image(systemName: chosen ? "checkmark.circle.fill" : "circle").foregroundStyle(chosen ? look.accent : Color.secondary)
        Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(Color.primary).lineLimit(1).minimumScaleFactor(0.7)
        Spacer(minLength: 0)
      }
      .padding(.horizontal, 12).frame(maxWidth: .infinity, minHeight: 52)
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
      .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(chosen ? look.accent : .clear, lineWidth: 2))
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(chosen ? .isSelected : [])
  }
}

/// The name of the app, one tile for each letter; they pop in one after the other.
private struct NameTiles: View {
  let active: Bool
  let accent: Color
  @Environment(\.accessibilityReduceMotion) private var reduceMotion
  @State private var popped = 0
  private let letters = Array("WFHUB")

  var body: some View {
    HStack(spacing: 7) {
      ForEach(Array(letters.enumerated()), id: \.offset) { index, letter in
        let shown = popped > index || reduceMotion
        Text(String(letter)).font(.system(size: 26, weight: .heavy, design: .rounded)).foregroundStyle(accent)
          .frame(width: 44, height: 50)
          .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 12))
          .scaleEffect(shown ? 1 : 0.3).opacity(shown ? 1 : 0).offset(y: shown ? 0 : 18)
      }
    }
    .accessibilityHidden(true)
    .task(id: active) {
      popped = 0
      guard active else { return }
      for next in 1...letters.count {
        try? await Task.sleep(for: .milliseconds(next == 1 ? 250 : 110))
        guard !Task.isCancelled else { return }
        withAnimation(.spring(response: 0.4, dampingFraction: 0.55)) { popped = next }
      }
    }
  }
}

/// Counts through the steps of a demo again and again while its page is shown; with Reduce Motion it stays on one step.
private struct DemoLoop: ViewModifier {
  let active: Bool
  let count: Int
  let pause: Duration
  @Binding var step: Int
  @Environment(\.accessibilityReduceMotion) private var reduceMotion

  func body(content: Content) -> some View {
    content.task(id: active) {
      step = reduceMotion ? count - 1 : 0
      guard active, !reduceMotion else { return }
      while !Task.isCancelled {
        try? await Task.sleep(for: pause)
        guard !Task.isCancelled else { return }
        withAnimation(.spring(response: 0.45, dampingFraction: 0.75)) { step = (step + 1) % count }
      }
    }
  }
}

/// The card a demo plays in. A demo is a picture of the app, not live data, and VoiceOver skips it.
private struct DemoCard<Content: View>: View {
  @ViewBuilder let content: Content

  var body: some View {
    content
      .padding(16).frame(maxWidth: .infinity, minHeight: 132)
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 16))
      .accessibilityHidden(true)
  }
}

/// A world cycle turning from day to night and back.
private struct CycleDemo: View {
  let active: Bool
  let accent: Color
  @State private var step = 0

  var body: some View {
    let night = step == 1
    DemoCard {
      VStack(spacing: 14) {
        HStack(spacing: 14) {
          Image(systemName: night ? "moon.stars.fill" : "sun.max.fill").font(.system(size: 34))
            .foregroundStyle(night ? Color.indigo : Color.orange)
            .contentTransition(.symbolEffect(.replace))
            .frame(width: 52, height: 52)
          VStack(alignment: .leading, spacing: 2) {
            Text("Cetus").font(.headline)
            Text(t(night ? "night" : "day")).font(.subheadline).foregroundStyle(.secondary).contentTransition(.opacity)
          }
          Spacer(minLength: 0)
        }
        GeometryReader { proxy in
          Capsule().fill(Color.secondary.opacity(0.2))
            .overlay(alignment: .leading) { Capsule().fill(accent).frame(width: proxy.size.width * (night ? 0.82 : 0.3)) }
        }
        .frame(height: 7)
      }
    }
    .modifier(DemoLoop(active: active, count: 2, pause: .milliseconds(1800), step: $step))
  }
}

/// A search being typed, and the item it finds.
private struct SearchDemo: View {
  let active: Bool
  let accent: Color
  @State private var step = 0
  private let word = "Wisp Prime"

  var body: some View {
    // One step for each letter, then a few with the result.
    let typed = String(word.prefix(step))
    let found = step >= word.count
    DemoCard {
      VStack(spacing: 10) {
        HStack(spacing: 10) {
          Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
          Text(typed.isEmpty ? t("search") : typed).foregroundStyle(typed.isEmpty ? Color.secondary : Color.primary)
          Spacer(minLength: 0)
        }
        .padding(.horizontal, 12).frame(height: 40)
        .background(Color(uiColor: .tertiarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 10))
        HStack(spacing: 10) {
          Image(systemName: "sparkles").foregroundStyle(accent).frame(width: 40, height: 40)
            .background(accent.opacity(0.12)).clipShape(RoundedRectangle(cornerRadius: 10))
          VStack(alignment: .leading, spacing: 2) {
            Text(word).font(.subheadline.weight(.bold))
            Text(t("warframes")).font(.caption).foregroundStyle(.secondary)
          }
          Spacer(minLength: 0)
          Image(systemName: "chevron.right").foregroundStyle(.secondary)
        }
        .opacity(found ? 1 : 0).offset(y: found ? 0 : 10)
      }
      .font(.subheadline)
    }
    .modifier(DemoLoop(active: active, count: word.count + 10, pause: .milliseconds(180), step: $step))
  }
}

/// Objectives of the checklist being ticked one after the other.
private struct ChecklistDemo: View {
  let active: Bool
  let accent: Color
  @State private var step = 0
  private let objectives = ["objectiveTribute", "objectiveSortie", "objectiveNightwaveDaily"]

  var body: some View {
    DemoCard {
      VStack(alignment: .leading, spacing: 12) {
        ForEach(Array(objectives.enumerated()), id: \.element) { index, key in
          let done = step > index
          HStack(spacing: 12) {
            Image(systemName: done ? "checkmark.circle.fill" : "circle").font(.title3)
              .foregroundStyle(done ? accent : Color.secondary)
              .contentTransition(.symbolEffect(.replace))
            Text(t(key)).font(.subheadline.weight(.medium)).strikethrough(done)
              .foregroundStyle(done ? Color.secondary : Color.primary)
            Spacer(minLength: 0)
          }
        }
        ProgressView(value: Double(min(step, objectives.count)), total: Double(objectives.count)).tint(accent)
      }
    }
    // The last step is a pause with everything ticked.
    .modifier(DemoLoop(active: active, count: objectives.count + 2, pause: .milliseconds(800), step: $step))
  }
}

/// The three widgets in small, their numbers moving.
private struct WidgetDemo: View {
  let active: Bool
  let accent: Color
  @State private var step = 0

  var body: some View {
    DemoCard {
      HStack(spacing: 10) {
        tile("Cetus") {
          Image(systemName: step % 2 == 0 ? "sun.max.fill" : "moon.stars.fill").font(.title2)
            .foregroundStyle(step % 2 == 0 ? Color.orange : Color.indigo).contentTransition(.symbolEffect(.replace))
        }
        tile("Baro") {
          Image(systemName: "cart.fill").font(.title2).foregroundStyle(accent)
        }
        tile("\(min(step + 1, 3))/3") {
          ZStack {
            Circle().stroke(Color.secondary.opacity(0.2), lineWidth: 4)
            Circle().trim(from: 0, to: Double(min(step + 1, 3)) / 3).stroke(accent, style: StrokeStyle(lineWidth: 4, lineCap: .round))
              .rotationEffect(.degrees(-90))
          }
          .frame(width: 28, height: 28)
        }
      }
    }
    .modifier(DemoLoop(active: active, count: 4, pause: .milliseconds(1100), step: $step))
  }

  private func tile<Picture: View>(_ label: String, @ViewBuilder picture: () -> Picture) -> some View {
    VStack(spacing: 10) {
      picture().frame(height: 32)
      Text(label).font(.caption.weight(.bold)).monospacedDigit()
    }
    .frame(maxWidth: .infinity, minHeight: 92)
    .background(Color(uiColor: .tertiarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 18))
  }
}

/// Notifications arriving one after the other.
private struct NotificationDemo: View {
  let active: Bool
  let accent: Color
  @State private var step = 0

  var body: some View {
    let titles = [t("notifyBaroTitle"), tf("notifyCetusTitle", 5), t("notifyDailyTitle")]
    HStack(spacing: 12) {
      Image("Logo").resizable().scaledToFit().frame(width: 40, height: 40).clipShape(RoundedRectangle(cornerRadius: 9))
      VStack(alignment: .leading, spacing: 2) {
        Text(verbatim: "WFHub").font(.caption.weight(.bold)).foregroundStyle(accent)
        Text(titles[step % titles.count]).font(.subheadline.weight(.medium)).lineLimit(2)
      }
      Spacer(minLength: 0)
    }
    .id(step)
    .transition(.move(edge: .top).combined(with: .opacity))
    .padding(12).frame(maxWidth: .infinity, minHeight: 72)
    .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 20))
    .accessibilityHidden(true)
    .modifier(DemoLoop(active: active, count: 3, pause: .milliseconds(2000), step: $step))
  }
}

/// The parts of a page come in one after the other when the page is shown; with Reduce Motion they are simply there.
private struct Reveal: ViewModifier {
  let active: Bool
  let order: Int
  @Environment(\.accessibilityReduceMotion) private var reduceMotion
  @State private var shown = false

  func body(content: Content) -> some View {
    content
      .opacity(shown || reduceMotion ? 1 : 0)
      .offset(y: shown || reduceMotion ? 0 : 16)
      .onAppear { update() }
      .onChange(of: active) { _, _ in update() }
  }

  private func update() {
    guard active else {
      shown = false
      return
    }
    withAnimation(.easeOut(duration: 0.35).delay(Double(order) * 0.07)) { shown = true }
  }
}

extension View {
  fileprivate func reveal(_ active: Bool, order: Int) -> some View { modifier(Reveal(active: active, order: order)) }
}
