import SwiftUI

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

private func rewardText(_ reward: AlertReward) -> String {
  reward.count > 1 ? "\(reward.count.formatted()) × \(reward.name)" : reward.name
}

/// One alert: what it gives first (icon and colour by reward), then where and how hard. Android: `AlertDetailCard`.
struct AlertDetailCard: View {
  let entry: ActivityEntry
  let alert: AlertInfo

  private var variant: (label: String, icon: String, color: Color)? {
    switch alert.variant {
    case "gift": return (t("alertGift"), "gift.fill", rewardLook("endo").color)
    case "nightmare": return (t("alertNightmare"), "moon.fill", rewardLook("kuva").color)
    case "archwing": return (t("alertArchwing"), "paperplane.fill", rewardLook("reactor").color)
    default: return nil
    }
  }
  private var headline: String {
    if let main = alert.rewards.first { return rewardText(main) }
    return alert.credits > 0 ? alert.credits.formatted() : td(entry.title)
  }
  private var facts: String {
    var parts = [alert.missionType, alert.faction].filter { !$0.isEmpty }.map { td($0) }
    if let levels = alert.levels { parts.append(tf("alertLevel", levels)) }
    if let waves = alert.waves { parts.append(tf("alertWaves", String(waves))) }
    return parts.joined(separator: " · ")
  }

  var body: some View {
    let look = rewardLook(alert.rewards.first?.kind)
    WFCard {
      VStack(alignment: .leading, spacing: 12) {
        HStack {
          if let variant {
            Label(variant.label, systemImage: variant.icon)
              .font(.caption.bold()).foregroundStyle(variant.color)
              .padding(.horizontal, 10).padding(.vertical, 5)
              .background(variant.color.opacity(0.18), in: Capsule())
          }
          Spacer(minLength: 0)
          if let expiry = entry.expiry, let date = screenDate(expiry), date > .now {
            Label {
              Text(date, style: .timer).monospacedDigit()
            } icon: {
              Image(systemName: "clock")
            }.font(.caption.bold()).foregroundStyle(.secondary).fixedSize()
          }
        }
        HStack(spacing: 12) {
          Image(systemName: look.icon)
            .font(.title2).foregroundStyle(look.color)
            .frame(width: 48, height: 48)
            .background(look.color.opacity(0.18), in: RoundedRectangle(cornerRadius: 12))
            .accessibilityHidden(true)
          VStack(alignment: .leading, spacing: 3) {
            Text(headline).font(.headline).fixedSize(horizontal: false, vertical: true)
            Text(entry.title).font(.footnote).foregroundStyle(.secondary)
          }
        }
        // Credits are the headline when there is no item.
        if alert.rewards.count > 1 || (alert.credits > 0 && !alert.rewards.isEmpty) {
          VStack(alignment: .leading, spacing: 6) {
            ForEach(Array(alert.rewards.dropFirst().enumerated()), id: \.offset) { _, reward in
              chip(rewardLook(reward.kind), rewardText(reward))
            }
            if alert.credits > 0 { chip(rewardLook(nil), alert.credits.formatted()) }
          }
        }
        if !facts.isEmpty {
          Text(facts).font(.footnote.weight(.medium)).foregroundStyle(.secondary)
        }
      }
    }
    .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(look.color.opacity(0.45), lineWidth: 1.5))
  }

  private func chip(_ look: (icon: String, color: Color), _ text: String) -> some View {
    Label {
      Text(text)
    } icon: {
      Image(systemName: look.icon).foregroundStyle(look.color)
    }
    .font(.caption.weight(.semibold))
    .padding(.horizontal, 10).padding(.vertical, 6)
    .background(look.color.opacity(0.14), in: Capsule())
  }
}
