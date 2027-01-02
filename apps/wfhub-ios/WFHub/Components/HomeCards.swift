import SwiftUI

// The pieces of the Home screen. Android: `HomeCards.kt`.

private let cardRadius: CGFloat = 12

/// A live time left: seconds tick below a day, above it days and hours are enough.
struct HomeTimer: View {
  let expiry: String?

  var body: some View {
    TimelineView(.periodic(from: .now, by: 30)) { context in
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

  init(title: String, @ViewBuilder destination: @escaping () -> Destination) {
    self.title = title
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
    .padding(.top, 12)
  }
}

extension HomeSectionHeader where Destination == EmptyView {
  init(title: String) {
    self.title = title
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
    .frame(height: 110)
    .clipShape(RoundedRectangle(cornerRadius: cardRadius))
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

/// The Sortie or the Archon Hunt: who, and the three missions in order.
struct HomeHuntCard: View {
  let title: String
  let hunt: HomeHunt

  var body: some View {
    let shard = shardLook(hunt.shard)
    let color = shard?.color ?? WFStyle.accent
    WFCard {
      VStack(alignment: .leading, spacing: 12) {
        HStack(alignment: .top) {
          VStack(alignment: .leading, spacing: 2) {
            Text(title.uppercased()).font(.caption.weight(.black)).foregroundStyle(color)
            Text(hunt.boss).font(.headline)
            if !hunt.faction.isEmpty { Text(td(hunt.faction)).font(.caption).foregroundStyle(.secondary) }
          }
          Spacer(minLength: 8)
          HomeTimer(expiry: hunt.expiry).font(.footnote.weight(.bold)).foregroundStyle(.secondary)
        }
        ForEach(Array(hunt.steps.enumerated()), id: \.offset) { index, step in
          HStack(alignment: .top, spacing: 10) {
            Text("\(index + 1)").font(.caption.bold().monospacedDigit()).foregroundStyle(color)
              .frame(width: 22, height: 22).background(color.opacity(0.16), in: Circle())
            VStack(alignment: .leading, spacing: 1) {
              Text(td(step.missionType)).font(.subheadline.weight(.semibold))
              Text([step.node, step.modifier].compactMap { $0 }.joined(separator: " · ")).font(.caption).foregroundStyle(.secondary)
            }
          }
        }
        if let shard {
          Label(shard.name, systemImage: "diamond.fill").font(.caption.weight(.bold)).foregroundStyle(shard.color)
            .padding(.horizontal, 10).padding(.vertical, 6).background(shard.color.opacity(0.14), in: Capsule())
        }
      }
    }
    .overlay(RoundedRectangle(cornerRadius: cardRadius).strokeBorder(color.opacity(0.35)))
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}

struct HomeHonorCard: View {
  let honor: HomeHonor

  var body: some View {
    WFCard {
      HStack(spacing: 12) {
        Image(systemName: "shield.fill").font(.title3).foregroundStyle(WFStyle.accent)
          .frame(width: 44, height: 44).background(WFStyle.accent.opacity(0.16), in: RoundedRectangle(cornerRadius: cardRadius))
          .accessibilityHidden(true)
        VStack(alignment: .leading, spacing: 2) {
          Text(t("homeTeshin")).font(.caption).foregroundStyle(.secondary)
          Text(honor.reward).font(.subheadline.weight(.bold))
          // Steel Essence is what Teshin takes.
          Text("\(honor.cost) Steel Essence").font(.caption).foregroundStyle(WFStyle.accent)
        }
        Spacer(minLength: 8)
        HomeTimer(expiry: honor.expiry).font(.footnote.weight(.bold)).foregroundStyle(.secondary)
      }
    }
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}

/// How many fissures are open for each relic tier, on the normal star chart or on the Steel Path.
struct HomeFissureGrid<Destination: View>: View {
  let fissures: [HomeFissure]
  @ViewBuilder let destination: () -> Destination
  /// The same preference as the Fissures screen, so that it opens on what was looked at here.
  @AppStorage("fissureMode") private var mode = "normal"

  var body: some View {
    let hard = mode == "steelPath"
    VStack(spacing: 10) {
      Picker(t("fissures"), selection: Binding(get: { hard ? "steelPath" : "normal" }, set: { mode = $0 })) {
        Text(t("normal")).tag("normal")
        Text(t("steelPath")).tag("steelPath")
      }.pickerStyle(.segmented)
      TimelineView(.periodic(from: .now, by: 30)) { context in
        let tally = fissureTally(fissures: fissures, hard: hard, nowUnix: Int64(context.date.timeIntervalSince1970))
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
          ForEach(tally, id: \.tier) { item in
            NavigationLink {
              destination()
            } label: {
              VStack(spacing: 2) {
                Text("\(item.count)").font(.title2.weight(.black).monospacedDigit())
                Text(td(item.tier.uppercased())).font(.caption.weight(.semibold)).foregroundStyle(WFStyle.accent)
              }
              .frame(maxWidth: .infinity).padding(.vertical, 10)
              .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: cardRadius))
              .opacity(item.count == 0 ? 0.45 : 1)
              .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .combine)
          }
        }
      }
    }
  }
}

struct HomeCircuitCard: View {
  let circuit: HomeCircuit

  var body: some View {
    WFCard {
      VStack(alignment: .leading, spacing: 12) {
        if !circuit.warframes.isEmpty { row(t("warframes"), circuit.warframes, icon: "figure.martial.arts") }
        if !circuit.weapons.isEmpty { row("Incarnon · \(t("steelPath"))", circuit.weapons, icon: "shield.fill") }
      }
    }
  }

  private func row(_ title: String, _ names: [String], icon: String) -> some View {
    VStack(alignment: .leading, spacing: 6) {
      Label(title, systemImage: icon).font(.caption.weight(.bold)).foregroundStyle(WFStyle.accent)
      Text(names.joined(separator: " · ")).font(.subheadline.weight(.medium))
    }
    .accessibilityElement(children: .combine)
  }
}

struct HomeEventCard: View {
  let event: EventCard

  var body: some View {
    WFCard {
      VStack(alignment: .leading, spacing: 8) {
        HStack(alignment: .top) {
          Text(event.title).font(.headline).lineLimit(2)
          Spacer(minLength: 8)
          HomeTimer(expiry: event.expiry).font(.footnote.weight(.bold)).foregroundStyle(.secondary)
        }
        Text(event.node).font(.subheadline).foregroundStyle(.secondary)
        if let progress = event.progress {
          HStack(spacing: 8) {
            ProgressView(value: min(max(progress, 0), 100), total: 100).tint(WFStyle.accent)
            Text(String(format: "%.0f%%", progress)).font(.caption.bold().monospacedDigit())
          }
        }
      }
    }
    .accessibilityElement(children: .combine)
  }
}

struct HomeNightwaveCard: View {
  let nightwave: NightwaveSummary

  var body: some View {
    WFCard {
      HStack(spacing: 12) {
        Image(systemName: "dot.radiowaves.left.and.right").font(.title3).foregroundStyle(WFStyle.accent)
          .frame(width: 44, height: 44).background(WFStyle.accent.opacity(0.16), in: RoundedRectangle(cornerRadius: cardRadius))
          .accessibilityHidden(true)
        VStack(alignment: .leading, spacing: 2) {
          Text(t("nightwave")).font(.headline)
          Text(tf("seasonNumber", Int(nightwave.season ?? 0))).font(.caption).foregroundStyle(.secondary)
        }
        Spacer(minLength: 8)
        HomeTimer(expiry: nightwave.expiry).font(.footnote.weight(.bold)).foregroundStyle(.secondary)
        Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.secondary)
      }
    }
    .padding(.top, 12)
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}

struct HomeNewsCarousel: View {
  let news: [NewsCard]

  var body: some View {
    ScrollView(.horizontal, showsIndicators: false) {
      HStack(alignment: .top, spacing: 12) {
        ForEach(Array(news.enumerated()), id: \.offset) { _, item in
          if let link = item.link, let url = URL(string: link) {
            Link(destination: url) { card(item) }.buttonStyle(.plain)
          } else {
            card(item)
          }
        }
      }.padding(.horizontal, 16)
    }
    .padding(.horizontal, -16)
  }

  private func card(_ item: NewsCard) -> some View {
    VStack(alignment: .leading, spacing: 6) {
      ThumbnailImage(url: item.image.flatMap(URL.init(string:)), contentMode: .fill, maxPixelSize: 800)
        .frame(width: 250, height: 132)
        .clipShape(RoundedRectangle(cornerRadius: cardRadius))
      Text(item.title).font(.subheadline.weight(.bold)).lineLimit(2).multilineTextAlignment(.leading)
      if let date = item.date.flatMap(screenDate) {
        Text(date, format: .dateTime.day().month().year()).font(.caption).foregroundStyle(.secondary)
      }
    }
    .frame(width: 250, alignment: .leading)
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}

/// A small way into a Codex category: four of them share a row on the narrowest phone.
struct HomeCodexTile: View {
  let category: String

  var body: some View {
    VStack(spacing: 4) {
      ThumbnailImage(url: URL(string: categoryImageUrl(category: category)), maxPixelSize: 300)
        .frame(height: 56).frame(maxWidth: .infinity)
      Text(t(category)).font(.caption.weight(.bold)).foregroundStyle(.white).lineLimit(1).minimumScaleFactor(0.6)
    }
    .padding(8)
    .frame(maxWidth: .infinity)
    .background(WFStyle.artwork)
    .clipShape(RoundedRectangle(cornerRadius: cardRadius))
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}
