import SwiftUI

/// The icon and colour of a feed card, by the `look` the core gives it. Android: `feedLook`.
private func feedLook(_ look: String) -> (icon: String, color: Color) {
  func rgb(_ hex: UInt32) -> Color {
    Color(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
  }
  switch look {
  // Things.
  case "forma": return ("hexagon.fill", rgb(0xC79A3B))
  case "reactor": return ("bolt.fill", rgb(0x3B8FD9))
  case "catalyst": return ("flask.fill", rgb(0x9B6BD3))
  case "blueprint": return ("doc.text.fill", rgb(0x4F86C6))
  case "mod": return ("rectangle.portrait.fill", rgb(0xB0703C))
  case "endo": return ("sparkles", rgb(0x2FA5A0))
  case "kuva": return ("drop.fill", rgb(0xC8453C))
  case "nitain": return ("diamond.fill", rgb(0xD0609A))
  case "relic": return ("triangle.fill", rgb(0xA98B5D))
  case "arcane": return ("seal.fill", rgb(0x7A6FE0))
  case "platinum": return ("circle.hexagongrid.fill", rgb(0x8FA6BF))
  case "credits": return ("creditcard.fill", rgb(0x8C8F94))
  case "part": return ("gearshape.fill", rgb(0x7F93A8))
  case "pack": return ("gift.fill", rgb(0xD48B35))
  case "cosmetic": return ("paintpalette.fill", rgb(0xC765A8))
  // Missions.
  case "survival": return ("heart.fill", rgb(0xD05757))
  case "defense": return ("shield.fill", rgb(0x3B8FD9))
  case "mobile": return ("antenna.radiowaves.left.and.right", rgb(0x2FA5A0))
  case "extermination": return ("scope", rgb(0xD9743B))
  case "capture": return ("lock.fill", rgb(0x4FA36A))
  case "spy": return ("eye.fill", rgb(0x9B6BD3))
  case "rescue": return ("figure.run", rgb(0x4FA36A))
  case "sabotage": return ("wrench.and.screwdriver.fill", rgb(0xC79A3B))
  case "assassination": return ("bolt.shield.fill", rgb(0xC8453C))
  case "interception": return ("dot.radiowaves.up.forward", rgb(0x4F86C6))
  case "excavation": return ("hammer.fill", rgb(0xA98B5D))
  case "disruption": return ("key.fill", rgb(0xD0609A))
  case "void": return ("tornado", rgb(0x7A6FE0))
  case "mission": return ("map.fill", rgb(0x6E9A5B))
  // Factions.
  case "grineer": return ("flame.fill", rgb(0xC8453C))
  case "corpus": return ("cube.fill", rgb(0x3B8FD9))
  case "infested", "infestation": return ("ant.fill", rgb(0x6E9A5B))
  case "orokin": return ("sun.max.fill", rgb(0xC79A3B))
  case "sentient": return ("waveform.path.ecg", rgb(0x9B6BD3))
  // Relic tiers.
  case "lith": return ("triangle.fill", rgb(0xB5805A))
  case "meso": return ("triangle.fill", rgb(0x2FA5A0))
  case "neo": return ("triangle.fill", rgb(0x4F86C6))
  case "axi": return ("triangle.fill", rgb(0xC79A3B))
  case "requiem": return ("triangle.fill", rgb(0xC8453C))
  case "omnia": return ("triangle.fill", rgb(0x9B6BD3))
  // Labels.
  case "steel": return ("shield.lefthalf.filled", rgb(0x8FA6BF))
  case "event": return ("flag.fill", rgb(0xD9743B))
  case "target": return ("viewfinder", rgb(0x2FA5A0))
  case "archwing": return ("paperplane.fill", rgb(0x4F86C6))
  case "warning": return ("exclamationmark.triangle.fill", rgb(0xD9953B))
  case "sale": return ("tag.fill", rgb(0x4FA36A))
  case "featured": return ("star.fill", rgb(0xC79A3B))
  case "popular": return ("flame.fill", rgb(0xD9743B))
  case "active": return ("checkmark.circle.fill", rgb(0x4FA36A))
  case "inactive": return ("moon.zzz.fill", rgb(0x8C8F94))
  case "news": return ("newspaper.fill", rgb(0x4F86C6))
  case "update": return ("arrow.down.circle.fill", rgb(0x4FA36A))
  case "prime": return ("crown.fill", rgb(0xC79A3B))
  case "stream": return ("play.tv.fill", rgb(0x9B6BD3))
  default: return ("shippingbox.fill", rgb(0x6E9A5B))
  }
}

private struct FeedIcon: View {
  let look: String
  var size: CGFloat = 40
  var body: some View {
    let style = feedLook(look)
    Image(systemName: style.icon)
      .font(size < 40 ? .footnote : .title3).foregroundStyle(style.color)
      .frame(width: size, height: size)
      .background(style.color.opacity(0.14), in: RoundedRectangle(cornerRadius: size * 0.22, style: .continuous))
      .accessibilityHidden(true)
  }
}

/// One card of an activity screen, in the style of `AlertDetailCard`. Android: `FeedDetailCard`.
struct FeedDetailCard: View {
  let card: FeedCard
  @Environment(\.locale) private var locale

  private var timer: Date? {
    guard let expiry = card.expiry, let date = screenDate(expiry), date > .now else { return nil }
    return date
  }

  var body: some View {
    if let link = card.link, let url = URL(string: link) {
      Link(destination: url) { content }.buttonStyle(.plain)
    } else {
      content
    }
  }

  private var content: some View {
    let color = feedLook(card.look).color
    return VStack(spacing: 0) {
      if let image = card.image {
        GeometryReader { geometry in
          ThumbnailImage(url: URL(string: image), contentMode: .fill)
            .frame(width: geometry.size.width, height: geometry.size.height)
            .clipped()
        }.frame(height: 170)
      }
      HStack(alignment: .top, spacing: 12) {
        FeedIcon(look: card.look)
        VStack(alignment: .leading, spacing: 6) {
          Text(card.title).font(.headline).fixedSize(horizontal: false, vertical: true)
          if let subtitle = card.subtitle { Text(subtitle).font(.subheadline).foregroundStyle(.secondary) }
          if let text = card.text { Text(text).font(.subheadline) }
          ForEach(Array(card.rows.enumerated()), id: \.offset) { _, row in
            HStack(spacing: 8) {
              FeedIcon(look: row.look, size: 28)
              VStack(alignment: .leading, spacing: 1) {
                Text(row.title).font(.subheadline.weight(.semibold))
                if let detail = row.detail { Text(detail).font(.footnote).foregroundStyle(.secondary) }
              }
            }
          }
          if let progress = card.progress {
            HStack(spacing: 8) {
              ProgressView(value: progress.fraction).tint(color)
              Text(progress.label).font(.caption.bold().monospacedDigit()).foregroundStyle(.secondary)
            }
          }
          if let date = card.date.flatMap(screenDate) {
            Text(date.formatted(.dateTime.day().month().year().hour().minute().locale(locale)))
              .font(.caption).foregroundStyle(.secondary)
          }
          if !card.tags.isEmpty || timer != nil { footer }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
      }
      .padding(16)
    }
    .background(Color(uiColor: .secondarySystemBackground))
    .clipShape(RoundedRectangle(cornerRadius: 12))
    .overlay(
      RoundedRectangle(cornerRadius: 12).strokeBorder(card.highlighted ? color.opacity(0.6) : Color.primary.opacity(0.07), lineWidth: card.highlighted ? 1.5 : 1))
    .contentShape(Rectangle())
  }

  private var footer: some View {
    HStack(alignment: .bottom, spacing: 8) {
      // Side by side when they fit, one under the other when a translation is long.
      ViewThatFits(in: .horizontal) {
        HStack(spacing: 10) { tags }
        VStack(alignment: .leading, spacing: 4) { tags }
      }
      Spacer(minLength: 0)
      if let timer { TimerPill(date: timer) }
    }
  }

  private var tags: some View {
    ForEach(Array(card.tags.enumerated()), id: \.offset) { _, tag in
      let style = feedLook(tag.look)
      Label(tag.text, systemImage: style.icon).font(.caption.weight(.semibold)).foregroundStyle(style.color)
    }
  }
}

struct TimerPill: View {
  let date: Date
  var body: some View {
    HStack(spacing: 4) {
      Image(systemName: "clock").accessibilityHidden(true)
      // A timer text takes all the width it is offered; its hidden twin gives it the size of the digits.
      Text("000:00:00").hidden().overlay(alignment: .trailing) { Text(date, style: .timer).multilineTextAlignment(.trailing) }
    }
    .font(.caption.bold().monospacedDigit()).foregroundStyle(.secondary)
    .padding(.horizontal, 8).padding(.vertical, 4)
    .background(Color.primary.opacity(0.08), in: Capsule())
    .fixedSize()
  }
}
