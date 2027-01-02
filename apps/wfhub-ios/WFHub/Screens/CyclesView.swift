import SwiftUI

struct CyclesView: View {
  private let routes = cycleRoutes()
  @AppStorage("platform") private var platform = "pc"
  @State private var cycles: [String: [String: Any]] = [:]
  @State private var failed: Set<String> = []
  @State private var stale = false
  @State private var loading = true

  var body: some View {
    ScrollView {
      LazyVStack(spacing: 12) {
        if stale {
          Label(t("showingLastKnownData"), systemImage: "clock.arrow.circlepath")
            .font(.footnote).foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .leading)
        }
        HomeRows {
          ForEach(Array(routes.enumerated()), id: \.element.id) { index, route in
            if index > 0 { HomeDivider() }
            row(route)
          }
        }
        if !failed.isEmpty {
          Button { Task { await load() } } label: { Label(t("retry"), systemImage: "arrow.clockwise") }
            .buttonStyle(.bordered)
        }
      }.padding(16)
    }.navigationTitle(t("cycles")).refreshable { await load() }.task(id: platform) {
      await load()
      while !Task.isCancelled {
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
        await load()
      }
    }
  }
  /// A world as a row of the Home screen: its name, the state of its sky and the time left.
  private func row(_ route: Route) -> some View {
    let cycle = cycles[route.endpoint]
    let state = (cycle?["state"] as? String)?.lowercased()
    let detail =
      state.map { td($0.capitalized) } ?? (failed.contains(route.endpoint) ? t("unableToLoad") : loading ? "…" : "–")
    return HomeRow(title: td(route.title), detail: detail) {
      Image(systemName: CycleLook.of(state ?? "").icon)
    } trailing: {
      HomeTimer(expiry: cycle?["expiry"] as? String)
    }
  }

  @MainActor private func load() async {
    let selected = platform
    var results: [String: [String: Any]] = [:]
    var errors: Set<String> = []
    var anyStale = false
    for route in routes {
      guard !Task.isCancelled else { return }
      if let answer = try? await WorldState.get(platform: selected, endpoint: route.endpoint),
        let value = try? JSONSerialization.jsonObject(with: Data(answer.text.utf8)) as? [String: Any]
      {
        results[route.endpoint] = value
        anyStale = anyStale || answer.stale
      } else {
        errors.insert(route.endpoint)
      }
    }
    guard !Task.isCancelled, platform == selected else { return }
    cycles.merge(results) { _, new in new }
    failed = errors
    stale = anyStale
    loading = false
  }
}

/// The symbol of a cycle's state.
struct CycleLook {
  let icon: String

  /// `state` is the API's word, in lower case.
  static func of(_ state: String) -> CycleLook {
    switch state {
    case "day": return CycleLook(icon: "sun.max.fill")
    case "night": return CycleLook(icon: "moon.stars.fill")
    case "warm": return CycleLook(icon: "thermometer.sun.fill")
    case "cold": return CycleLook(icon: "snowflake")
    case "fass": return CycleLook(icon: "flame.fill")
    case "vome": return CycleLook(icon: "drop.fill")
    case "corpus": return CycleLook(icon: "cpu")
    case "grineer": return CycleLook(icon: "shield.lefthalf.filled")
    case "joy": return CycleLook(icon: "face.smiling")
    case "anger": return CycleLook(icon: "bolt.fill")
    case "envy": return CycleLook(icon: "eye.fill")
    case "sorrow": return CycleLook(icon: "cloud.rain.fill")
    case "fear": return CycleLook(icon: "exclamationmark.triangle.fill")
    default: return CycleLook(icon: "circle.dashed")
    }
  }
}
