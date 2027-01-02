import SwiftUI

/// An item of the market: the best orders of the players who are online.
struct MarketItemView: View {
  let item: MarketItem
  @AppStorage("marketFavorites") private var favorites = ""
  @AppStorage("platform") private var platform = "pc"
  @State private var rows: MarketRows?
  @State private var type = "sell"
  @State private var variant: String
  @State private var errorKey: String?

  init(item: MarketItem) {
    self.item = item
    _variant = State(initialValue: item.variants.first?.query ?? "")
  }

  var body: some View {
    ScrollView {
      LazyVStack(alignment: .leading, spacing: 10) {
        header
        if !item.variants.isEmpty {
          Picker(item.name, selection: $variant) {
            ForEach(item.variants, id: \.query) { Text($0.label).tag($0.query) }
          }.pickerStyle(.segmented)
        }
        Picker(t("orderType"), selection: $type) {
          Text(t("sell")).tag("sell")
          Text(t("buy")).tag("buy")
        }.pickerStyle(.segmented).padding(.bottom, 8)
        if let rows {
          let orders = type == "sell" ? rows.sell : rows.buy
          if orders.isEmpty { ContentUnavailableView(t("noDataFound"), systemImage: "tray") }
          ForEach(Array(orders.enumerated()), id: \.offset) { _, row in MarketOrderCard(row: row) }
        } else if let errorKey {
          ContentUnavailableView {
            Label(t("unableToLoad"), systemImage: "wifi.slash")
          } description: {
            Text(t(errorKey))
          } actions: {
            Button(t("retry")) { Task { await load() } }
          }
        } else {
          ProgressView().frame(maxWidth: .infinity).padding(.vertical, 40)
        }
        MarketSetCard(slug: item.slug)
      }.padding(16)
    }
    .navigationTitle(item.name).navigationBarTitleDisplayMode(.inline)
    .toolbar {
      let isFavorite = favoriteSlugs(stored: favorites).contains(item.slug)
      Button {
        favorites = toggleFavorite(stored: favorites, slug: item.slug)
      } label: {
        Image(systemName: isFavorite ? "star.fill" : "star")
      }.accessibilityLabel(t(isFavorite ? "removeFavorite" : "addFavorite"))
    }
    .refreshable { await load() }
    .task(id: variant + platform) {
      rows = nil
      while !Task.isCancelled {
        await load()
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
      }
    }
    .seasonalBackground()
  }

  private var header: some View {
    HStack(spacing: 14) {
      ThumbnailImage(url: item.icon.flatMap { URL(string: $0) }, maxPixelSize: 256)
        .padding(8)
        .frame(width: 88, height: 88).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 10))
      VStack(alignment: .leading, spacing: 10) {
        Text(item.name).font(.system(size: 20, weight: .heavy))
        if let url = URL(string: item.link) {
          Link(destination: url) { Label(t("openOnMarket"), systemImage: "safari") }.font(.subheadline)
        }
        if let codex = item.codex {
          NavigationLink {
            ItemScreen(category: codex.category, slug: codex.slug, title: item.name)
          } label: {
            Label(t("codex"), systemImage: "book")
          }.font(.subheadline)
        }
      }
    }.padding(.bottom, 8)
  }

  private func load() async {
    let wanted = variant
    do {
      let body = try await Market.fetch(marketTopUrl(slug: item.slug, query: wanted), platform: platform)
      guard !Task.isCancelled, wanted == variant else { return }
      rows = try Market.book.topRows(slug: item.slug, topBody: body)
      errorKey = nil
    } catch {
      guard !Task.isCancelled, let key = API.messageKey(for: error) else { return }
      errorKey = key
    }
  }
}
