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
        ForEach(routes) { route in
          CycleCard(
            title: td(route.title), cycle: cycles[route.endpoint],
            failed: failed.contains(route.endpoint), loading: loading)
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

/// The picture of a cycle's state: a symbol and the two colours of its sky.
struct CycleLook {
  let icon: String
  let top: UInt32
  let bottom: UInt32

  /// `state` is the API's word, in lower case.
  static func of(_ state: String) -> CycleLook {
    switch state {
    case "day": return CycleLook(icon: "sun.max.fill", top: 0x99590F, bottom: 0xC9922B)
    case "night": return CycleLook(icon: "moon.stars.fill", top: 0x0F1636, bottom: 0x34306B)
    case "warm": return CycleLook(icon: "thermometer.sun.fill", top: 0x9A3D22, bottom: 0xC77B2B)
    case "cold": return CycleLook(icon: "snowflake", top: 0x143A5C, bottom: 0x3C7FA6)
    case "fass": return CycleLook(icon: "flame.fill", top: 0x6E2310, bottom: 0xB4561C)
    case "vome": return CycleLook(icon: "drop.fill", top: 0x0D3F4F, bottom: 0x1F7C80)
    case "corpus": return CycleLook(icon: "cpu", top: 0x0B3F55, bottom: 0x16809A)
    case "grineer": return CycleLook(icon: "shield.lefthalf.filled", top: 0x4F2A12, bottom: 0x8F5520)
    case "joy": return CycleLook(icon: "face.smiling", top: 0x80600F, bottom: 0xB8892A)
    case "anger": return CycleLook(icon: "bolt.fill", top: 0x5E1218, bottom: 0xA62A2A)
    case "envy": return CycleLook(icon: "eye.fill", top: 0x1C4423, bottom: 0x4C7F34)
    case "sorrow": return CycleLook(icon: "cloud.rain.fill", top: 0x1C2742, bottom: 0x44577F)
    case "fear": return CycleLook(icon: "exclamationmark.triangle.fill", top: 0x2A1440, bottom: 0x5D3585)
    default: return CycleLook(icon: "circle.dashed", top: 0x232529, bottom: 0x3A4048)
    }
  }
}

private struct CycleCard: View {
  let title: String
  let cycle: [String: Any]?
  let failed: Bool
  let loading: Bool

  private var state: String? { (cycle?["state"] as? String)?.lowercased() }
  private var expiry: Date? { (cycle?["expiry"] as? String).flatMap(screenDate) }
  /// When the current state began; only used when it leads to a sensible span.
  private var activation: Date? { (cycle?["activation"] as? String).flatMap(screenDate) }

  var body: some View {
    let look = CycleLook.of(state ?? "")
    // Redraws every second, so the countdown, the bar and "expired" stay in step.
    TimelineView(.periodic(from: .now, by: 1)) { context in
      content(look, now: context.date)
    }
    .padding(16)
    .frame(maxWidth: .infinity, alignment: .leading)
    .background(alignment: .topTrailing) {
      // A large, faint copy of the symbol as the card's artwork.
      Image(systemName: look.icon).font(.system(size: 110)).foregroundStyle(.white.opacity(0.09))
        .offset(x: 18, y: -18).accessibilityHidden(true)
    }
    .background(
      LinearGradient(colors: [Color(hex: look.top), Color(hex: look.bottom)], startPoint: .topLeading, endPoint: .bottomTrailing)
    )
    .clipShape(RoundedRectangle(cornerRadius: 16))
    .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
    .foregroundStyle(.white)
    .environment(\.colorScheme, .dark)
    .accessibilityElement(children: .combine)
  }

  @ViewBuilder private func content(_ look: CycleLook, now: Date) -> some View {
    let remaining = expiry.map { $0.timeIntervalSince(now) }
    VStack(alignment: .leading, spacing: 14) {
      HStack(spacing: 12) {
        Image(systemName: look.icon).font(.title3)
          .frame(width: 42, height: 42).background(.white.opacity(0.16), in: Circle())
          .accessibilityHidden(true)
        VStack(alignment: .leading, spacing: 2) {
          Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(.white.opacity(0.8))
          if let state {
            Text(td(state.capitalized)).font(.title2.bold())
          } else if failed {
            Text(t("unableToLoad")).font(.subheadline)
          } else if loading {
            ProgressView()
          } else {
            Text("–").font(.title2.bold())
          }
        }
        Spacer(minLength: 8)
        if let remaining {
          if remaining > 0 {
            Text(clock(remaining)).font(.system(.title2, design: .rounded).weight(.semibold)).monospacedDigit()
          } else {
            Text(t("expired")).font(.subheadline.weight(.semibold))
          }
        }
      }
      if let expiry, let activation, expiry > activation {
        let passed = min(max(now.timeIntervalSince(activation) / expiry.timeIntervalSince(activation), 0), 1)
        ProgressView(value: passed).tint(.white).accessibilityHidden(true)
      }
    }
    .lineLimit(1)
    .minimumScaleFactor(0.7)
  }

  /// "1:19:04" from an hour on, "19:04" below it.
  private func clock(_ seconds: TimeInterval) -> String {
    let total = Int(seconds.rounded(.up))
    let (hours, minutes, rest) = (total / 3600, total / 60 % 60, total % 60)
    return hours > 0 ? String(format: "%d:%02d:%02d", hours, minutes, rest) : String(format: "%d:%02d", minutes, rest)
  }
}
