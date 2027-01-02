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
        HStack(spacing: 10) {
          priceTile("sell", rows.map { WFHub.bestPrices(rows: $0) }?.sell)
          priceTile("buy", rows.map { WFHub.bestPrices(rows: $0) }?.buy)
        }.padding(.bottom, 4)
        if let rows {
          let orders = type == "sell" ? rows.sell : rows.buy
          if orders.isEmpty {
            ContentUnavailableView(t("noDataFound"), systemImage: "tray")
          } else {
            MarketGroup {
              ForEach(Array(orders.enumerated()), id: \.offset) { index, row in
                if index > 0 { MarketDivider() }
                MarketOrderRow(row: row)
              }
            }
          }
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

  /// The item as the large card of the Codex, with the ways out of the market under it.
  private var header: some View {
    VStack(spacing: 10) {
      HStack(spacing: 12) {
        Text(item.name).textCase(.uppercase).font(.system(size: 22, weight: .black)).foregroundStyle(WFStyle.gold)
          .frame(maxWidth: .infinity, alignment: .leading)
        ThumbnailImage(url: item.icon.flatMap { URL(string: $0) }, maxPixelSize: 512, showsPlaceholder: false)
          .frame(width: 112, height: 112)
      }
      .padding(16)
      .background(WFStyle.artwork)
      .clipShape(RoundedRectangle(cornerRadius: 12))
      .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(WFStyle.gold.opacity(0.35)))
      HStack(spacing: 10) {
        if let url = URL(string: item.link) {
          Link(destination: url) { action("warframe.market", icon: "safari") }
            .accessibilityLabel(t("openOnMarket"))
        }
        if let codex = item.codex {
          NavigationLink {
            ItemScreen(category: codex.category, slug: codex.slug, title: item.name)
          } label: {
            action(t("codex"), icon: "book")
          }
        }
      }.buttonStyle(.plain)
    }
  }

  private func action(_ title: String, icon: String) -> some View {
    Label(title, systemImage: icon).font(.subheadline.weight(.semibold)).foregroundStyle(WFStyle.accent)
      .lineLimit(1).minimumScaleFactor(0.7)
      .padding(.horizontal, 12).frame(maxWidth: .infinity, minHeight: 44)
      .background(Color(uiColor: .secondarySystemBackground), in: Capsule())
      .contentShape(Capsule())
  }

  /// The best price of one side; the chosen one decides which orders are listed.
  private func priceTile(_ side: String, _ price: Int64?) -> some View {
    let chosen = type == side
    return Button {
      type = side
    } label: {
      VStack(alignment: .leading, spacing: 4) {
        Text(t(side)).font(.subheadline.weight(.semibold)).foregroundStyle(chosen ? Color.primary : Color.secondary)
        PlatinumLabel(value: price, size: 26)
      }
      .padding(14)
      .frame(maxWidth: .infinity, alignment: .leading)
      .background(chosen ? WFStyle.accent.opacity(0.14) : Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
      .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(chosen ? WFStyle.accent.opacity(0.6) : .clear))
      .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(chosen ? .isSelected : [])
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
