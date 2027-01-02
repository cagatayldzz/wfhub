import Foundation

/// The tab the app opens on, chosen in the settings. A tapped widget still opens its own screen over it.
enum StartTab: String, CaseIterable, Identifiable {
  // In the order of the tab bar: the position is the tag of the tab.
  case home, activities, market, codex

  static let storageKey = "startTab"

  var id: String { rawValue }
  var tabIndex: Int { Self.allCases.firstIndex(of: self) ?? 0 }
  /// The translation key of its name, the one the tab bar uses.
  var nameKey: String { rawValue }

  static var stored: StartTab {
    UserDefaults.standard.string(forKey: storageKey).flatMap(StartTab.init) ?? .home
  }
}
