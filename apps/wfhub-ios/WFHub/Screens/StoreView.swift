import SwiftUI

/// WFHub's own store: gold packs and "Remove ads". Not the Warframe Market of the Market tab.
struct StoreView: View {
  @ObservedObject private var shop = GoldShop.shared
  @ObservedObject private var removeAds = RemoveAds.shared

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 16) {
        Text(t("store")).font(.system(size: 28, weight: .heavy))
        Text(t("storeNote")).font(.subheadline).foregroundStyle(.secondary)

        HStack {
          Text(t("yourGold")).font(.headline)
          Spacer(minLength: 8)
          GoldAmount(shop.ledger.balance).font(.title2.weight(.heavy))
        }
        .padding(16)
        .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))

        card {
          ForEach(Array(GoldLedger.packs.enumerated()), id: \.element.productID) { index, pack in
            if index > 0 { divider }
            Button {
              Task { await shop.purchase(pack.productID) }
            } label: {
              row {
                GoldAmount(pack.gold).font(.body.weight(.semibold))
                Spacer(minLength: 8)
                // "—" until the App Store has the product.
                Text(shop.products[pack.productID]?.displayPrice ?? "—").font(.body.weight(.bold)).foregroundStyle(WFStyle.accent)
              }
            }.disabled(shop.busy || shop.products[pack.productID] == nil)
          }
        }

        card {
          if removeAds.owned {
            row {
              Image(systemName: "checkmark.seal.fill").foregroundStyle(.green)
              Text(t("adsRemoved"))
              Spacer(minLength: 0)
            }
          } else {
            Button {
              Task { await removeAds.purchase() }
            } label: {
              row {
                Text(t("removeAds")).font(.body.weight(.semibold)).foregroundStyle(Color(uiColor: .label))
                Spacer(minLength: 8)
                Text(removeAds.price ?? "—").font(.body.weight(.bold)).foregroundStyle(WFStyle.accent)
              }
            }.disabled(removeAds.busy || removeAds.product == nil)
            divider
            Button {
              Task { await removeAds.restore() }
            } label: {
              row {
                Text(t("restorePurchases")).foregroundStyle(WFStyle.accent)
                Spacer(minLength: 0)
              }
            }.disabled(removeAds.busy)
          }
        }
      }.padding(.horizontal, 16).padding(.top, 24).padding(.bottom, 32)
    }
    .task {
      await shop.load()
      await removeAds.load()
    }
    .alert(t(shop.message ?? ""), isPresented: Binding(get: { shop.message != nil }, set: { if !$0 { shop.message = nil } })) {
      Button(t("ok")) {}
    }
    .alert(t(removeAds.message ?? ""), isPresented: Binding(get: { removeAds.message != nil }, set: { if !$0 { removeAds.message = nil } })) {
      Button(t("ok")) {}
    }
  }

  private var divider: some View { Divider().padding(.leading, 16) }

  private func card(@ViewBuilder _ content: () -> some View) -> some View {
    VStack(spacing: 0) { content() }
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
  }

  private func row(@ViewBuilder _ content: () -> some View) -> some View {
    HStack(spacing: 10) { content() }
      .padding(.horizontal, 16).padding(.vertical, 10).frame(minHeight: 52).contentShape(Rectangle())
  }
}

/// A number of WFHub gold with its mark.
struct GoldAmount: View {
  let amount: Int
  init(_ amount: Int) { self.amount = amount }

  var body: some View {
    HStack(spacing: 6) {
      Image(systemName: "hexagon.fill").foregroundStyle(Color(red: 0.93, green: 0.70, blue: 0.15)).accessibilityHidden(true)
      Text(amount.formatted()).foregroundStyle(Color(uiColor: .label))
    }
    .accessibilityElement(children: .ignore)
    .accessibilityLabel("\(amount) \(t("gold"))")
  }
}
