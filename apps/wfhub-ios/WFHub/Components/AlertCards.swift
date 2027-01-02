import SwiftUI

/// The icon and colour of an alert, taken from its first reward; credits when it gives nothing else.
private func rewardLook(_ kind: String?) -> (icon: String, color: Color) {
  switch kind {
  case "forma": return ("hexagon.fill", Color(red: 0.78, green: 0.60, blue: 0.23))
  case "reactor": return ("bolt.fill", Color(red: 0.23, green: 0.56, blue: 0.85))
  case "catalyst": return ("flask.fill", Color(red: 0.61, green: 0.42, blue: 0.83))
  case "blueprint": return ("doc.text.fill", Color(red: 0.31, green: 0.53, blue: 0.78))
  case "mod": return ("rectangle.portrait.fill", Color(red: 0.69, green: 0.44, blue: 0.24))
  case "endo": return ("sparkles", Color(red: 0.18, green: 0.65, blue: 0.63))
  case "kuva": return ("drop.fill", Color(red: 0.78, green: 0.27, blue: 0.24))
  case "nitain": return ("diamond.fill", Color(red: 0.82, green: 0.38, blue: 0.60))
  case nil: return ("creditcard.fill", Color(red: 0.55, green: 0.56, blue: 0.58))
  default: return ("shippingbox.fill", Color(red: 0.43, green: 0.60, blue: 0.36))
  }
}

/// One alert: what it gives, then where and how hard. Android: `AlertDetailCard`.
struct AlertDetailCard: View {
  let entry: ActivityEntry
  let alert: AlertInfo

  private var variant: String? {
    switch alert.variant {
    case "gift": return t("alertGift")
    case "nightmare": return t("alertNightmare")
    case "archwing": return t("alertArchwing")
    default: return nil
    }
  }
  private var variantIcon: String {
    switch alert.variant {
    case "nightmare": return "moon.fill"
    case "archwing": return "paperplane.fill"
    default: return "gift.fill"
    }
  }
  private var rewards: String {
    var parts = alert.rewards.map { $0.count > 1 ? "\($0.count.formatted()) × \($0.name)" : $0.name }
    if alert.credits > 0 { parts.append("\(alert.credits.formatted()) cr") }
    return parts.joined(separator: ", ")
  }
  private var facts: String {
    var parts = [alert.missionType, alert.faction].filter { !$0.isEmpty }.map { td($0) }
    if let levels = alert.levels { parts.append(tf("alertLevel", levels)) }
    if let waves = alert.waves { parts.append(tf("alertWaves", String(waves))) }
    return parts.joined(separator: " · ")
  }

  private func timerPill(_ date: Date) -> some View {
    HStack(spacing: 4) {
      Image(systemName: "clock").accessibilityHidden(true)
      // A timer text takes all the width it is offered; its hidden twin gives it the size of the digits.
      Text("00:00:00").hidden().overlay(alignment: .trailing) { Text(date, style: .timer).multilineTextAlignment(.trailing) }
    }
    .font(.caption.bold().monospacedDigit()).foregroundStyle(.secondary)
    .padding(.horizontal, 8).padding(.vertical, 4)
    .background(Color.primary.opacity(0.08), in: Capsule())
    .fixedSize()
  }

  var body: some View {
    let look = rewardLook(alert.rewards.first?.kind)
    WFCard {
      HStack(alignment: .top, spacing: 12) {
        Image(systemName: look.icon)
          .font(.title3).foregroundStyle(look.color)
          .frame(width: 40, height: 40)
          .background(look.color.opacity(0.14), in: RoundedRectangle(cornerRadius: 9, style: .continuous))
          .accessibilityHidden(true)
        VStack(alignment: .leading, spacing: 6) {
          Text(entry.title).font(.headline).fixedSize(horizontal: false, vertical: true)
          if !facts.isEmpty { Text(facts).font(.subheadline).foregroundStyle(.secondary) }
          if !rewards.isEmpty { Text(rewards).font(.subheadline) }
          HStack(spacing: 8) {
            if let variant {
              Label(variant, systemImage: variantIcon).font(.caption.weight(.semibold)).foregroundStyle(WFStyle.accent)
            }
            Spacer(minLength: 0)
            if let expiry = entry.expiry, let date = screenDate(expiry), date > .now { timerPill(date) }
          }
        }
      }
    }
  }
}
