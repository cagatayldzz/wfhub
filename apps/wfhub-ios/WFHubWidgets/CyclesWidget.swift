import SwiftUI
import WidgetKit

struct CycleLine: Identifiable {
  let id: String
  let title: String
  let state: String?
  let end: Date?
}

struct CyclesEntry: TimelineEntry {
  let date: Date
  let settings: WidgetSettings
  let cycles: [CycleLine]
}

/// The first four cycles of the Cycles screen: Cetus, Orb Vallis, Cambion Drift and the Zariman.
struct CyclesProvider: TimelineProvider {
  private static var routes: [Route] { Array(cycleRoutes().prefix(4)) }

  func placeholder(in context: Context) -> CyclesEntry { entry(Date(), WidgetData.settings, [:]) }

  func getSnapshot(in context: Context, completion: @escaping (CyclesEntry) -> Void) {
    Task { completion((await load()).entries[0]) }
  }

  func getTimeline(in context: Context, completion: @escaping (Timeline<CyclesEntry>) -> Void) {
    Task { completion(await load()) }
  }

  private func load() async -> Timeline<CyclesEntry> {
    let settings = WidgetData.settings
    let bodies = await WidgetData.sections(Self.routes.map(\.endpoint), settings: settings)
    let now = Date()
    let first = entry(now, settings, bodies)
    let ends = first.cycles.compactMap(\.end)
    let refresh = Date(
      timeIntervalSince1970: TimeInterval(
        widgetRefreshUnix(ends: ends.map { Int64($0.timeIntervalSince1970) }, nowUnix: Int64(now.timeIntervalSince1970))))
    // One more entry at every end before the refresh, so an ended cycle stops showing its old state.
    let moments = [now] + ends.filter { $0 > now && $0 < refresh }.sorted()
    return Timeline(entries: moments.map { entry($0, settings, bodies) }, policy: .after(refresh))
  }

  private func entry(_ date: Date, _ settings: WidgetSettings, _ bodies: [String: String]) -> CyclesEntry {
    let cycles = Self.routes.map { route in
      let cycle = bodies[route.endpoint].flatMap { try? parseCycle(body: $0) }
      let end = cycle?.expiry.flatMap(expiryUnix).map { Date(timeIntervalSince1970: TimeInterval($0)) }
      let current = end.map { $0 > date } ?? false
      return CycleLine(
        id: route.endpoint, title: settings.data(route.title), state: current ? cycle.map { settings.data($0.state) } : nil,
        end: current ? end : nil)
    }
    return CyclesEntry(date: date, settings: settings, cycles: cycles)
  }
}

private struct CyclesWidgetView: View {
  @Environment(\.widgetFamily) private var family
  let entry: CyclesEntry

  var body: some View {
    content
      .widgetURL(WidgetLink.cycles.url)
      .containerBackground(for: .widget) { WidgetBackground(accent: entry.settings.accent) }
  }

  @ViewBuilder private var content: some View {
    switch family {
    case .systemMedium:
      VStack(spacing: 0) {
        ForEach(entry.cycles) { cycle in
          row(cycle).frame(maxHeight: .infinity)
          if cycle.id != entry.cycles.last?.id { Divider() }
        }
      }
    case .accessoryRectangular:
      if let cycle = entry.cycles.first {
        VStack(alignment: .leading) {
          Text(cycle.title).font(.headline).widgetAccentable()
          Text(cycle.state ?? entry.settings.text("widgetOpenToUpdate"))
          if let end = cycle.end { Remaining(end: end, now: entry.date).monospacedDigit() }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: .infinity, alignment: .leading)
      }
    default:
      if let cycle = entry.cycles.first { single(cycle) }
    }
  }

  private func single(_ cycle: CycleLine) -> some View {
    VStack(alignment: .leading, spacing: 4) {
      Text(cycle.title).font(.footnote.weight(.bold)).foregroundStyle(entry.settings.accent).lineLimit(2)
      Spacer(minLength: 0)
      if let state = cycle.state, let end = cycle.end {
        Text(state).font(.title.weight(.heavy))
        Remaining(end: end, now: entry.date).font(.title3.weight(.semibold)).monospacedDigit().foregroundStyle(.secondary)
      } else {
        Text(entry.settings.text("widgetOpenToUpdate")).font(.subheadline).foregroundStyle(.secondary)
      }
    }
    .minimumScaleFactor(0.6)
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
  }

  private func row(_ cycle: CycleLine) -> some View {
    HStack(spacing: 8) {
      Text(cycle.title).font(.footnote.weight(.semibold)).frame(maxWidth: .infinity, alignment: .leading)
      Text(cycle.state ?? "–").font(.footnote.weight(.bold)).foregroundStyle(entry.settings.accent)
      // A timer takes all the width it is offered.
      Group {
        if let end = cycle.end { Remaining(end: end, now: entry.date) } else { Text("–") }
      }
      .font(.footnote).monospacedDigit().foregroundStyle(.secondary).multilineTextAlignment(.trailing)
      .frame(width: 62, alignment: .trailing)
    }
    .lineLimit(1)
    .minimumScaleFactor(0.7)
  }
}

struct CyclesWidget: Widget {
  var body: some WidgetConfiguration {
    let settings = WidgetData.settings
    return StaticConfiguration(kind: "com.wfhub.cagatayldzz.cycles", provider: CyclesProvider()) { CyclesWidgetView(entry: $0) }
      .configurationDisplayName(settings.text("widgetCyclesName"))
      .description(settings.text("widgetCyclesDescription"))
      .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular])
  }
}
