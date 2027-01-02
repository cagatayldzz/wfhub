import Foundation
import WidgetKit

/// Leaves the widgets the player's choices, when the app comes to the front and when it is left, and has them drawn again when one of
/// those changed.
enum WidgetPublisher {
  static func publish() {
    let defaults = UserDefaults.standard
    let look = AppTheme.current.look
    let settings = WidgetSettings(
      language: currentLanguageCode(),
      platform: defaults.string(forKey: "platform") ?? "pc",
      provider: providerSetting(provider: WorldState.provider(for: defaults.string(forKey: WorldState.providerKey))),
      accentLight: look.accentLight,
      accentDark: look.accentDark,
      objectives: defaults.string(forKey: "objectives") ?? "")
    if settings.write() { WidgetCenter.shared.reloadAllTimelines() }
  }
}
