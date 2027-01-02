import SwiftUI
import UserNotifications

/// Local notifications, no server: what is pending is decided by the Rust core (`notify_plan`) from the player's choices and the game state.
/// They are booked again when the app comes to the front and when a choice, the platform, the data source or the language changes.
enum NotificationPrefs {
  static let baroKey = "notifyBaro"
  static let cetusKey = "notifyCetus"
  static let vallisKey = "notifyVallis"
  static let dailyKey = "notifyDaily"
  static let weeklyKey = "notifyWeekly"
  static let leadKey = "notifyLead"
  static let defaultLead = 5

  static var current: NotifyPrefs {
    let defaults = UserDefaults.standard
    return NotifyPrefs(
      baro: defaults.bool(forKey: baroKey), cetus: defaults.bool(forKey: cetusKey), vallis: defaults.bool(forKey: vallisKey),
      daily: defaults.bool(forKey: dailyKey), weekly: defaults.bool(forKey: weeklyKey),
      leadMinutes: UInt32(defaults.object(forKey: leadKey) as? Int ?? defaultLead))
  }
}

@MainActor
final class NotificationScheduler: NSObject, UNUserNotificationCenterDelegate {
  static let shared = NotificationScheduler()

  /// The system keeps 64 pending notifications of an app.
  private static let limit: UInt32 = 60
  private static let prefix = "notify."

  private var work: Task<Void, Never>?
  /// Shows the screen of a tapped notification; one tapped before the app was ready waits in `tapped`.
  var open: ((WidgetLink) -> Void)? {
    didSet {
      if let open, let tapped {
        self.tapped = nil
        open(tapped)
      }
    }
  }
  private var tapped: WidgetLink?

  /// At launch, so a tap that started the app is delivered too.
  static func register() {
    UNUserNotificationCenter.current().delegate = shared
  }

  /// One run at a time; a newer one replaces one that has not booked yet.
  func reschedule() {
    let previous = work
    previous?.cancel()
    work = Task {
      await previous?.value
      await run()
    }
  }

  private func run() async {
    if Task.isCancelled { return }
    let center = UNUserNotificationCenter.current()
    let prefs = NotificationPrefs.current
    let defaults = UserDefaults.standard
    let platform = defaults.string(forKey: "platform") ?? "pc"
    var bodies: [String: String] = [:]
    for endpoint in notifyEndpoints(prefs: prefs) {
      // The last answer stands in when there is no network.
      let key = "notify.body.\(platform).\(endpoint)"
      if let answer = try? await WorldState.get(platform: platform, endpoint: endpoint) {
        defaults.set(answer.text, forKey: key)
      }
      bodies[endpoint] = defaults.string(forKey: key)
    }
    if Task.isCancelled { return }
    let old = await center.pendingNotificationRequests().map(\.identifier).filter { $0.hasPrefix(Self.prefix) }
    center.removePendingNotificationRequests(withIdentifiers: old)
    let now = Int64(Date().timeIntervalSince1970)
    for entry in notifyPlan(prefs: prefs, bodies: bodies, language: currentLanguageCode(), nowUnix: now, limit: Self.limit) {
      let content = UNMutableNotificationContent()
      content.title = entry.title
      content.body = entry.body
      content.sound = .default
      content.userInfo = ["screen": entry.screen]
      try? await center.add(UNNotificationRequest(identifier: Self.prefix + entry.id, content: content, trigger: trigger(entry)))
    }
  }

  private func trigger(_ entry: PlannedNotification) -> UNNotificationTrigger {
    let date = Date(timeIntervalSince1970: TimeInterval(entry.atUnix))
    guard entry.repeats != .never else {
      return UNTimeIntervalNotificationTrigger(timeInterval: max(1, date.timeIntervalSinceNow), repeats: false)
    }
    // The resets are at a UTC time, whatever the time zone of the phone is.
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = TimeZone(identifier: "UTC")!
    var parts = calendar.dateComponents(entry.repeats == .weekly ? [.weekday, .hour, .minute] : [.hour, .minute], from: date)
    parts.calendar = calendar
    parts.timeZone = calendar.timeZone
    return UNCalendarNotificationTrigger(dateMatching: parts, repeats: true)
  }

  nonisolated func userNotificationCenter(
    _ center: UNUserNotificationCenter, willPresent notification: UNNotification,
    withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
  ) {
    completionHandler([.banner, .list, .sound])
  }

  nonisolated func userNotificationCenter(
    _ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
    withCompletionHandler completionHandler: @escaping () -> Void
  ) {
    let screen = response.notification.request.content.userInfo["screen"] as? String
    Task { @MainActor in
      if let link = screen.flatMap(WidgetLink.init(rawValue:)) {
        if let open = self.open { open(link) } else { self.tapped = link }
      }
      completionHandler()
    }
  }
}

private struct NotificationScheduling: ViewModifier {
  let open: (WidgetLink) -> Void
  @Environment(\.scenePhase) private var scenePhase
  @AppStorage("platform") private var platform = "pc"
  @AppStorage("appLanguage") private var language = "system"
  @AppStorage(WorldState.providerKey) private var provider = ""

  func body(content: Content) -> some View {
    content
      .onAppear {
        NotificationScheduler.shared.open = open
      }
      .onChange(of: scenePhase, initial: true) { _, phase in
        if phase == .active { NotificationScheduler.shared.reschedule() }
      }
      .onChange(of: [platform, language, provider]) { NotificationScheduler.shared.reschedule() }
  }
}

extension View {
  func notificationScheduling(open: @escaping (WidgetLink) -> Void) -> some View {
    modifier(NotificationScheduling(open: open))
  }
}
