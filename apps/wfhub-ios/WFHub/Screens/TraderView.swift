import SwiftUI

/// Baro Ki'Teer: the state of the visit, then, while in a relay, the goods by category. Drawn inside the scroll view of `DataScreen`.
struct TraderView: View {
  let value: [String: Any]
  @State private var query = ""
  @State private var category = ""

  private var page: TraderPage? {
    guard let data = try? JSONSerialization.data(withJSONObject: value), let body = String(data: data, encoding: .utf8) else { return nil }
    return try? parseTrader(body: body, nowUnix: Int64(Date().timeIntervalSince1970))
  }

  var body: some View {
    if let page {
      content(page).modifier(TraderSearch(enabled: !page.items.isEmpty, text: $query))
    } else {
      ContentUnavailableView("noDataFound", systemImage: "tray")
    }
  }

  private func content(_ page: TraderPage) -> some View {
    // A category that is gone after a refresh does not leave the list empty.
    let selected = page.categories.contains(category) ? category : ""
    let goods = filterTraderItems(items: page.items, query: query, category: selected)
    return LazyVStack(alignment: .leading, spacing: 10) {
      header(page)
      if page.phase == .coming { note("baroInventoryLater") }
      if page.phase == .here, page.items.isEmpty { note("baroInventoryEmpty") }
      if !page.items.isEmpty {
        if page.categories.count > 1 { chips(page, selected: selected) }
        if goods.isEmpty { note("noDataFound") }
        ForEach(page.categories, id: \.self) { key in
          let group = goods.filter { $0.category == key }
          if !group.isEmpty {
            // A stack of its own per group: the row offsets start at zero in each one.
            VStack(alignment: .leading, spacing: 10) {
              if page.categories.count > 1 { Text(t(key)).font(.headline).padding(.top, 8) }
              ForEach(Array(group.enumerated()), id: \.offset) { _, item in row(item) }
            }
          }
        }
      }
    }.padding(12)
  }

  private func note(_ key: String) -> some View {
    Text(t(key)).font(.subheadline).foregroundStyle(.secondary).padding(.horizontal, 4)
  }

  /// The picture with the state, the countdown to its next change, the relay and the dates of the visit.
  private func header(_ page: TraderPage) -> some View {
    let here = page.phase == .here
    let next = here ? page.leaves : (page.phase == .coming ? page.arrives : nil)
    return VStack(alignment: .leading, spacing: 6) {
      Text(t(phaseKey(page.phase)).uppercased()).font(.caption.weight(.black)).foregroundStyle(WFStyle.gold)
      if let next {
        Text(t(here ? "widgetBaroLeaves" : "widgetBaroArrives")).font(.caption).foregroundStyle(.white.opacity(0.7))
        TimelineView(.periodic(from: .now, by: 30)) { context in
          Text(countdown(expiry: next, nowUnix: Int64(context.date.timeIntervalSince1970)) ?? "")
            .font(.system(size: 34, weight: .heavy).monospacedDigit())
        }.padding(.bottom, 4)
      }
      if page.phase == .coming || here {
        if let location = page.location { Text(location).font(.title3.weight(.semibold)) }
        dateRow("baroArrival", page.arrives)
        dateRow("baroDeparture", page.leaves)
      }
    }
    .foregroundStyle(.white)
    .frame(maxWidth: .infinity, alignment: .leading)
    .padding(18)
    .background {
      ZStack {
        ThumbnailImage(url: URL(string: publicUrl(path: "sections/baro-ki-teer.png")), contentMode: .fill)
        Color.black.opacity(0.6)
      }
    }
    .clipShape(RoundedRectangle(cornerRadius: 12))
  }

  private func phaseKey(_ phase: TraderPhase) -> String {
    switch phase {
    case .coming: return "baroComing"
    case .here: return "baroHere"
    case .gone: return "baroGone"
    case .unknown: return "baroUnknown"
    }
  }

  @ViewBuilder private func dateRow(_ key: String, _ text: String?) -> some View {
    if let text, let date = screenDate(text) {
      HStack {
        Text(t(key)).foregroundStyle(.white.opacity(0.7))
        Spacer()
        Text(date, format: .dateTime.day().month().hour().minute()).fontWeight(.medium)
      }.font(.footnote)
    }
  }

  private func chips(_ page: TraderPage, selected: String) -> some View {
    ScrollView(.horizontal, showsIndicators: false) {
      HStack(spacing: 8) {
        chip("\(td("All")) \(page.items.count)", on: selected.isEmpty) { category = "" }
        ForEach(page.categories, id: \.self) { key in
          chip("\(t(key)) \(page.items.filter { $0.category == key }.count)", on: selected == key) { category = key }
        }
      }
    }
  }

  private func chip(_ label: String, on: Bool, action: @escaping () -> Void) -> some View {
    Button(action: action) {
      Text(label)
        .font(.subheadline.weight(.semibold))
        .padding(.horizontal, 14).padding(.vertical, 8)
        .background(on ? WFStyle.accent : Color(uiColor: .secondarySystemBackground), in: Capsule())
        .foregroundStyle(on ? Color(uiColor: .systemBackground) : Color.primary)
    }.buttonStyle(.plain)
  }

  private func row(_ item: TraderItem) -> some View {
    WFCard {
      VStack(alignment: .leading, spacing: 6) {
        Text(item.name).font(.subheadline.weight(.semibold))
        HStack(spacing: 14) {
          Text("\(item.ducats) ◈").font(.footnote.bold()).foregroundStyle(WFStyle.accent)
          if item.credits > 0 {
            HStack(spacing: 4) {
              ThumbnailImage(url: URL(string: publicUrl(path: "icons/credits.png")), maxPixelSize: 96).frame(width: 14, height: 14)
              Text(item.credits, format: .number).font(.footnote).foregroundStyle(.secondary)
            }
          }
        }
      }
    }
  }
}

private struct TraderSearch: ViewModifier {
  let enabled: Bool
  @Binding var text: String
  func body(content: Content) -> some View {
    if enabled { content.searchable(text: $text) } else { content }
  }
}
