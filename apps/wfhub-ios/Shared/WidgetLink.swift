import Foundation

/// Where a tap on a widget leads (`wfhub://cycles` and so on). The scheme is not registered with the system: only the widgets hand these
/// addresses to the app.
enum WidgetLink: String, Identifiable {
  case cycles, baro, checklist

  var id: String { rawValue }
  var url: URL { URL(string: "wfhub://\(rawValue)")! }

  init?(url: URL) {
    guard url.scheme == "wfhub", let host = url.host, let link = WidgetLink(rawValue: host) else { return nil }
    self = link
  }
}
