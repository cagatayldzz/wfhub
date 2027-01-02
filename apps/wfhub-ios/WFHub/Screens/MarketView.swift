import SwiftUI

/// The market tab: the player market (search, favorites, latest orders) and, apart from it, WFHub's own store. Android: `MarketScreen`.
struct MarketView: View {
  @AppStorage("platform") private var platform = "pc"
  @State private var section = "trade"
  @State private var query = ""
  @State private var rows = MarketRows(sell: [], buy: [])
  @State private var type = "sell"
  @State private var errorKey: String?
  @State private var loading = true
  @State private var isRefreshing = false

  var body: some View {
    ScrollView {
      LazyVStack(alignment: .leading, spacing: 10) {
        Picker(t("market"), selection: $section) {
          Text(t("trade")).tag("trade")
          Text(t("store")).tag("store")
        }.pickerStyle(.segmented)
        if section == "store" {
          StoreContent()
          iconsLink
        } else {
          trade
        }
      }.padding(.horizontal, 16).padding(.top, 8).padding(.bottom, 24)
    }
    .navigationTitle(t("market"))
    .scrollDismissesKeyboard(.immediately)
    .refreshable { await load() }
    .task(id: platform) {
      await load()
      while !Task.isCancelled {
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
        await load()
      }
    }
  }

  @ViewBuilder private var trade: some View {
    searchField
    if !query.trimmingCharacters(in: .whitespaces).isEmpty {
      results
    } else {
      if !loading { MarketFavorites() }
      HomeSectionHeader(title: t("recentOrders"))
      Picker(t("orderType"), selection: $type) {
        Text(t("sell")).tag("sell")
        Text(t("buy")).tag("buy")
      }.pickerStyle(.segmented)
      orders
    }
  }

  /// What the gold is spent on.
  private var iconsLink: some View {
    NavigationLink {
      AppIconView()
    } label: {
      HStack(spacing: 12) {
        Image("IconPreview-Void").resizable().frame(width: 40, height: 40)
          .clipShape(RoundedRectangle(cornerRadius: 9, style: .continuous))
          .accessibilityHidden(true)
        Text(t("appIconTitle")).font(.body.weight(.semibold)).foregroundStyle(.primary)
        Spacer(minLength: 8)
        Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.secondary)
      }
      .padding(12)
      .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
      .contentShape(Rectangle())
    }.buttonStyle(.plain)
  }

  private var searchField: some View {
    HStack(spacing: 10) {
      Image(systemName: "magnifyingglass").foregroundStyle(WFStyle.accent)
      TextField(t("search"), text: $query).autocorrectionDisabled().textInputAutocapitalization(.never).submitLabel(.search)
      if !query.isEmpty {
        Button {
          query = ""
        } label: {
          Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
        }
      }
    }
    .padding(.horizontal, 14).frame(minHeight: 44)
    .background(Color(uiColor: .secondarySystemBackground), in: Capsule())
  }

  @ViewBuilder private var orders: some View {
    let list = type == "sell" ? rows.sell : rows.buy
    if loading {
      ProgressView().frame(maxWidth: .infinity).padding(.vertical, 40)
    } else if let errorKey {
      ContentUnavailableView {
        Label(t("unableToLoad"), systemImage: "wifi.slash")
      } description: {
        Text(t(errorKey))
      } actions: {
        Button(t("retry")) { Task { await load() } }
      }
    } else if list.isEmpty {
      ContentUnavailableView(t("noDataFound"), systemImage: "tray")
    } else {
      ForEach(Array(list.enumerated()), id: \.offset) { _, row in
        MarketOrderCard(row: row)
      }
    }
  }

  @ViewBuilder private var results: some View {
    let items = Market.book.search(query: query)
    if loading {
      ProgressView().frame(maxWidth: .infinity).padding(.vertical, 40)
    } else if items.isEmpty {
      ContentUnavailableView(t("noDataFound"), systemImage: "magnifyingglass")
    } else {
      MarketGroup {
        ForEach(Array(items.enumerated()), id: \.element.slug) { index, item in
          if index > 0 { MarketDivider() }
          NavigationLink {
            MarketItemView(item: item)
          } label: {
            HStack(spacing: 12) {
              MarketIcon(url: item.icon)
              Text(item.name).font(.system(size: 15, weight: .semibold)).foregroundStyle(.primary).multilineTextAlignment(.leading)
              Spacer(minLength: 0)
              Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.secondary)
            }
            .padding(10).contentShape(Rectangle())
          }.buttonStyle(.plain)
        }
      }
    }
  }

  private func load() async {
    guard !isRefreshing else { return }
    isRefreshing = true
    defer { isRefreshing = false }
    do {
      async let orders = Market.fetch(marketOrdersUrl(), platform: platform)
      async let catalogue: Void = Market.loadCatalogue(platform: platform)
      let (ordersBody, _) = try await (orders, catalogue)
      guard !Task.isCancelled else { return }
      rows = try Market.book.rows(ordersBody: ordersBody)
      errorKey = nil
    } catch {
      guard !Task.isCancelled, let key = API.messageKey(for: error) else { return }
      errorKey = key
    }
    loading = false
  }
}

/// One order of the market tab as its own card: the item, which opens its page, and beside it the message to copy.
private struct MarketOrderCard: View {
  let row: OrderRow

  var body: some View {
    HStack(spacing: 10) {
      if let item = row.slug.flatMap({ Market.book.item(slug: $0) }) {
        NavigationLink {
          MarketItemView(item: item)
        } label: {
          label.contentShape(Rectangle())
        }.buttonStyle(.plain)
      } else {
        label
      }
      CopyMessageButton(message: row.whisper)
    }
    .padding(12)
    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
  }

  private var label: some View {
    HStack(spacing: 12) {
      MarketIcon(url: row.icon, size: 64)
      VStack(alignment: .leading, spacing: 4) {
        Text(row.name).font(.system(size: 16, weight: .bold)).foregroundStyle(.primary)
          .lineLimit(2).multilineTextAlignment(.leading)
        Text([row.variant, "×\(row.quantity)"].compactMap { $0 }.joined(separator: " · "))
          .font(.caption).foregroundStyle(.secondary)
        Label(row.user, systemImage: "person.fill").font(.caption).foregroundStyle(.secondary).lineLimit(1)
      }
      Spacer(minLength: 4)
      PlatinumLabel(value: row.platinum, size: 20)
    }
  }
}

/// One order on an item's own page, as a row of a group that names the seller.
struct MarketOrderRow: View {
  let row: OrderRow

  var body: some View {
    HStack(spacing: 12) {
      Image(systemName: "person.fill").font(.subheadline).foregroundStyle(WFStyle.accent)
        .frame(width: 36, height: 36).background(WFStyle.accent.opacity(0.16), in: Circle())
        .accessibilityHidden(true)
      VStack(alignment: .leading, spacing: 3) {
        Text(row.user).font(.system(size: 15, weight: .semibold)).foregroundStyle(.primary).lineLimit(1)
        Text([row.variant, "×\(row.quantity)"].compactMap { $0 }.joined(separator: " · "))
          .font(.caption).foregroundStyle(.secondary).lineLimit(1)
      }
      Spacer(minLength: 4)
      PlatinumLabel(value: row.platinum, size: 17)
      CopyMessageButton(message: row.whisper)
    }
    .padding(10)
  }
}

private struct CopyMessageButton: View {
  let message: String
  /// What was copied, so that a row that now shows another order does not say it was.
  @State private var copied: String?

  var body: some View {
    Button {
      UIPasteboard.general.string = message
      copied = message
    } label: {
      Image(systemName: copied == message ? "checkmark" : "doc.on.doc").font(.subheadline.weight(.semibold))
        .foregroundStyle(WFStyle.accent)
        .frame(width: 40, height: 40).background(WFStyle.accent.opacity(0.16), in: Circle())
        .contentShape(Circle())
    }
    .buttonStyle(.plain)
    .accessibilityLabel(t(copied == message ? "messageCopied" : "copyMessage"))
  }
}
