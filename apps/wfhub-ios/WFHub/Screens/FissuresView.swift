import SwiftUI

private struct Fissure: Identifiable {
  enum Mode: String, CaseIterable {
    case normal, steelPath, voidStorm
  }

  let id: String
  let node: String
  let mission: String
  let enemy: String?
  let tier: String
  let isHard: Bool
  let mode: Mode
  let expiry: Date?

  init(_ item: [String: Any], index: Int) {
    let node = item["node"] as? String ?? item["nodeKey"] as? String ?? "–"
    let isHard = item["isHard"] as? Bool ?? false
    id = item["id"] as? String ?? "\(index)-\(node)"
    self.node = node
    mission = item["missionType"] as? String ?? "–"
    // Some answers repeat the node where the faction belongs.
    enemy = (item["enemy"] as? String).flatMap { $0.isEmpty || $0 == node ? nil : $0 }
    tier = item["tier"] as? String ?? ""
    self.isHard = isHard
    mode = item["isStorm"] as? Bool == true ? .voidStorm : isHard ? .steelPath : .normal
    expiry = (item["expiry"] as? String).flatMap(screenDate)
  }
}

private let fissureTiers = ["Lith", "Meso", "Neo", "Axi", "Requiem", "Omnia"]

private func tierColor(_ tier: String) -> Color {
  switch tier.lowercased() {
  case "lith": return WFStyle.dynamic(light: 0x8C5A32, dark: 0xD19A6E)
  case "meso": return WFStyle.dynamic(light: 0x1F7A6B, dark: 0x5FCBB8)
  case "neo": return WFStyle.dynamic(light: 0x3D6492, dark: 0x8FB8EA)
  case "axi": return WFStyle.dynamic(light: 0x8A6A0A, dark: 0xE5C457)
  case "requiem": return WFStyle.dynamic(light: 0xA32F3A, dark: 0xF0747F)
  case "omnia": return WFStyle.dynamic(light: 0x6C45A8, dark: 0xBC98F5)
  default: return .secondary
  }
}

struct FissuresView: View {
  let items: [[String: Any]]
  let refresh: () async -> Void
  @AppStorage("fissureMode") private var mode = Fissure.Mode.normal
  @State private var tier: String?
  @State private var mission: String?

  var body: some View {
    // Redrawn on its own so that a fissure leaves the list soon after it closes.
    TimelineView(.periodic(from: .now, by: 15)) { context in
      content(now: context.date)
    }
  }

  private func content(now: Date) -> some View {
    let open = items.enumerated().map { Fissure($0.element, index: $0.offset) }.filter { $0.expiry.map { $0 > now } ?? true }
    let inMode = open.filter { $0.mode == mode }
    let missions = Set(inMode.map(\.mission)).sorted { td($0).localizedCompare(td($1)) == .orderedAscending }
    // A mission type that this mode does not have right now does not filter anything.
    let activeMission = mission.flatMap { missions.contains($0) ? $0 : nil }
    let inMission = inMode.filter { activeMission == nil || $0.mission == activeMission }
    let shown = inMission.filter { tier == nil || $0.tier.caseInsensitiveCompare(tier ?? "") == .orderedSame }
      .sorted { ($0.expiry ?? .distantFuture) < ($1.expiry ?? .distantFuture) }

    return VStack(spacing: 0) {
      filters(open: open, inMission: inMission, missions: missions, activeMission: activeMission)
      ScrollView {
        if shown.isEmpty {
          ContentUnavailableView {
            Label(t("noMatchingFissures"), systemImage: "line.3.horizontal.decrease.circle")
          } actions: {
            if tier != nil || activeMission != nil {
              Button(t("resetFilters")) {
                tier = nil
                mission = nil
              }.buttonStyle(.bordered)
            }
          }.padding(.top, 40)
        } else {
          LazyVStack(alignment: .leading, spacing: 10) {
            ForEach(groups(shown), id: \.tier) { group in
              HStack(spacing: 8) {
                Circle().fill(tierColor(group.tier)).frame(width: 8, height: 8)
                Text(td(group.tier.uppercased())).font(.footnote.weight(.bold))
                Text("\(group.fissures.count)").font(.footnote.monospacedDigit()).foregroundStyle(.secondary)
              }
              .padding(.top, 6)
              .accessibilityElement(children: .combine)
              .accessibilityAddTraits(.isHeader)
              ForEach(group.fissures) { FissureCard(fissure: $0) }
            }
          }.padding(12)
        }
      }
      .refreshable { await refresh() }
    }
  }

  /// In the order of the relic tiers; a tier the app does not know yet comes last.
  private func groups(_ fissures: [Fissure]) -> [(tier: String, fissures: [Fissure])] {
    let byTier = Dictionary(grouping: fissures, by: \.tier)
    let unknown = byTier.keys.filter { !fissureTiers.contains($0) }.sorted()
    return (fissureTiers + unknown).compactMap { name in byTier[name].map { (name, $0) } }
  }

  private func filters(open: [Fissure], inMission: [Fissure], missions: [String], activeMission: String?) -> some View {
    VStack(spacing: 10) {
      Picker(t("fissures"), selection: $mode) {
        ForEach(Fissure.Mode.allCases, id: \.self) { value in
          Text("\(t(value.rawValue)) (\(open.filter { $0.mode == value }.count))").tag(value)
        }
      }
      .pickerStyle(.segmented)
      .padding(.horizontal, 12)

      // Every tier that is open fits on one line, next to the mission filter.
      HStack(spacing: 5) {
        ForEach(fissureTiers, id: \.self) { name in
          let count = inMission.filter { $0.tier == name }.count
          // A selected tier stays even when empty, so that it can be tapped off.
          if count > 0 || tier == name {
            tierButton(name, count: count)
          }
        }
        Spacer(minLength: 0)
        missionMenu(missions: missions, activeMission: activeMission)
      }
      .padding(.horizontal, 12)
    }
    .padding(.vertical, 10)
    .background(.bar)
  }

  /// A second tap on the selected tier shows all tiers again.
  private func tierButton(_ name: String, count: Int) -> some View {
    let selected = tier == name
    let color = tierColor(name)
    return Button {
      tier = selected ? nil : name
    } label: {
      VStack(spacing: 2) {
        Text(td(name.uppercased())).font(.caption2.weight(.bold)).foregroundStyle(color)
        Text("\(count)").font(.subheadline.weight(.semibold).monospacedDigit())
      }
      .lineLimit(1)
      .minimumScaleFactor(0.6)
      .padding(.horizontal, 2)
      .frame(maxWidth: .infinity, minHeight: 46)
      .background(selected ? color.opacity(0.2) : Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 10))
      .overlay(RoundedRectangle(cornerRadius: 10).strokeBorder(selected ? color : .clear, lineWidth: 1.5))
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(selected ? .isSelected : [])
  }

  private func missionMenu(missions: [String], activeMission: String?) -> some View {
    Menu {
      Picker(t("missionType"), selection: $mission) {
        Text(t("allMissions")).tag(String?.none)
        ForEach(missions, id: \.self) { Text(td($0)).tag(String?.some($0)) }
      }
    } label: {
      Image(systemName: "scope")
        .font(.title3)
        .foregroundStyle(activeMission == nil ? Color.primary : WFStyle.accent)
        .frame(width: 42, height: 46)
        .background(
          activeMission == nil ? Color(uiColor: .secondarySystemBackground) : WFStyle.accent.opacity(0.2),
          in: RoundedRectangle(cornerRadius: 10))
    }
    .accessibilityLabel(t("missionType"))
    .accessibilityValue(activeMission.map(td) ?? t("allMissions"))
  }
}

private struct FissureCard: View {
  let fissure: Fissure

  var body: some View {
    let color = tierColor(fissure.tier)
    // The tier is in the group header and Steel Path in the picker; only a hard void storm has to say so.
    let facts = [fissure.node, fissure.enemy.map(td), fissure.isHard && fissure.mode == .voidStorm ? t("steelPath") : nil]
    WFCard {
      HStack(spacing: 12) {
        Image(systemName: "bolt.fill")
          .font(.title3).foregroundStyle(color)
          .frame(width: 40, height: 40)
          .background(color.opacity(0.14), in: RoundedRectangle(cornerRadius: 9, style: .continuous))
          .accessibilityHidden(true)
        VStack(alignment: .leading, spacing: 4) {
          Text(td(fissure.mission)).font(.headline)
          Text(facts.compactMap { $0 }.joined(separator: " · ")).font(.subheadline).foregroundStyle(.secondary)
        }
        Spacer(minLength: 0)
        if let expiry = fissure.expiry { TimerPill(date: expiry) }
      }
    }
    .accessibilityElement(children: .combine)
  }
}
