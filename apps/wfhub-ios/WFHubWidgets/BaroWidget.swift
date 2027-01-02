import SwiftUI
import WidgetKit

struct BaroEntry: TimelineEntry {
  let date: Date
  let settings: WidgetSettings
  let trader: TraderState?
}

struct BaroProvider: TimelineProvider {
  func placeholder(in context: Context) -> BaroEntry { BaroEntry(date: Date(), settings: WidgetData.settings, trader: nil) }

  func getSnapshot(in context: Context, completion: @escaping (BaroEntry) -> Void) {
    Task { completion((await load()).entries[0]) }
  }

  func getTimeline(in context: Context, completion: @escaping (Timeline<BaroEntry>) -> Void) {
    Task { completion(await load()) }
  }

  private func load() async -> Timeline<BaroEntry> {
    let settings = WidgetData.settings
    let body = await WidgetData.sections(["voidTrader"], settings: settings)["voidTrader"]
    let now = Date()
    let entry: (Date) -> BaroEntry = { date in
      BaroEntry(date: date, settings: settings, trader: body.flatMap { try? widgetTrader(body: $0, nowUnix: Int64(date.timeIntervalSince1970)) })
    }
    let first = entry(now)
    let end = first.trader?.untilUnix
    let refresh = Date(
      timeIntervalSince1970: TimeInterval(widgetRefreshUnix(ends: end.map { [$0] } ?? [], nowUnix: Int64(now.timeIntervalSince1970))))
    let change = end.map { Date(timeIntervalSince1970: TimeInterval($0)) }.flatMap { $0 < refresh ? entry($0) : nil }
    return Timeline(entries: [first] + (change.map { [$0] } ?? []), policy: .after(refresh))
  }
}

private struct BaroWidgetView: View {
  let entry: BaroEntry

  var body: some View {
    VStack(alignment: .leading, spacing: 4) {
      Text("Baro Ki'Teer").font(.footnote.weight(.bold)).foregroundStyle(entry.settings.accent)
      Spacer(minLength: 0)
      if let trader = entry.trader, let until = trader.untilUnix {
        Text(entry.settings.text(trader.here ? "widgetBaroLeaves" : "widgetBaroArrives")).font(.caption).foregroundStyle(.secondary)
        Remaining(end: Date(timeIntervalSince1970: TimeInterval(until)), now: entry.date)
          .font(.title2.weight(.heavy)).monospacedDigit().lineLimit(2)
        if let location = trader.location {
          Text(location).font(.caption.weight(.semibold)).lineLimit(2)
        }
      } else {
        Text(entry.settings.text("widgetOpenToUpdate")).font(.subheadline).foregroundStyle(.secondary)
      }
    }
    .minimumScaleFactor(0.6)
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    // "6 days, 4 hr" in the language of the app, not the phone's.
    .environment(\.locale, Locale(identifier: entry.settings.language))
    .widgetURL(WidgetLink.baro.url)
    .containerBackground(for: .widget) { WidgetBackground(accent: entry.settings.accent) }
  }
}

struct BaroWidget: Widget {
  var body: some WidgetConfiguration {
    let settings = WidgetData.settings
    return StaticConfiguration(kind: "com.wfhub.cagatayldzz.baro", provider: BaroProvider()) { BaroWidgetView(entry: $0) }
      .configurationDisplayName("Baro Ki'Teer")
      .description(settings.text("widgetBaroDescription"))
      .supportedFamilies([.systemSmall])
  }
}
