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
      LazyVStack(spacing: 10) {
        if stale { Text(t("showingLastKnownData")).font(.footnote).foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .leading) }
        ForEach(routes) { route in
          WFCard {
            VStack(alignment: .leading, spacing: 8) {
              Text(td(route.title)).font(.headline)
              if let cycle = cycles[route.endpoint] {
                HStack {
                  Text(td((cycle["state"] as? String ?? "–").capitalized)).foregroundStyle(.secondary)
                  Spacer()
                  if let expiry = cycle["expiry"] as? String, let date = screenDate(expiry) {
                    if date > .now { Text(date, style: .timer).monospacedDigit() } else { Text(t("expired")) }
                  }
                }
              } else if failed.contains(route.endpoint) {
                Text(t("unableToLoad")).foregroundStyle(.secondary)
              } else if loading {
                ProgressView()
              }
            }
          }
        }
        if !failed.isEmpty { Button(t("retry")) { Task { await load() } } }
      }.padding(16)
    }.navigationTitle(t("cycles")).refreshable { await load() }.task(id: platform) {
      await load()
      while !Task.isCancelled {
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
        await load()
      }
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
