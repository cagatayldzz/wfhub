import Foundation

/// The parts of the Home screen that can be moved and hidden, in their default order. The header, the banners and the notices
/// about loading stay where they are. Android: `HomeBlock`.
enum HomeBlock: String, CaseIterable, Identifiable {
  case worlds, today, mastery, trader, alerts, events, news

  var id: String { rawValue }

  var title: String {
    switch self {
    case .worlds: return t("homeWorlds")
    case .today: return t("homeToday")
    case .mastery: return t("masteryRankChecklist")
    case .trader: return "Baro Ki'Teer"
    case .alerts: return t("alerts")
    case .events: return t("events")
    case .news: return t("news")
    }
  }
}

/// The chosen order and visibility, stored as `worlds,today,-mastery,…` (a leading `-` hides). Empty is the default.
struct HomeLayout {
  static let storageKey = "homeLayout"

  var order: [HomeBlock]
  var hidden: Set<HomeBlock>

  var visible: [HomeBlock] { order.filter { !hidden.contains($0) } }

  init(stored: String) {
    var order: [HomeBlock] = []
    var hidden: Set<HomeBlock> = []
    for entry in stored.split(separator: ",") {
      let isHidden = entry.hasPrefix("-")
      guard let block = HomeBlock(rawValue: String(isHidden ? entry.dropFirst() : entry)), !order.contains(block) else { continue }
      order.append(block)
      if isHidden { hidden.insert(block) }
    }
    // A part that is not in the stored layout (added by an update) goes after its neighbour of the default order.
    for (index, block) in HomeBlock.allCases.enumerated() where !order.contains(block) {
      let previous = HomeBlock.allCases.prefix(index).last { order.contains($0) }
      order.insert(block, at: previous.flatMap { order.firstIndex(of: $0) }.map { $0 + 1 } ?? 0)
    }
    self.order = order
    self.hidden = hidden
  }

  var stored: String { order.map { (hidden.contains($0) ? "-" : "") + $0.rawValue }.joined(separator: ",") }
}
