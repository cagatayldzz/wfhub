import SwiftUI

/// Keeps the shared review schedule and preserves the rating history of existing installs.
@MainActor
final class RatingCenter {
  private var counted = false
  private let defaults: UserDefaults
  private static let key = "ratingState"

  init(defaults: UserDefaults = .standard) { self.defaults = defaults }

  private var state: RatingState {
    get { ratingDecode(text: defaults.string(forKey: Self.key) ?? "") }
    set { defaults.set(ratingEncode(state: newValue), forKey: Self.key) }
  }

  private static var today: Int32 { Int32(Date().timeIntervalSince1970 / 86_400) }

  /// Counts this launch (once per run of the app).
  func countLaunch() {
    guard !counted else { return }
    counted = true
    state = ratingAfterLaunch(state: state, today: Self.today)
  }

  /// StoreKit doesn't report whether it displayed the prompt or received a rating.
  /// Record the attempt so StoreKit requests follow the shared cooldown.
  func recordRequestIfDue() -> Bool {
    let today = Self.today
    let currentState = state
    guard ratingIsDue(state: currentState, today: today) else { return false }
    state = ratingAfterCancel(state: currentState, today: today)
    return true
  }
}
