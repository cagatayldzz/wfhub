import Foundation

/// What the widgets read: the player's choices and the sections of the game state. Which address is asked and whether the answer is good
/// is the core's business (`WorldStateRouter`), as in the app.
enum WidgetData {
  /// Before the app ever ran there is no file: the phone's language, PC and the default source.
  static var settings: WidgetSettings {
    WidgetSettings.read()
      ?? WidgetSettings(
        language: resolveLanguage(preferred: Locale.preferredLanguages), platform: "pc", provider: "legacy", accentLight: 0x735409,
        accentDark: 0xE0C773, objectives: "")
  }

  /// The bodies of `endpoints`, by endpoint. A section that does not answer keeps its last one (every widget works out from the dates in
  /// it whether it is still true).
  static func sections(_ endpoints: [String], settings: WidgetSettings) async -> [String: String] {
    let router = WorldStateRouter(preferred: providerFromSetting(value: settings.provider))
    return await withTaskGroup(of: (String, String?).self) { group in
      for endpoint in endpoints {
        group.addTask {
          let file = cacheFile("\(settings.platform)-\(endpoint).json")
          if let body = await fetch(router, platform: settings.platform, endpoint: endpoint) {
            if let file { try? Data(body.utf8).write(to: file, options: .atomic) }
            return (endpoint, body)
          }
          return (endpoint, file.flatMap { try? String(contentsOf: $0, encoding: .utf8) })
        }
      }
      var bodies: [String: String] = [:]
      for await (endpoint, body) in group { bodies[endpoint] = body }
      return bodies
    }
  }

  private static func cacheFile(_ name: String) -> URL? {
    FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first?.appendingPathComponent(name)
  }

  /// A stale answer is used only when no candidate gives a fresh one.
  private static func fetch(_ router: WorldStateRouter, platform: String, endpoint: String) async -> String? {
    var stale: String?
    let now = { Int64(Date().timeIntervalSince1970 * 1000) }
    for candidate in router.plan(platform: platform, endpoint: endpoint, nowMs: now()) {
      guard let url = URL(string: candidate.url) else { continue }
      // A widget has little time to answer: no retries, a short timeout.
      var request = URLRequest(url: url, timeoutInterval: 8)
      request.setValue("application/json", forHTTPHeaderField: "Accept")
      let reply = try? await URLSession.shared.data(for: request)
      let response = reply?.1 as? HTTPURLResponse
      let old = response?.value(forHTTPHeaderField: "x-worldstate-stale") == "1"
      let body = reply.map { String(decoding: $0.0, as: UTF8.self) }
      switch router.judge(provider: candidate.provider, status: response.map { UInt16(clamping: $0.statusCode) }, stale: old, nowMs: now()) {
      case .accept: return body
      case .acceptStale: stale = stale ?? body
      case .fallback: continue
      case .fail: return stale
      }
    }
    return stale
  }
}
