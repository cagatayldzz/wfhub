import Combine
import Foundation
import StoreKit

/// Sells the gold packs (StoreKit 2 consumables) and keeps the ledger on the device and in iCloud, since the App Store
/// does not restore consumables. Android: `billing/GoldShop.kt`.
@MainActor
final class GoldShop: ObservableObject {
  static let shared = GoldShop()
  private static let localKey = "goldLedger"
  private static let cloudKey = "gold.v1.ledger"

  @Published private(set) var ledger = GoldLedger()
  /// By product id; a pack the store does not sell has none.
  @Published private(set) var products: [String: Product] = [:]
  @Published private(set) var busy = false
  /// The translation key of the message to show after a purchase.
  @Published var message: String?
  private var updates: Task<Void, Never>?
  private var cloudObserver: NSObjectProtocol?

  private init() {
    ledger = Self.decode(UserDefaults.standard.data(forKey: Self.localKey)) ?? GoldLedger()
  }

  func start() {
    guard updates == nil else { return }
    cloudObserver = NotificationCenter.default.addObserver(
      forName: NSUbiquitousKeyValueStore.didChangeExternallyNotification, object: NSUbiquitousKeyValueStore.default, queue: .main
    ) { [weak self] _ in
      Task { @MainActor in self?.syncCloud() }
    }
    syncCloud()
    // Purchases approved later (Ask to Buy) or interrupted.
    updates = Task { [weak self] in
      for await result in Transaction.updates { await self?.handle(result) }
    }
    Task {
      // Paid for but not credited yet, after a crash for instance.
      for await result in Transaction.unfinished { await handle(result) }
      await load()
    }
  }

  func load() async {
    guard products.count < GoldLedger.packs.count else { return }
    guard let found = try? await Product.products(for: GoldLedger.packs.map(\.productID)) else { return }
    for product in found { products[product.id] = product }
  }

  func purchase(_ productID: String) async {
    guard let product = products[productID], !busy else { return }
    busy = true
    defer { busy = false }
    do {
      switch try await product.purchase() {
      case .success(let result):
        guard case .verified = result else {
          message = "purchaseFailed"
          return
        }
        await handle(result)
      case .pending: message = "purchasePending"
      case .userCancelled: break
      @unknown default: break
      }
    } catch StoreKitError.userCancelled {
    } catch {
      message = "purchaseFailed"
    }
  }

  /// `false` when there is not enough gold.
  func unlock(icon: String) -> Bool {
    var next = ledger
    guard next.unlock(icon: icon) else { return false }
    save(next)
    return true
  }

  /// Credits a gold pack, saves, and only then tells the App Store the transaction is finished.
  private func handle(_ result: VerificationResult<Transaction>) async {
    guard case .verified(let transaction) = result,
      let pack = GoldLedger.packs.first(where: { $0.productID == transaction.productID })
    else { return }
    // A refunded purchase pays nothing; gold already given stays.
    if transaction.revocationDate == nil {
      var next = ledger
      next.credit(pack.gold * transaction.purchasedQuantity, transaction: String(transaction.id))
      save(next)
    }
    await transaction.finish()
  }

  private static func decode(_ data: Data?) -> GoldLedger? {
    data.flatMap { try? JSONDecoder().decode(GoldLedger.self, from: $0) }
  }

  private func syncCloud() {
    var next = ledger
    if let remote = Self.decode(NSUbiquitousKeyValueStore.default.data(forKey: Self.cloudKey)) { next.merge(remote) }
    save(next)
  }

  private func save(_ next: GoldLedger) {
    if ledger != next { ledger = next }
    guard next != GoldLedger(), let data = try? JSONEncoder().encode(next) else { return }
    UserDefaults.standard.set(data, forKey: Self.localKey)
    let cloud = NSUbiquitousKeyValueStore.default
    if Self.decode(cloud.data(forKey: Self.cloudKey)) != next { cloud.set(data, forKey: Self.cloudKey) }
  }
}
