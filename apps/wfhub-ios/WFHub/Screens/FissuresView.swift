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
  let activation: Date?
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
    activation = (item["activation"] as? String).flatMap(screenDate)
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

      ScrollView(.horizontal, showsIndicators: false) {
        HStack(spacing: 8) {
          chip(t("all"), count: inMission.count, color: WFStyle.accent, selected: tier == nil) { tier = nil }
          ForEach(fissureTiers, id: \.self) { name in
            let count = inMission.filter { $0.tier == name }.count
            chip(td(name.uppercased()), count: count, color: tierColor(name), selected: tier == name) {
              tier = tier == name ? nil : name
            }
            .opacity(count == 0 && tier != name ? 0.4 : 1)
          }
        }.padding(.horizontal, 12)
      }

      Menu {
        Picker(t("missionType"), selection: $mission) {
          Text(t("allMissions")).tag(String?.none)
          ForEach(missions, id: \.self) { Text(td($0)).tag(String?.some($0)) }
        }
      } label: {
        HStack {
          Image(systemName: "scope")
          Text(activeMission.map(td) ?? t("allMissions"))
          Spacer()
          Image(systemName: "chevron.up.chevron.down").font(.caption)
        }
        .font(.subheadline.weight(.medium))
        .foregroundStyle(activeMission == nil ? Color.primary : WFStyle.accent)
        .padding(.horizontal, 12).frame(minHeight: 40)
        .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 10))
      }
      .padding(.horizontal, 12)
    }
    .padding(.vertical, 10)
    .background(.bar)
  }

  private func chip(_ title: String, count: Int, color: Color, selected: Bool, action: @escaping () -> Void) -> some View {
    Button(action: action) {
      HStack(spacing: 6) {
        Text(title)
        Text("\(count)").monospacedDigit().opacity(0.65)
      }
      .font(.subheadline.weight(.semibold))
      .padding(.horizontal, 14).frame(minHeight: 36)
      .background(selected ? color.opacity(0.2) : Color(uiColor: .secondarySystemBackground), in: Capsule())
      .overlay(Capsule().strokeBorder(selected ? color : .clear, lineWidth: 1.5))
      .foregroundStyle(selected ? color : Color.primary)
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(selected ? .isSelected : [])
  }
}

private struct FissureCard: View {
  let fissure: Fissure

  var body: some View {
    let color = tierColor(fissure.tier)
    VStack(alignment: .leading, spacing: 10) {
      HStack(alignment: .top, spacing: 12) {
        VStack(alignment: .leading, spacing: 4) {
          Text(td(fissure.mission)).font(.headline)
          Text(fissure.node).font(.subheadline).foregroundStyle(.secondary)
        }
        Spacer(minLength: 0)
        if let expiry = fissure.expiry {
          Text(expiry, style: .timer)
            .font(.title3.weight(.semibold).monospacedDigit())
            .multilineTextAlignment(.trailing)
            .frame(maxWidth: 110, alignment: .trailing)
        }
      }
      HStack(spacing: 6) {
        tag(td(fissure.tier.uppercased()), color: color)
        if let enemy = fissure.enemy { tag(td(enemy), color: .secondary) }
        if fissure.isHard { tag(t("steelPath"), color: WFStyle.accent, icon: "shield.fill") }
      }
      if let activation = fissure.activation, let expiry = fissure.expiry, activation < expiry {
        ProgressView(timerInterval: activation...expiry, countsDown: false) {
          EmptyView()
        } currentValueLabel: {
          EmptyView()
        }
        .tint(color)
        .accessibilityHidden(true)
      }
    }
    .padding(14)
    .padding(.leading, 4)
    .frame(maxWidth: .infinity, alignment: .leading)
    .background(Color(uiColor: .secondarySystemBackground))
    .overlay(alignment: .leading) { color.frame(width: 4) }
    .clipShape(RoundedRectangle(cornerRadius: 12))
    .accessibilityElement(children: .combine)
  }

  private func tag(_ text: String, color: Color, icon: String? = nil) -> some View {
    HStack(spacing: 4) {
      if let icon { Image(systemName: icon) }
      Text(text).lineLimit(1)
    }
    .font(.caption.weight(.semibold))
    .foregroundStyle(color)
    .padding(.horizontal, 8).padding(.vertical, 4)
    .background(color.opacity(0.14), in: Capsule())
  }
}
