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

/// Rows of the market in one rounded card, as the groups of the settings.
struct MarketGroup<Content: View>: View {
  @ViewBuilder let content: Content

  var body: some View {
    LazyVStack(spacing: 0) { content }
      .background(Color(uiColor: .secondarySystemBackground))
      .clipShape(RoundedRectangle(cornerRadius: 12))
  }
}

struct MarketDivider: View {
  var body: some View { Divider().padding(.leading, 12) }
}

struct MarketIcon: View {
  let url: String?
  var size: CGFloat = 48

  var body: some View {
    ThumbnailImage(url: url.flatMap { URL(string: $0) }, maxPixelSize: 256)
      .padding(size / 12)
      .frame(width: size, height: size).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 8))
  }
}

/// A price in platinum, a dash while there is none.
struct PlatinumLabel: View {
  let value: Int64?
  let size: CGFloat

  var body: some View {
    HStack(spacing: 4) {
      Image(systemName: "diamond.fill").font(.system(size: size * 0.6))
      Text(value.map(String.init) ?? "–").font(.system(size: size, weight: .black)).monospacedDigit()
    }
    .foregroundStyle(WFStyle.accent)
    .fixedSize()
    .accessibilityElement(children: .ignore)
    .accessibilityLabel("\(value.map(String.init) ?? "–") \(t("platinum"))")
  }
}

/// An item with its best prices, opening its market page. A row of a `MarketGroup`.
struct MarketPriceRow: View {
  let item: MarketItem
  var quantity: Int64 = 1
  let prices: BestPrices?

  var body: some View {
    NavigationLink {
      MarketItemView(item: item)
    } label: {
      HStack(spacing: 12) {
        MarketIcon(url: item.icon)
        VStack(alignment: .leading, spacing: 3) {
          Text(quantity > 1 ? "\(quantity)× \(item.name)" : item.name)
            .font(.system(size: 15, weight: .semibold)).foregroundStyle(.primary).multilineTextAlignment(.leading)
          Text([item.variants.first?.label, "\(t("buy")) \(platinumText(prices?.buy))"].compactMap { $0 }.joined(separator: " · "))
            .font(.caption).foregroundStyle(.secondary)
        }
        Spacer(minLength: 4)
        VStack(alignment: .trailing, spacing: 2) {
          PlatinumLabel(value: prices?.sell, size: 17)
          Text(t("sell")).font(.caption2).foregroundStyle(.secondary)
        }
        Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.secondary)
      }
      .padding(10).contentShape(Rectangle())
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
        MarketGroup { MarketPriceRow(item: item, prices: prices) }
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
        HomeSectionHeader(title: t("setOrParts"))
        MarketGroup {
          MarketPriceRow(item: set.set, prices: prices[set.set.slug])
          ForEach(set.parts, id: \.item.slug) { part in
            MarketDivider()
            MarketPriceRow(item: part.item, quantity: part.quantity, prices: prices[part.item.slug])
          }
          HStack {
            Text(t("partsTotal")).font(.headline)
            Spacer()
            PlatinumLabel(value: partsTotal(parts: set.parts, prices: prices), size: 20)
          }
          .padding(14).background(WFStyle.accent.opacity(0.12))
        }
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

/// The favorite items side by side on top of the market, refreshed every minute.
struct MarketFavorites: View {
  @AppStorage("platform") private var platform = "pc"
  @AppStorage("marketFavorites") private var stored = ""
  @State private var prices: [String: BestPrices] = [:]

  var body: some View {
    let items = favoriteSlugs(stored: stored).compactMap { Market.book.item(slug: $0) }
    VStack(alignment: .leading, spacing: 10) {
      if !items.isEmpty {
        HomeSectionHeader(title: t("favorites"))
        ScrollView(.horizontal, showsIndicators: false) {
          HStack(alignment: .top, spacing: 10) {
            ForEach(items, id: \.slug) { item in
              NavigationLink {
                MarketItemView(item: item)
              } label: {
                tile(item, prices[item.slug])
              }.buttonStyle(.plain)
            }
          }.padding(.horizontal, 16)
        }
        // The strip runs to the edges of the screen.
        .padding(.horizontal, -16)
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

  private func tile(_ item: MarketItem, _ price: BestPrices?) -> some View {
    VStack(alignment: .leading, spacing: 6) {
      ThumbnailImage(url: item.icon.flatMap { URL(string: $0) }, maxPixelSize: 256)
        .frame(height: 64).frame(maxWidth: .infinity)
        .padding(8).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 8))
      // Two lines are kept, so that the tiles are equally tall.
      Text(item.name).font(.caption.weight(.bold)).foregroundStyle(.primary).lineLimit(2, reservesSpace: true)
        .multilineTextAlignment(.leading)
      PlatinumLabel(value: price?.sell, size: 20)
      Text("\(t("buy")) \(platinumText(price?.buy))").font(.caption2).foregroundStyle(.secondary)
    }
    .padding(10)
    .frame(width: 144, alignment: .leading)
    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}
