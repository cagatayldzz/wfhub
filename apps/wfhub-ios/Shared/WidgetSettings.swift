import Foundation

/// The choices of the player that the widgets follow, left by the app in the shared container. The widgets get the game state themselves;
/// nothing else of the app (no name, no account) is in it. Android needs none of this: its widgets run in the app's own process.
struct WidgetSettings: Codable, Equatable {
  var language: String
  var platform: String
  /// The data source, as `providerSetting` of the core writes it.
  var provider: String
  /// The accent colour of the chosen theme, light and dark.
  var accentLight: UInt32
  var accentDark: UInt32
  /// The checklist as the core stores it (`objective_list`).
  var objectives: String

  static let appGroup = "group.com.wfhub.cagatayldzz"

  static var sharedFile: URL? {
    FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: appGroup)?.appendingPathComponent("widget.json")
  }

  /// `nil` before the app wrote it (or when it does not read).
  static func read(from file: URL? = sharedFile) -> WidgetSettings? {
    guard let file, let data = try? Data(contentsOf: file) else { return nil }
    return try? JSONDecoder().decode(WidgetSettings.self, from: data)
  }

  /// Writes the file. `true` only when what it says changed, which is when the widgets have to be drawn again.
  func write(to file: URL? = sharedFile) -> Bool {
    guard let file, WidgetSettings.read(from: file) != self, let data = try? JSONEncoder().encode(self) else { return false }
    return (try? data.write(to: file, options: .atomic)) != nil
  }
}
