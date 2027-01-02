import SwiftUI
import UserNotifications

/// Which local notifications the player wants. All are off at first; the permission is asked when one is turned on.
struct NotificationsView: View {
  @Environment(\.openURL) private var openURL
  @Environment(\.scenePhase) private var scenePhase
  @AppStorage(NotificationPrefs.baroKey) private var baro = false
  @AppStorage(NotificationPrefs.cetusKey) private var cetus = false
  @AppStorage(NotificationPrefs.vallisKey) private var vallis = false
  @AppStorage(NotificationPrefs.dailyKey) private var daily = false
  @AppStorage(NotificationPrefs.weeklyKey) private var weekly = false
  @AppStorage(NotificationPrefs.leadKey) private var lead = NotificationPrefs.defaultLead
  @State private var denied = false

  var body: some View {
    Form {
      if denied {
        Section {
          Text(t("notifyDenied")).foregroundStyle(.secondary)
          Button(t("notifyOpenSettings")) {
            if let url = URL(string: UIApplication.openNotificationSettingsURLString) { openURL(url) }
          }
        }
      }
      Section {
        Toggle(t("notifyBaro"), isOn: asking($baro))
      }
      Section {
        Toggle(t("notifyCetus"), isOn: asking($cetus))
        Toggle(t("notifyVallis"), isOn: asking($vallis))
        Picker(t("notifyLead"), selection: $lead) {
          ForEach(notifyLeadChoices().map { Int($0) }, id: \.self) { Text(tf("notifyMinutes", $0)).tag($0) }
        }
      }
      Section {
        Toggle(t("notifyDaily"), isOn: asking($daily))
        Toggle(t("notifyWeekly"), isOn: asking($weekly))
      }
    }
    .tint(WFStyle.accent)
    .navigationTitle(t("notifications"))
    .navigationBarTitleDisplayMode(.inline)
    .onChange(of: lead) { NotificationScheduler.shared.reschedule() }
    // Also after coming back from the system settings.
    .onChange(of: scenePhase, initial: true) { _, phase in
      if phase == .active { Task { await checkPermission() } }
    }
  }

  /// A switch that stays off when the player does not allow notifications.
  private func asking(_ value: Binding<Bool>) -> Binding<Bool> {
    Binding(
      get: { value.wrappedValue },
      set: { on in
        value.wrappedValue = on
        Task {
          if on {
            let granted = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
            if !granted { value.wrappedValue = false }
            denied = !granted
          }
          NotificationScheduler.shared.reschedule()
        }
      })
  }

  private func checkPermission() async {
    let status = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    denied = status == .denied
  }
}
