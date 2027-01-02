import SwiftUI

/// What the market screens share: one catalogue, and one pace for the requests.
@MainActor
enum Market {
  static let book = MarketBook()
  private static var next = Date.distantPast

  /// The market allows three requests a second, so each one waits for its turn.
  static func fetch(_ address: String, platform: String) async throws -> String {
    guard let url = URL(string: address) else { throw URLError(.badURL) }
    let turn = max(next, Date())
    next = turn.addingTimeInterval(0.35)
    try await Task.sleep(nanoseconds: UInt64(max(0, turn.timeIntervalSinceNow) * 1_000_000_000))
    return try await API.fetchText(url, headers: marketHeaders(platform: platform))
  }

  static func loadCatalogue(platform: String) async throws {
    let now = Int64(Date().timeIntervalSince1970)
    guard book.needsCatalogue(nowUnix: now) else { return }
    try book.setCatalogue(body: await fetch(marketItemsUrl(), platform: platform), nowUnix: now)
  }

  static func bestPrices(of item: MarketItem, platform: String) async throws -> BestPrices {
    let body = try await fetch(marketTopUrl(slug: item.slug, query: item.variants.first?.query ?? ""), platform: platform)
    return WFHub.bestPrices(rows: try book.topRows(slug: item.slug, topBody: body))
  }
}

func platinumText(_ value: Int64?) -> String { value.map { "\($0)p" } ?? "–" }

/// An item with its best prices, opening its market page.
struct MarketPriceRow: View {
  let item: MarketItem
  var quantity: Int64 = 1
  let prices: BestPrices?

  var body: some View {
    NavigationLink {
      MarketItemView(item: item)
    } label: {
      HStack(spacing: 12) {
        ThumbnailImage(url: item.icon.flatMap { URL(string: $0) }, maxPixelSize: 128)
          .padding(4)
          .frame(width: 48, height: 48).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 8))
        VStack(alignment: .leading, spacing: 4) {
          Text(quantity > 1 ? "\(quantity)× \(item.name)" : item.name)
            .font(.system(size: 15, weight: .semibold)).foregroundStyle(.primary).multilineTextAlignment(.leading)
          Text(
            [item.variants.first?.label, "\(t("sell")) \(platinumText(prices?.sell))", "\(t("buy")) \(platinumText(prices?.buy))"]
              .compactMap { $0 }.joined(separator: " · ")
          ).font(.caption).foregroundStyle(.secondary)
        }
        Spacer(minLength: 0)
        Image(systemName: "chevron.right").font(.caption).foregroundStyle(.secondary)
      }
      .padding(10)
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 12))
    }.buttonStyle(.plain)
  }
}

/// The market prices of a Codex entry; nothing for an entry the market does not trade.
struct CodexPriceCard: View {
  let category: String
  let slug: String
  @AppStorage("platform") private var platform = "pc"
  @State private var item: MarketItem?
  @State private var prices: BestPrices?

  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      if let item {
        Text(t("marketPrices")).font(.headline)
        MarketPriceRow(item: item, prices: prices)
      }
    }
    .task(id: platform) {
      // A price that does not load stays a dash; the entry itself is not affected.
      do {
        try await Market.loadCatalogue(platform: platform)
        item = Market.book.itemForCodex(category: category, slug: slug)
        if let item { prices = try await Market.bestPrices(of: item, platform: platform) }
      } catch {}
    }
  }
}

/// On the page of a set or of one of its parts: the price of the set against the price of the parts.
struct MarketSetCard: View {
  let slug: String
  @AppStorage("platform") private var platform = "pc"
  @State private var set: MarketSet?
  @State private var prices: [String: BestPrices] = [:]

  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      if let set {
        Text(t("setOrParts")).font(.headline).padding(.top, 12)
        MarketPriceRow(item: set.set, prices: prices[set.set.slug])
        ForEach(set.parts, id: \.item.slug) { part in
          MarketPriceRow(item: part.item, quantity: part.quantity, prices: prices[part.item.slug])
        }
        HStack {
          Text(t("partsTotal"))
          Spacer()
          Text(platinumText(partsTotal(parts: set.parts, prices: prices))).monospacedDigit()
        }.font(.system(size: 16, weight: .bold)).foregroundStyle(WFStyle.accent).padding(.horizontal, 10)
      }
    }
    .task(id: platform) {
      prices = [:]
      do {
        set = try Market.book.setOf(body: await Market.fetch(marketSetUrl(slug: slug), platform: platform))
        guard let set else { return }
        for item in [set.set] + set.parts.map(\.item) {
          prices[item.slug] = try await Market.bestPrices(of: item, platform: platform)
        }
      } catch {}
    }
  }
}

/// The favorite items on top of the market, refreshed every minute.
struct MarketFavorites: View {
  @AppStorage("platform") private var platform = "pc"
  @AppStorage("marketFavorites") private var stored = ""
  @State private var prices: [String: BestPrices] = [:]

  var body: some View {
    let items = favoriteSlugs(stored: stored).compactMap { Market.book.item(slug: $0) }
    VStack(alignment: .leading, spacing: 8) {
      if !items.isEmpty {
        Text(t("favorites")).font(.headline)
        ForEach(items, id: \.slug) { MarketPriceRow(item: $0, prices: prices[$0.slug]) }
      }
    }
    .task(id: stored + platform) {
      while !Task.isCancelled {
        do {
          try await Market.loadCatalogue(platform: platform)
          for item in favoriteSlugs(stored: stored).compactMap({ Market.book.item(slug: $0) }) {
            prices[item.slug] = try await Market.bestPrices(of: item, platform: platform)
          }
        } catch {}
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
      }
    }
    .onChange(of: platform) { prices = [:] }
  }
}
