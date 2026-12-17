import SwiftUI

/// The stars window ("Enjoying WFHub?"): when it comes up is decided by the shared core (`rating_is_due`: after a few launches over a few days,
/// a few times at most, never after a rating); this keeps the stored state and opens the window, by itself on the first tab and from Settings.
@MainActor
final class RatingCenter: ObservableObject {
  @Published private(set) var isOpen = false
  private var byHand = false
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

  /// Opens the window when it is time.
  func askIfDue() {
    guard !isOpen, ratingIsDue(state: state, today: Self.today) else { return }
    byHand = false
    isOpen = true
  }

  /// The Settings row: opens the window whatever the record says.
  func openByHand() {
    byHand = true
    isOpen = true
  }

  func close(rated: Bool) {
    isOpen = false
    // A Cancel of a window the player opened from Settings is not an ask that was made.
    guard !byHand || rated else { return }
    state = rated ? ratingAfterStars(state: state, today: Self.today) : ratingAfterCancel(state: state, today: Self.today)
  }
}

/// Pick stars and Submit, then a thank-you with a button to write a review in the App Store.
struct RatingModal: View {
  @Environment(\.openURL) private var openURL
  /// Called with `true` when the player gave stars, `false` on Cancel.
  let close: (_ rated: Bool) -> Void
  @State private var stars = 0
  @State private var submitted = false

  var body: some View {
    ZStack {
      Color.black.opacity(0.45).ignoresSafeArea().onTapGesture { if !submitted { close(false) } }
      VStack(spacing: 14) {
        Text(t(submitted ? "ratingThanks" : "ratingTitle")).font(.title3.weight(.bold)).multilineTextAlignment(.center)
          .accessibilityAddTraits(.isHeader)
        Text(t(submitted ? "ratingWriteHint" : "ratingHint")).font(.subheadline).foregroundStyle(.secondary).multilineTextAlignment(.center)
        Divider()
        HStack(spacing: 10) {
          ForEach(1...5, id: \.self) { value in
            Button {
              guard !submitted else { return }
              withAnimation(.spring(duration: 0.25)) { stars = value }
            } label: {
              Image(systemName: "star.fill").font(.system(size: 32))
                .foregroundStyle(value > stars ? Color.secondary.opacity(0.35) : (submitted ? Color.orange : WFStyle.accent))
                .scaleEffect(value <= stars && !submitted ? 1.12 : 1)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(tf("ratingStars", value))
          }
        }
        .padding(.vertical, 4)
        if submitted {
          Button {
            openURL(URL(string: ratingReviewUrl(platform: "ios"))!)
            close(true)
          } label: {
            Text(t("ratingWrite")).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 12)
              .background(WFStyle.accent).foregroundStyle(.white).clipShape(RoundedRectangle(cornerRadius: 14))
          }
          Button { close(true) } label: { secondary(t("ok")) }
        } else {
          Button {
            withAnimation(.easeOut(duration: 0.2)) { submitted = true }
          } label: {
            Text(t("ratingSubmit")).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 12)
              .background(WFStyle.accent.opacity(stars == 0 ? 0.35 : 1)).foregroundStyle(.white).clipShape(RoundedRectangle(cornerRadius: 14))
          }
          .disabled(stars == 0)
          Button { close(false) } label: { secondary(t("ratingCancel")) }
        }
      }
      .buttonStyle(.plain)
      .padding(24)
      .frame(maxWidth: 320)
      .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color(uiColor: .secondarySystemBackground)))
      .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Color.primary.opacity(0.1)))
      .accessibilityElement(children: .contain)
      .accessibilityAddTraits(.isModal)
    }
    .transition(.opacity)
  }

  private func secondary(_ text: String) -> some View {
    Text(text).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 12)
      .background(Color.primary.opacity(0.08)).clipShape(RoundedRectangle(cornerRadius: 14))
  }
}
