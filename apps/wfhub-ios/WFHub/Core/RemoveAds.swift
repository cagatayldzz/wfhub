import Combine
import Foundation
import StoreKit

/// The one-time "Remove ads" purchase (StoreKit 2). `AdsManager` follows `owned`. Android: `billing/RemoveAds.kt`.
@MainActor
final class RemoveAds: ObservableObject {
  static let shared = RemoveAds()
  static let productID = "com.wfhub.cagatayldzz.removeads"
  private static let ownedKey = "adsRemoved"

  /// Kept on the device so that no ad starts before the store has answered.
  @Published private(set) var owned = UserDefaults.standard.bool(forKey: RemoveAds.ownedKey)
  /// Nil while the store has no such product to sell: the settings show no row then.
  @Published private(set) var product: Product?
  @Published private(set) var busy = false
  /// The translation key of the message to show after a purchase or a restore.
  @Published var message: String?
  private var updates: Task<Void, Never>?

  var price: String? { product?.displayPrice }

  func start() {
    guard updates == nil else { return }
    // Purchases approved later (Ask to Buy), made on another device, and refunds.
    updates = Task { [weak self] in
      for await result in Transaction.updates {
        // The gold packs are consumables that `GoldShop` finishes once their gold is saved.
        guard case .verified(let transaction) = result, transaction.productID == Self.productID else { continue }
        await self?.refresh()
        await transaction.finish()
      }
    }
    Task {
      await refresh()
      await load()
    }
  }

  func load() async {
    guard product == nil else { return }
    product = try? await Product.products(for: [Self.productID]).first
  }

  func refresh() async {
    var entitled = false
    for await result in Transaction.currentEntitlements {
      if case .verified(let transaction) = result, transaction.productID == Self.productID, transaction.revocationDate == nil {
        entitled = true
      }
    }
    UserDefaults.standard.set(entitled, forKey: Self.ownedKey)
    if owned != entitled { owned = entitled }
  }

  func purchase() async {
    guard let product, !busy else { return }
    busy = true
    defer { busy = false }
    do {
      if case .success(let result) = try await product.purchase() {
        guard case .verified(let transaction) = result else {
          message = "purchaseFailed"
          return
        }
        await refresh()
        await transaction.finish()
      }
    } catch StoreKitError.userCancelled {
    } catch {
      message = "purchaseFailed"
    }
  }

  func restore() async {
    guard !busy else { return }
    busy = true
    defer { busy = false }
    do {
      try await AppStore.sync()
    } catch StoreKitError.userCancelled {
      return
    } catch {
      message = "purchaseFailed"
      return
    }
    await refresh()
    if !owned { message = "restoreNothing" }
  }
}
