import SwiftUI

// The pieces of the Home screen. Android: `HomeCards.kt`.

private let cardRadius: CGFloat = 12

/// A live time left: seconds tick below a day, above it days and hours are enough.
struct HomeTimer: View {
  let expiry: String?

  var body: some View {
    TimelineView(.periodic(from: .now, by: 1)) { context in
      if let expiry, let date = screenDate(expiry) {
        let left = date.timeIntervalSince(context.date)
        if left <= 0 {
          Text(t("expired"))
        } else if left < 86_400 {
          Text(date, style: .timer).monospacedDigit()
        } else {
          Text(countdown(expiry: expiry, nowUnix: Int64(context.date.timeIntervalSince1970)) ?? "")
        }
      }
    }
    .lineLimit(1)
  }
}

struct HomeSectionHeader<Destination: View>: View {
  let title: String
  let destination: (() -> Destination)?
  /// Home spaces its blocks itself and passes 0.
  var top: CGFloat = 12

  init(title: String, top: CGFloat = 12, @ViewBuilder destination: @escaping () -> Destination) {
    self.title = title
    self.top = top
    self.destination = destination
  }

  var body: some View {
    HStack(spacing: 8) {
      Capsule().fill(WFStyle.accent).frame(width: 3, height: 18)
      Text(title).font(.title3.bold()).accessibilityAddTraits(.isHeader)
      Spacer()
      if let destination {
        NavigationLink {
          destination()
        } label: {
          Text(t("viewAll")).font(.subheadline)
            .frame(minWidth: 60, minHeight: 32, alignment: .trailing)
            .contentShape(Rectangle())
        }
      }
    }
    .padding(.top, top)
  }
}

extension HomeSectionHeader where Destination == EmptyView {
  init(title: String, top: CGFloat = 12) {
    self.title = title
    self.top = top
    destination = nil
  }
}

/// The greeting with the two resets every player plans around.
struct HomeHeader: View {
  let name: String

  var body: some View {
    TimelineView(.periodic(from: .now, by: 60)) { context in
      // The checklist of the core knows when the day and the week turn over.
      let items = objectiveList(stored: "", language: currentLanguageCode(), nowUnix: Int64(context.date.timeIntervalSince1970)).items
      VStack(alignment: .leading, spacing: 10) {
        VStack(alignment: .leading, spacing: 0) {
          Text(t("welcome")).font(.subheadline).foregroundStyle(.secondary)
          Text(name).font(.system(size: 32, weight: .black)).foregroundStyle(WFStyle.accent).lineLimit(1).minimumScaleFactor(0.6)
        }
        HStack(spacing: 8) {
          reset("homeDailyReset", icon: "sun.horizon.fill", expiry: items.first { $0.id == "dailyTribute" }?.resetsAt)
          reset("homeWeeklyReset", icon: "calendar", expiry: items.first { $0.id == "archonHunt" }?.resetsAt)
        }
      }
    }
    .padding(.top, 20)
  }

  private func reset(_ key: String, icon: String, expiry: String?) -> some View {
    HStack(spacing: 8) {
      Image(systemName: icon).foregroundStyle(WFStyle.accent).accessibilityHidden(true)
      VStack(alignment: .leading, spacing: 1) {
        Text(t(key)).font(.caption2).foregroundStyle(.secondary).lineLimit(1).minimumScaleFactor(0.7)
        HomeTimer(expiry: expiry).font(.subheadline.weight(.bold))
      }
    }
    .padding(.horizontal, 12).padding(.vertical, 8)
    .frame(maxWidth: .infinity, alignment: .leading)
    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: cardRadius))
    .accessibilityElement(children: .combine)
  }
}

struct HomeBannerCard: View {
  let banner: HomeBanner

  var body: some View {
    ZStack(alignment: .leading) {
      GeometryReader { geometry in
        ThumbnailImage(url: banner.image.flatMap(URL.init(string:)), contentMode: .fill)
          .frame(width: geometry.size.width, height: geometry.size.height, alignment: .leading)
          .clipped()
      }
      Color.black.opacity(0.5)
      Text(banner.title.uppercased()).font(.system(size: 22, weight: .black)).foregroundStyle(WFStyle.gold).padding(.horizontal, 20)
    }
    .frame(height: 122)
    .clipShape(RoundedRectangle(cornerRadius: cardRadius))
    .overlay(RoundedRectangle(cornerRadius: cardRadius).strokeBorder(WFStyle.gold.opacity(0.35)))
    .contentShape(Rectangle())
  }
}

/// The open worlds side by side, on the same surface as the resets.
struct HomeCycleStrip: View {
  let cycles: [HomeCycle]

  var body: some View {
    ScrollView(.horizontal, showsIndicators: false) {
      HStack(spacing: 10) {
        ForEach(cycles, id: \.endpoint) { cycle in
          NavigationLink {
            CyclesView()
          } label: {
            tile(cycle)
          }.buttonStyle(.plain)
        }
      }
      // Every tile as tall as the tallest.
      .fixedSize(horizontal: false, vertical: true)
      .padding(.horizontal, 16)
    }
    // The strip runs to the edges of the screen.
    .padding(.horizontal, -16)
  }

  private func tile(_ cycle: HomeCycle) -> some View {
    let look = CycleLook.of(cycle.state.lowercased())
    return VStack(alignment: .leading, spacing: 6) {
      Image(systemName: look.icon).font(.title2).foregroundStyle(WFStyle.accent).accessibilityHidden(true)
      Text(td(cycle.title)).font(.caption.weight(.semibold)).foregroundStyle(.secondary)
      Text(td(cycle.state)).font(.title3.bold())
      HomeTimer(expiry: cycle.expiry).font(.footnote.weight(.semibold))
    }
    .lineLimit(1)
    .minimumScaleFactor(0.7)
    .padding(12)
    .frame(width: 128, alignment: .leading)
    .frame(maxHeight: .infinity)
    .background(Color(uiColor: .secondarySystemBackground))
    .clipShape(RoundedRectangle(cornerRadius: cardRadius))
    .accessibilityElement(children: .combine)
  }
}

struct HomeTraderCard: View {
  let trader: TraderSummary

  var body: some View {
    TimelineView(.periodic(from: .now, by: 30)) { context in
      let arrives = trader.arrives.flatMap(screenDate)
      let coming = arrives.map { $0 > context.date } ?? false
      let over = trader.expiry.flatMap(screenDate).map { $0 <= context.date } ?? true
      let phase = over ? "baroUnknown" : coming ? "baroComing" : "baroHere"
      VStack(alignment: .leading, spacing: 4) {
        Text(t(phase).uppercased()).font(.caption.weight(.black)).foregroundStyle(WFStyle.gold)
        Text("Baro Ki'Teer").font(.title2.weight(.black))
        if let location = trader.location { Text(location).font(.subheadline).opacity(0.85) }
        if !over {
          HStack(spacing: 6) {
            Text(t(coming ? "widgetBaroArrives" : "widgetBaroLeaves")).opacity(0.7)
            HomeTimer(expiry: coming ? trader.arrives : trader.expiry).fontWeight(.bold)
          }.font(.subheadline).padding(.top, 6)
        }
      }
    }
    .foregroundStyle(.white)
    .frame(maxWidth: .infinity, alignment: .leading)
    .padding(18)
    .background {
      ZStack {
        ThumbnailImage(url: URL(string: publicUrl(path: "sections/baro-ki-teer.png")), contentMode: .fill)
        LinearGradient(colors: [.black.opacity(0.85), .black.opacity(0.35)], startPoint: .leading, endPoint: .trailing)
      }
    }
    .clipShape(RoundedRectangle(cornerRadius: cardRadius))
    .overlay(RoundedRectangle(cornerRadius: cardRadius).strokeBorder(WFStyle.gold.opacity(0.35)))
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}

private func shardLook(_ shard: String?) -> (name: String, color: Color)? {
  switch shard {
  case "crimson": return ("Crimson Archon Shard", WFStyle.dynamic(light: 0xB02A36, dark: 0xF0606E))
  case "amber": return ("Amber Archon Shard", WFStyle.dynamic(light: 0x96690A, dark: 0xF0B83C))
  case "azure": return ("Azure Archon Shard", WFStyle.dynamic(light: 0x1F66B0, dark: 0x5FAEF5))
  default: return nil
  }
}

/// Several rows on one surface, so that a block of the Home screen reads as one thing.
struct HomeRows<Content: View>: View {
  @ViewBuilder let content: Content

  var body: some View {
    VStack(spacing: 0) { content }
      .background(Color(uiColor: .secondarySystemBackground))
      .clipShape(RoundedRectangle(cornerRadius: 16))
  }
}

/// The line between two rows, starting where their text starts: after the icons, or at the edge of rows without one.
struct HomeDivider: View {
  var leading: CGFloat = 66
  var body: some View { Divider().padding(.leading, leading) }
}

struct HomeRow<Icon: View, Trailing: View>: View {
  let title: String
  let detail: String
  var tint: Color = WFStyle.accent
  @ViewBuilder let icon: Icon
  @ViewBuilder let trailing: Trailing

  var body: some View {
    HStack(spacing: 12) {
      if Icon.self != EmptyView.self {
        icon
          .font(.body.weight(.semibold)).foregroundStyle(tint)
          .frame(width: 40, height: 40)
          .background(tint.opacity(0.14), in: RoundedRectangle(cornerRadius: 10))
          .accessibilityHidden(true)
      }
      VStack(alignment: .leading, spacing: 2) {
        Text(title).font(.subheadline.weight(.semibold))
        if !detail.isEmpty { Text(detail).font(.caption).foregroundStyle(.secondary).lineLimit(2) }
      }
      Spacer(minLength: 8)
      trailing.font(.footnote.weight(.semibold)).foregroundStyle(.secondary)
    }
    .multilineTextAlignment(.leading)
    .padding(.horizontal, 14).padding(.vertical, 12)
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}

extension HomeRow where Icon == EmptyView {
  init(title: String, detail: String, @ViewBuilder trailing: () -> Trailing) {
    self.init(title: title, detail: detail, icon: { EmptyView() }, trailing: trailing)
  }
}

/// The Sortie or the Archon Hunt in one row; the missions are on its own screen.
struct HomeHuntRow: View {
  let title: String
  let icon: String
  let hunt: HomeHunt

  var body: some View {
    let shard = shardLook(hunt.shard)
    HomeRow(
      title: title, detail: [hunt.boss, shard?.name ?? td(hunt.faction)].filter { !$0.isEmpty }.joined(separator: " · "),
      tint: shard?.color ?? WFStyle.accent
    ) {
      Image(systemName: icon)
    } trailing: {
      HomeTimer(expiry: hunt.expiry)
    }
  }
}

/// The shape of the Home screen while nothing of it has loaded yet.
struct HomeSkeleton: View {
  @Environment(\.accessibilityReduceMotion) private var reduceMotion
  @State private var dim = false

  var body: some View {
    VStack(alignment: .leading, spacing: 28) {
      VStack(alignment: .leading, spacing: 12) {
        bar(width: 110, height: 18)
        HStack(spacing: 10) {
          ForEach(0..<3, id: \.self) { _ in surface(height: 124).frame(width: 128) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .clipped()
      }
      VStack(alignment: .leading, spacing: 12) {
        bar(width: 90, height: 18)
        HomeRows {
          ForEach(0..<4, id: \.self) { index in
            if index > 0 { HomeDivider() }
            HStack(spacing: 12) {
              bar(width: 40, height: 40)
              VStack(alignment: .leading, spacing: 8) {
                bar(width: 120, height: 12)
                bar(width: 180, height: 10)
              }
              Spacer(minLength: 0)
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
          }
        }
      }
      surface(height: 132)
    }
    .opacity(dim ? 0.45 : 1)
    .onAppear {
      guard !reduceMotion else { return }
      withAnimation(.easeInOut(duration: 0.8).repeatForever(autoreverses: true)) { dim = true }
    }
    // VoiceOver hears the system's own "in progress" instead of empty shapes.
    .accessibilityRepresentation { ProgressView() }
  }

  private func bar(width: CGFloat, height: CGFloat) -> some View {
    RoundedRectangle(cornerRadius: min(height / 2, 10)).fill(Color.primary.opacity(0.1)).frame(width: width, height: height)
  }

  private func surface(height: CGFloat) -> some View {
    RoundedRectangle(cornerRadius: cardRadius).fill(Color(uiColor: .secondarySystemBackground)).frame(height: height)
  }
}
