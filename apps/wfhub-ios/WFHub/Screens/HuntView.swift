import SwiftUI

private func shardColor(_ shard: String?) -> Color {
  switch shard {
  case "crimson": return Color(red: 0.88, green: 0.27, blue: 0.30)
  case "amber": return Color(red: 0.94, green: 0.65, blue: 0.20)
  case "azure": return Color(red: 0.25, green: 0.60, blue: 0.94)
  default: return Color(red: 0.55, green: 0.56, blue: 0.58)
  }
}

private func shardName(_ shard: String) -> String { t("huntShard" + shard.capitalized) }

/// The Archon Hunt: this week's Archon and shard, the three missions and what to bring. Drawn inside the scroll view of `DataScreen`.
/// Android: `HuntScreen`.
struct HuntView: View {
  let value: [String: Any]
  /// The same text as the daily checklist, so a tick here is a tick there.
  @AppStorage("objectives") private var objectives = ""
  @State private var allRewards = false

  private var page: HuntPage? {
    guard let data = try? JSONSerialization.data(withJSONObject: value), let body = String(data: data, encoding: .utf8) else { return nil }
    return try? parseHunt(body: body, nowUnix: Int64(Date().timeIntervalSince1970))
  }

  var body: some View {
    if let page {
      let color = shardColor(page.archon?.shard)
      LazyVStack(alignment: .leading, spacing: 10) {
        header(page, color)
        if !page.ended { doneButton(color) }
        if page.archon != nil { rotation(page) }
        if !page.missions.isEmpty {
          title("huntMissions")
          missions(page.missions, color)
        }
        if let archon = page.archon {
          title("huntReward")
          shard(archon, color)
        }
        title("huntPrepare")
        preparation(page)
        title("huntBonus")
        bonus(page.rewards)
      }.padding(12)
    } else {
      ContentUnavailableView(t("noDataFound"), systemImage: "tray")
    }
  }

  private func title(_ key: String) -> some View {
    Text(t(key)).font(.headline).padding(.top, 10)
  }

  private func header(_ page: HuntPage, _ color: Color) -> some View {
    VStack(spacing: 8) {
      ShardGem(color: color).frame(width: 84, height: 108).shadow(color: color.opacity(0.7), radius: 22)
        .accessibilityHidden(true)
      Text([t("archonHunt"), page.faction].filter { !$0.isEmpty }.joined(separator: " · ").uppercased())
        .font(.caption.weight(.black)).foregroundStyle(color).padding(.top, 6)
      Text(page.boss).font(.system(size: 32, weight: .heavy)).multilineTextAlignment(.center)
      if let planet = page.missions.last?.planet, !planet.isEmpty {
        Text(td(planet)).font(.subheadline).foregroundStyle(.white.opacity(0.65))
      }
      if page.ended {
        Text(t("huntEnded")).font(.footnote).foregroundStyle(.white.opacity(0.75)).multilineTextAlignment(.center)
      } else if let expiry = page.expiry, let date = screenDate(expiry), date > .now {
        HStack(spacing: 6) {
          Image(systemName: "clock")
          Text(t("huntResetsIn"))
          // A week is too long for a clock: days, hours and minutes, as the checklist shows them.
          TimelineView(.periodic(from: .now, by: 30)) { context in
            Text(countdown(expiry: expiry, nowUnix: Int64(context.date.timeIntervalSince1970)) ?? "").fontWeight(.bold).monospacedDigit()
          }
        }
        .font(.subheadline)
        .padding(.horizontal, 14).padding(.vertical, 8)
        .background(.white.opacity(0.1), in: Capsule())
        .padding(.top, 4)
      }
    }
    .foregroundStyle(.white)
    .frame(maxWidth: .infinity)
    .padding(.horizontal, 16).padding(.vertical, 22)
    .background {
      ZStack {
        Color(red: 0.06, green: 0.06, blue: 0.08)
        RadialGradient(colors: [color.opacity(0.45), .clear], center: .top, startRadius: 0, endRadius: 300)
      }
    }
    .clipShape(RoundedRectangle(cornerRadius: 12))
    .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(color.opacity(0.45), lineWidth: 1.5))
  }

  private func doneButton(_ color: Color) -> some View {
    let now = Int64(Date().timeIntervalSince1970)
    let done = objectiveList(stored: objectives, language: currentLanguageCode(), nowUnix: now)
      .items.first { $0.id == "archonHunt" }?.done ?? false
    return Button {
      objectives = objectiveSetDone(stored: objectives, id: "archonHunt", done: !done, nowUnix: now)
    } label: {
      Label(t(done ? "huntDone" : "huntMarkDone"), systemImage: done ? "checkmark.circle.fill" : "circle")
        .font(.subheadline.weight(.semibold))
        .frame(maxWidth: .infinity).padding(.vertical, 13)
        .background(done ? color.opacity(0.18) : Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
        .foregroundStyle(done ? color : Color.primary)
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(done ? .isSelected : [])
  }

  private func rotation(_ page: HuntPage) -> some View {
    VStack(alignment: .leading, spacing: 10) {
      title("huntRotation")
      HStack(spacing: 8) {
        ForEach(page.rotation, id: \.name) { archon in
          let now = archon.name == page.archon?.name
          let color = shardColor(archon.shard)
          VStack(spacing: 6) {
            ShardGem(color: color).frame(width: 24, height: 31)
            Text(archon.name.replacingOccurrences(of: "Archon ", with: "")).font(.subheadline.weight(.bold))
            Text(now ? t("huntThisWeek") : (archon.name == page.next?.name ? t("huntNextWeek") : " "))
              .font(.caption2.weight(.semibold)).foregroundStyle(now ? color : Color.secondary)
              .lineLimit(1).minimumScaleFactor(0.7)
          }
          .frame(maxWidth: .infinity).padding(.vertical, 12).padding(.horizontal, 4)
          .background(now ? color.opacity(0.16) : Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
          .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(now ? color.opacity(0.6) : .clear, lineWidth: 1.5))
          .opacity(now ? 1 : 0.7)
          .accessibilityElement(children: .combine)
        }
      }
    }
  }

  /// The three missions as steps on one line; the Archon's is filled with the shard colour.
  private func missions(_ missions: [HuntMission], _ color: Color) -> some View {
    WFCard {
      VStack(spacing: 0) {
        ForEach(Array(missions.enumerated()), id: \.offset) { index, mission in
          HStack(alignment: .top, spacing: 12) {
            VStack(spacing: 0) {
              Text("\(index + 1)").font(.subheadline.bold())
                .foregroundStyle(mission.isBoss ? Color.black : color)
                .frame(width: 32, height: 32)
                .background(mission.isBoss ? color : color.opacity(0.16), in: Circle())
              if index < missions.count - 1 {
                Rectangle().fill(color.opacity(0.3)).frame(width: 2).frame(maxHeight: .infinity)
              }
            }
            VStack(alignment: .leading, spacing: 3) {
              if mission.isBoss { Text(t("huntShowdown").uppercased()).font(.caption2.weight(.black)).foregroundStyle(color) }
              Text(td(mission.missionType)).font(.headline)
              Text([mission.node, td(mission.planet)].filter { !$0.isEmpty }.joined(separator: " · "))
                .font(.footnote).foregroundStyle(.secondary)
            }
            Spacer(minLength: 8)
            if !mission.level.isEmpty {
              Text(tf("alertLevel", mission.level)).font(.caption.weight(.semibold).monospacedDigit()).foregroundStyle(.secondary)
                .padding(.top, 8)
            }
          }
          .padding(.bottom, index < missions.count - 1 ? 18 : 0)
          .fixedSize(horizontal: false, vertical: true)
          .accessibilityElement(children: .combine)
        }
      }
    }
  }

  private func shard(_ archon: HuntArchon, _ color: Color) -> some View {
    WFCard {
      VStack(alignment: .leading, spacing: 12) {
        HStack(spacing: 12) {
          ShardGem(color: color).frame(width: 26, height: 34)
            .frame(width: 48, height: 48).background(color.opacity(0.18), in: RoundedRectangle(cornerRadius: 12))
            .accessibilityHidden(true)
          VStack(alignment: .leading, spacing: 3) {
            Text(shardName(archon.shard)).font(.headline).fixedSize(horizontal: false, vertical: true)
            Text(t("huntGuaranteed")).font(.footnote).foregroundStyle(.secondary)
          }
        }
        HStack {
          Text(t("huntTauforged")).font(.subheadline.weight(.semibold))
          Spacer()
          Text(0.2, format: .percent).font(.subheadline.bold()).foregroundStyle(color)
        }
        ProgressView(value: 0.2).tint(color).accessibilityHidden(true)
        Text(t("huntTauforgedNote")).font(.footnote).foregroundStyle(.secondary)
      }
    }
  }

  private func preparation(_ page: HuntPage) -> some View {
    WFCard {
      VStack(alignment: .leading, spacing: 12) {
        damage("huntWeak", page.weak, .green, "arrow.up")
        damage("huntResists", page.resists, .red, "shield.fill")
        Divider()
        rule("lock.open.fill", "huntRuleUnlock")
        rule("star.fill", "huntRuleRank")
        rule("heart.slash.fill", "huntRuleRevive")
        rule("person.2.slash.fill", "huntRuleSummons")
        rule("bolt.shield.fill", "huntRuleEnemies")
      }
    }
  }

  private func damage(_ key: String, _ types: [String], _ color: Color, _ icon: String) -> some View {
    HStack(spacing: 8) {
      Text(t(key)).font(.subheadline).foregroundStyle(.secondary)
      Spacer(minLength: 0)
      ForEach(types, id: \.self) { type in
        Label(td(type), systemImage: icon)
          .font(.caption.weight(.bold)).foregroundStyle(color)
          .padding(.horizontal, 10).padding(.vertical, 6)
          .background(color.opacity(0.14), in: Capsule())
      }
    }
  }

  private func rule(_ icon: String, _ key: String) -> some View {
    HStack(spacing: 10) {
      Image(systemName: icon).foregroundStyle(.secondary).frame(width: 22).accessibilityHidden(true)
      Text(t(key)).font(.subheadline).fixedSize(horizontal: false, vertical: true)
    }
  }

  private func bonus(_ rewards: [HuntReward]) -> some View {
    WFCard {
      VStack(spacing: 10) {
        ForEach(Array((allRewards ? rewards : Array(rewards.prefix(5))).enumerated()), id: \.offset) { _, reward in
          HStack {
            Text(reward.name).font(.subheadline)
            Spacer(minLength: 8)
            Text(reward.chance / 100, format: .percent.precision(.fractionLength(0...2)))
              .font(.subheadline.weight(.semibold).monospacedDigit()).foregroundStyle(.secondary)
          }
        }
        Button(t(allRewards ? "huntShowLess" : "huntShowAll")) { allRewards.toggle() }
          .font(.subheadline.weight(.semibold)).tint(WFStyle.accent).padding(.top, 4)
      }
    }
  }
}

/// A cut crystal in the shard's colour: six facets around the axis, lit from the left.
private struct ShardGem: View {
  let color: Color
  var body: some View {
    Canvas { context, size in
      func point(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: x * size.width, y: y * size.height) }
      let top = point(0.5, 0), bottom = point(0.5, 1)
      let upperLeft = point(0.06, 0.3), upperRight = point(0.94, 0.3)
      let lowerLeft = point(0.18, 0.72), lowerRight = point(0.82, 0.72)
      let upper = point(0.5, 0.38), lower = point(0.5, 0.68)
      // The outline, then light and shade over it: a positive number is white, a negative one black.
      let facets: [([CGPoint], Double)] = [
        ([top, upper, upperLeft], 0.4), ([top, upperRight, upper], 0.15),
        ([upperLeft, upper, lower, lowerLeft], 0.1), ([upper, upperRight, lowerRight, lower], -0.22),
        ([lowerLeft, lower, bottom], -0.15), ([lower, lowerRight, bottom], -0.42),
      ]
      for (corners, light) in facets {
        var path = Path()
        path.addLines(corners)
        path.closeSubpath()
        context.fill(path, with: .color(color))
        context.fill(path, with: .color(light > 0 ? Color.white.opacity(light) : Color.black.opacity(-light)))
      }
    }
  }
}
