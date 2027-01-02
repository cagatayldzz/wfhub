import StoreKit
import SwiftUI

@main
struct WFHubApp: App {
  @Environment(\.scenePhase) private var scenePhase
  @StateObject private var ads = AdsManager()
  init() {
    RemoveAds.shared.start()
    GoldShop.shared.start()
    ProfileSync.shared.start()
    NotificationScheduler.register()
  }
  var body: some Scene {
    WindowGroup { RootView().environmentObject(ads) }
      .onChange(of: scenePhase, initial: true) { _, phase in
        // Not over the welcome screens: the consent and tracking prompts wait until they are done (see RootView).
        // The widgets follow the choices made in the app.
        if phase != .inactive { WidgetPublisher.publish() }
        if phase == .active, UserDefaults.standard.bool(forKey: OnboardingView.seenKey) {
          Task { await ads.prepare() }
        }
      }
  }
}

// `Route` (title and endpoint of a screen) and the lists of routes come from the Rust core.
extension Route: Identifiable {
  public var id: String { endpoint }
}

struct RootView: View {
  @Environment(\.requestReview) private var requestReview
  @Environment(\.scenePhase) private var scenePhase
  @EnvironmentObject private var ads: AdsManager
  @State private var rating = RatingCenter()
  /// The screen a tapped widget asked for.
  @State private var widgetLink: WidgetLink?
  @State private var selection =
    ProcessInfo.processInfo.arguments.firstIndex(of: "--preview-tab").flatMap { index in
      let args = ProcessInfo.processInfo.arguments
      return index + 1 < args.count ? Int(args[index + 1]) : nil
    } ?? 0
  @AppStorage("appLanguage") private var language = "system"
  @AppStorage("appTheme") private var theme = "system"
  @AppStorage(AppTheme.storageKey) private var colorTheme = AppTheme.standard.rawValue
  // Everyone sees the welcome screens of 3.0 once, a player who updates and went through the earlier ones included.
  // Development shortcut: `--onboarding` shows them again.
  @State private var showOnboarding =
    !UserDefaults.standard.bool(forKey: OnboardingView.seenKey) || ProcessInfo.processInfo.arguments.contains("--onboarding")
  /// The settings, opened from the profile. Kept here so that they stay open when a new language or theme rebuilds the tabs.
  @State private var showSettings = false
  /// The welcome tour, asked for again in the settings.
  @State private var replayingTour = false
  private var colorScheme: ColorScheme? {
    switch theme {
    case "light": return .light
    case "dark": return .dark
    default: return nil
    }
  }
  var body: some View {
    ZStack {
      mainTabs
      if showOnboarding {
        OnboardingView {
          UserDefaults.standard.set(true, forKey: OnboardingView.seenKey)
          withAnimation { showOnboarding = false }
          Task { await ads.prepare() }
        }
        .transition(.opacity)
      }
      if replayingTour {
        OnboardingView(replay: true) { withAnimation { replayingTour = false } }
          .transition(.opacity)
      }
    }
    .onOpenURL { widgetLink = WidgetLink(url: $0) }
    .notificationScheduling { widgetLink = $0 }
    .sheet(item: $widgetLink) { link in
      NavigationStack { widgetScreen(link).seasonalBackground() }
    }
    .task {
      rating.countLaunch()
      do {
        try await Task.sleep(for: .seconds(4))
      } catch {
        return
      }
      if scenePhase == .active, selection == 0, !showOnboarding, rating.recordRequestIfDue() {
        requestReview()
      }
    }
    .tint(WFStyle.accent)
    .preferredColorScheme(colorScheme)
    .environment(\.locale, language == "system" ? .autoupdatingCurrent : Locale(identifier: language))
  }

  @ViewBuilder private func widgetScreen(_ link: WidgetLink) -> some View {
    switch link {
    case .cycles: CyclesView()
    case .baro: DataScreen(route: activityRoute(endpoint: "voidTrader", fallback: "Baro Ki'Teer"), kind: .activity)
    case .checklist: ChecklistView()
    }
  }

  private var mainTabs: some View {
    TabView(selection: $selection) {
      NavigationStack { HomeView().seasonalBackground() }.tabItem { Label(t("home"), systemImage: "house") }.tag(0)
      NavigationStack { ActivitiesView().seasonalBackground() }.tabItem { Label(t("activities"), systemImage: "bolt") }.tag(1)
      NavigationStack { MarketView().seasonalBackground() }.tabItem { Label(t("market"), systemImage: "bag") }.tag(2)
      NavigationStack { CodexCategoriesView().seasonalBackground() }.tabItem { Label(t("codex"), systemImage: "book") }.tag(3)
      NavigationStack {
        ProfileView(showSettings: $showSettings)
          .seasonalBackground()
          .navigationDestination(isPresented: $showSettings) {
            SettingsView { withAnimation { replayingTour = true } }.seasonalBackground()
          }
      }.tabItem { Label(t("settingsProfile"), systemImage: "person") }.tag(4)
    }
    .id(language + colorTheme)
  }
}

enum RouteKind { case activity, category }

extension View {
  /// Draws the festive layer of the theme (snow, decorations) behind the screen: the content is drawn after it, so it never
  /// covers text or pictures.
  func seasonalBackground() -> some View {
    background { ThemeOverlay(theme: AppTheme.current) }
  }
}
