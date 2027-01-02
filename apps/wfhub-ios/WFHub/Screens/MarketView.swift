import SwiftUI

struct MarketView: View {
  @AppStorage("platform") private var platform = "pc"
  @State private var query = ""
  @State private var rows = MarketRows(sell: [], buy: [])
  @State private var type = "sell"
  @State private var errorKey: String?
  @State private var loading = true
  @State private var isRefreshing = false
  var body: some View {
    ScrollView {
      LazyVStack(alignment: .leading, spacing: 10) {
        Text(t("market")).font(.system(size: 28, weight: .heavy)).padding(.top, 12)
        searchField
        if !query.trimmingCharacters(in: .whitespaces).isEmpty {
          results
        } else {
        if !loading { MarketFavorites() }
        Picker(t("orderType"), selection: $type) {
          Text(t("sell")).tag("sell")
          Text(t("buy")).tag("buy")
        }.pickerStyle(.segmented).padding(.vertical, 8)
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
        } else {
          ForEach(Array((type == "sell" ? rows.sell : rows.buy).enumerated()), id: \.offset) { _, row in
            MarketOrderCard(row: row, opensItem: true)
          }
        }
        }
      }.padding(.horizontal, 16).padding(.bottom, 16)
    }.scrollDismissesKeyboard(.immediately).refreshable { await load() }.navigationBarHidden(true).task(id: platform) {
      await load()
      while !Task.isCancelled {
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
        await load()
      }
    }
  }
  private var searchField: some View {
    HStack(spacing: 6) {
      Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
      TextField(t("search"), text: $query).autocorrectionDisabled().textInputAutocapitalization(.never).submitLabel(.search)
      if !query.isEmpty {
        Button {
          query = ""
        } label: {
          Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
        }
      }
    }
    .padding(.horizontal, 10).frame(height: 40)
    .background(Color(uiColor: .tertiarySystemFill)).clipShape(RoundedRectangle(cornerRadius: 10))
  }

  @ViewBuilder private var results: some View {
    let items = Market.book.search(query: query)
    if loading {
      ProgressView().frame(maxWidth: .infinity).padding(.vertical, 40)
    } else if items.isEmpty {
      ContentUnavailableView(t("noDataFound"), systemImage: "magnifyingglass")
    } else {
      ForEach(items, id: \.slug) { item in
        NavigationLink {
          MarketItemView(item: item)
        } label: {
          HStack(spacing: 12) {
            ThumbnailImage(url: item.icon.flatMap { URL(string: $0) }, maxPixelSize: 128)
              .padding(4)
              .frame(width: 48, height: 48).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 8))
            Text(item.name).font(.system(size: 15, weight: .semibold)).foregroundStyle(.primary).multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            Image(systemName: "chevron.right").font(.caption).foregroundStyle(.secondary)
          }
          .padding(10)
          .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 12))
        }.buttonStyle(.plain)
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

/// One order: tapping it opens the item (when the screen is not that item's already), the button copies the chat line.
struct MarketOrderCard: View {
  let row: OrderRow
  var opensItem = false

  var body: some View {
    VStack(spacing: 10) {
      if opensItem, let item = row.slug.flatMap({ Market.book.item(slug: $0) }) {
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
    .padding(12).frame(maxWidth: .infinity, alignment: .leading)
    .background(Color(uiColor: .secondarySystemBackground))
    .clipShape(RoundedRectangle(cornerRadius: 12))
    .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(Color.primary.opacity(0.07)))
  }

  private var label: some View {
    HStack(alignment: .center, spacing: 14) {
      ThumbnailImage(url: row.icon.flatMap { URL(string: $0) }, maxPixelSize: 256)
        .padding(8)
        .frame(width: 76, height: 76).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 10))

      VStack(alignment: .leading, spacing: 7) {
        Text(row.name).font(.system(size: 16, weight: .bold)).foregroundStyle(.primary)
          .lineLimit(2).frame(maxWidth: .infinity, alignment: .leading)
        HStack(spacing: 5) {
          Image(systemName: "person.crop.circle").font(.caption)
          Text(row.user).lineLimit(1)
        }.font(.caption).foregroundStyle(.secondary)
        Text([row.variant, "×\(row.quantity)"].compactMap { $0 }.joined(separator: " · ")).font(.caption.weight(.semibold)).foregroundStyle(.secondary)
      }.frame(maxWidth: .infinity, alignment: .leading)

      VStack(alignment: .trailing, spacing: 5) {
        HStack(spacing: 4) {
          Image(systemName: "diamond.fill").font(.caption2)
          Text("\(row.platinum)").font(.system(size: 17, weight: .bold)).monospacedDigit()
        }.foregroundStyle(WFStyle.accent)
        Text(t("platinum")).font(.system(size: 9, weight: .bold)).tracking(0.5).foregroundStyle(.secondary)
      }.fixedSize(horizontal: true, vertical: false)
    }
  }
}

private struct CopyMessageButton: View {
  let message: String
  /// What was copied, so that a card that now shows another order does not say it was.
  @State private var copied: String?

  var body: some View {
    Button {
      UIPasteboard.general.string = message
      copied = message
    } label: {
      Label(t(copied == message ? "messageCopied" : "copyMessage"), systemImage: copied == message ? "checkmark" : "doc.on.doc")
        .font(.caption.weight(.semibold)).frame(maxWidth: .infinity)
    }.buttonStyle(.bordered).tint(WFStyle.accent)
  }
}
