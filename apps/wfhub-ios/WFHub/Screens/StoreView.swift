import SwiftUI

/// WFHub's own store as a pushed screen (settings and app icon picker).
struct StoreView: View {
  static let purchasesEnabled = false

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 16) {
        Text(t("store")).font(.system(size: 28, weight: .heavy))
        StoreContent()
      }.padding(.horizontal, 16).padding(.top, 24).padding(.bottom, 32)
    }
  }
}

/// The gold balance and, when enabled, the StoreKit purchase controls.
struct StoreContent: View {
  @ObservedObject private var shop = GoldShop.shared
  @ObservedObject private var removeAds = RemoveAds.shared

  var body: some View {
    VStack(alignment: .leading, spacing: 10) {
      balance
      if StoreView.purchasesEnabled {
        purchases
      }
    }
  }

  private var purchases: some View {
    VStack(alignment: .leading, spacing: 10) {
      // The last pack, the largest one, takes the whole width.
      LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible())], spacing: 10) {
        ForEach(GoldLedger.packs.dropLast(), id: \.productID) { packButton($0) }
      }
      if let largest = GoldLedger.packs.last { packButton(largest) }
      adsCard.padding(.top, 8)
      if !removeAds.owned {
        Button(t("restorePurchases")) { Task { await removeAds.restore() } }
          .font(.subheadline).foregroundStyle(WFStyle.accent)
          .frame(maxWidth: .infinity, minHeight: 44)
          .disabled(removeAds.busy)
      }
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

  private var balance: some View {
    VStack(alignment: .leading, spacing: 6) {
      Text(t("yourGold")).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
      GoldAmount(shop.ledger.balance).font(.system(size: 34, weight: .black))
      Text(t("storeNote")).font(.footnote).foregroundStyle(.secondary)
    }
    .frame(maxWidth: .infinity, alignment: .leading)
    .padding(16)
    .background(
      LinearGradient(colors: [WFStyle.accent.opacity(0.28), WFStyle.accent.opacity(0.06)], startPoint: .topLeading, endPoint: .bottomTrailing)
    )
    .background(Color(uiColor: .secondarySystemBackground))
    .clipShape(RoundedRectangle(cornerRadius: 16))
  }

  private func packButton(_ pack: GoldLedger.Pack) -> some View {
    Button {
      Task { await shop.purchase(pack.productID) }
    } label: {
      VStack(spacing: 10) {
        GoldAmount(pack.gold).font(.title3.weight(.heavy))
        // "—" until the App Store has the product.
        Text(shop.products[pack.productID]?.displayPrice ?? "—").font(.subheadline.weight(.bold)).foregroundStyle(WFStyle.accent)
          .frame(maxWidth: .infinity, minHeight: 34)
          .background(WFStyle.accent.opacity(0.16), in: Capsule())
      }
      .padding(12).frame(maxWidth: .infinity)
      .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
      .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
    .disabled(shop.busy || shop.products[pack.productID] == nil)
  }

  @ViewBuilder private var adsCard: some View {
    if removeAds.owned {
      adsRow(icon: "checkmark.seal.fill", title: t("adsRemoved")) { EmptyView() }
    } else {
      Button {
        Task { await removeAds.purchase() }
      } label: {
        adsRow(icon: "nosign", title: t("removeAds")) {
          Text(removeAds.price ?? "—").font(.body.weight(.bold)).foregroundStyle(WFStyle.accent)
        }
      }
      .buttonStyle(.plain)
      .disabled(removeAds.busy || removeAds.product == nil)
    }
  }

  private func adsRow(icon: String, title: String, @ViewBuilder trailing: () -> some View) -> some View {
    HStack(spacing: 12) {
      Image(systemName: icon).font(.title3.weight(.semibold)).foregroundStyle(WFStyle.accent)
        .frame(width: 40, height: 40).background(WFStyle.accent.opacity(0.16), in: Circle())
        .accessibilityHidden(true)
      Text(title).font(.body.weight(.semibold))
      Spacer(minLength: 8)
      trailing()
    }
    .padding(12)
    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
    .contentShape(Rectangle())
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
