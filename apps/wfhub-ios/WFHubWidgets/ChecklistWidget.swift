import SwiftUI
import WidgetKit

struct ChecklistEntry: TimelineEntry {
  let date: Date
  let settings: WidgetSettings
  let list: ObjectiveList
}

/// The checklist needs no network: the core says what is ticked at any moment, so there is one entry now and one at every coming reset.
struct ChecklistProvider: TimelineProvider {
  func placeholder(in context: Context) -> ChecklistEntry { entry(Date(), WidgetData.settings) }

  func getSnapshot(in context: Context, completion: @escaping (ChecklistEntry) -> Void) {
    completion(entry(Date(), WidgetData.settings))
  }

  func getTimeline(in context: Context, completion: @escaping (Timeline<ChecklistEntry>) -> Void) {
    let settings = WidgetData.settings
    let first = entry(Date(), settings)
    let resets = Set(first.list.items.compactMap { expiryUnix(expiry: $0.resetsAt) }).sorted()
    let later = resets.map { entry(Date(timeIntervalSince1970: TimeInterval($0)), settings) }
    completion(Timeline(entries: [first] + later, policy: .atEnd))
  }

  private func entry(_ date: Date, _ settings: WidgetSettings) -> ChecklistEntry {
    ChecklistEntry(
      date: date, settings: settings,
      list: objectiveList(stored: settings.objectives, language: settings.language, nowUnix: Int64(date.timeIntervalSince1970)))
  }
}

private struct ChecklistWidgetView: View {
  @Environment(\.widgetFamily) private var family
  let entry: ChecklistEntry

  var body: some View {
    HStack(alignment: .top, spacing: 14) {
      progress
      if family == .systemMedium {
        Divider()
        pending
      }
    }
    .widgetURL(WidgetLink.checklist.url)
    .containerBackground(for: .widget) { WidgetBackground(accent: entry.settings.accent) }
  }

  private var progress: some View {
    let list = entry.list
    return VStack(spacing: 8) {
      Text(entry.settings.text("dailyChecklist")).font(.footnote.weight(.bold)).lineLimit(2).multilineTextAlignment(.center)
      Gauge(value: Double(list.done), in: 0...Double(max(list.total, 1))) {
        EmptyView()
      } currentValueLabel: {
        Text("\(list.done)/\(list.total)").monospacedDigit()
      }
      .gaugeStyle(.accessoryCircularCapacity)
      .tint(entry.settings.accent)
      .scaleEffect(1.15)
      .frame(maxHeight: .infinity)
    }
    .minimumScaleFactor(0.7)
    .frame(maxWidth: family == .systemMedium ? 104 : .infinity, maxHeight: .infinity)
  }

  private var pending: some View {
    let open = entry.list.items.filter { !$0.hidden && !$0.done }
    return VStack(alignment: .leading, spacing: 7) {
      if open.isEmpty {
        Label(entry.settings.text("widgetAllDone"), systemImage: "checkmark.seal.fill")
          .font(.subheadline.weight(.bold)).foregroundStyle(entry.settings.accent)
      }
      ForEach(open.prefix(4), id: \.id) { item in
        Label(item.title, systemImage: "circle").font(.footnote).lineLimit(1)
      }
      if open.count > 4 {
        Text("+\(open.count - 4)").font(.caption2.weight(.bold)).foregroundStyle(.secondary)
      }
    }
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
  }
}

struct ChecklistWidget: Widget {
  var body: some WidgetConfiguration {
    let settings = WidgetData.settings
    return StaticConfiguration(kind: "com.wfhub.cagatayldzz.checklist", provider: ChecklistProvider()) { ChecklistWidgetView(entry: $0) }
      .configurationDisplayName(settings.text("dailyChecklist"))
      .description(settings.text("widgetChecklistDescription"))
      .supportedFamilies([.systemSmall, .systemMedium])
  }
}
