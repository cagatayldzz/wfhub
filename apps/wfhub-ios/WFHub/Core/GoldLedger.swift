import Foundation

/// The app's own gold, bought with real money and spent inside WFHub only. It has nothing to do with the Warframe Market
/// (the Market tab) or with the game's platinum and credits. Android: `billing/GoldLedger.kt`.
///
/// The balance is not stored: it is what was bought minus what was unlocked, so a purchase counts once however often the
/// App Store hands it over, and the ledgers of two devices join without counting anything twice.
struct GoldLedger: Codable, Equatable {
  struct Pack {
    let productID: String
    let gold: Int
  }

  static let packs = [
    Pack(productID: "com.wfhub.cagatayldzz.gold.small", gold: 200),
    Pack(productID: "com.wfhub.cagatayldzz.gold.medium", gold: 550),
    Pack(productID: "com.wfhub.cagatayldzz.gold.large", gold: 1200),
    Pack(productID: "com.wfhub.cagatayldzz.gold.xlarge", gold: 2600),
    Pack(productID: "com.wfhub.cagatayldzz.gold.huge", gold: 6000),
  ]
  static let iconPrice = 200

  /// Gold bought, by App Store transaction.
  private(set) var credits: [String: Int] = [:]
  /// Gold paid, by unlocked icon.
  private(set) var icons: [String: Int] = [:]

  var balance: Int { max(0, credits.values.reduce(0, +) - icons.values.reduce(0, +)) }

  /// The usual icon (the empty name) is everybody's.
  func owns(icon: String) -> Bool { icon.isEmpty || icons[icon] != nil }

  mutating func credit(_ gold: Int, transaction: String) {
    credits[transaction] = gold
  }

  /// `false` when there is not enough gold.
  mutating func unlock(icon: String) -> Bool {
    if owns(icon: icon) { return true }
    guard balance >= Self.iconPrice else { return false }
    icons[icon] = Self.iconPrice
    return true
  }

  mutating func merge(_ other: GoldLedger) {
    credits.merge(other.credits) { mine, _ in mine }
    icons.merge(other.icons) { mine, _ in mine }
  }
}
