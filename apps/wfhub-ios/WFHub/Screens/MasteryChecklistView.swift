import SwiftUI

extension MasteryEntry: Identifiable {}

private struct MasteryMark: Codable {
  var completed: Bool
  var modified: TimeInterval
}

@MainActor private final class MasteryStore: ObservableObject {
  @Published private(set) var marks: [String: MasteryMark] = [:]
  private let localKey = "mastery.warframes.marks.v1"
  private let prefix = "mastery.warframe.v1."
  private let cloud = NSUbiquitousKeyValueStore.default
  private let groupPrefix = "mastery.group.v1."
  private var observer: NSObjectProtocol?

  init() {
    if let data = UserDefaults.standard.data(forKey: localKey),
      let saved = try? JSONDecoder().decode([String: MasteryMark].self, from: data)
    {
      marks = saved
    }
    observer = NotificationCenter.default.addObserver(forName: NSUbiquitousKeyValueStore.didChangeExternallyNotification, object: cloud, queue: .main)
    { [weak self] _ in
      Task { @MainActor in self?.mergeCloud() }
    }
    cloud.synchronize()
    mergeCloud()
  }

  deinit { if let observer { NotificationCenter.default.removeObserver(observer) } }

  var completed: [String] { marks.filter(\.value.completed).map(\.key) }

  func toggle(_ id: String) {
    marks[id] = MasteryMark(completed: !(marks[id]?.completed ?? false), modified: Date().timeIntervalSince1970)
    saveLocal()
    writeGroup(masteryMarkCategory(id: id))
    cloud.synchronize()
  }

  /// Merges remote marks into local state, then writes one KVS key per category.
  /// Pre-grouping builds stored one key per item for warframes/primary/secondary/melee; those are
  /// migrated into the group keys and removed so the 1024-key KVS limit is never approached.
  private func mergeCloud() {
    let all = cloud.dictionaryRepresentation
    for (key, value) in all where key.hasPrefix(groupPrefix) {
      guard let data = value as? Data, let remote = try? JSONDecoder().decode([String: MasteryMark].self, from: data) else { continue }
      for (id, mark) in remote where marks[id] == nil || marks[id]!.modified < mark.modified { marks[id] = mark }
    }
    var legacyKeys: [String] = []
    for (key, value) in all where key.hasPrefix(prefix) {
      legacyKeys.append(key)
      guard let data = value as? Data, let remote = try? JSONDecoder().decode(MasteryMark.self, from: data) else { continue }
      let id = String(key.dropFirst(prefix.count))
      if let local = marks[id], local.modified >= remote.modified { continue }
      marks[id] = remote
    }
    saveLocal()
    for group in Set(marks.keys.map { masteryMarkCategory(id: $0) }) { writeGroup(group) }
    for key in legacyKeys { cloud.removeObject(forKey: key) }
  }

  private func saveLocal() {
    if let data = try? JSONEncoder().encode(marks) { UserDefaults.standard.set(data, forKey: localKey) }
  }

  private func writeGroup(_ group: String) {
    let local = marks.filter { masteryMarkCategory(id: $0.key) == group }
    let encoder = JSONEncoder()
    encoder.outputFormatting = .sortedKeys  // stable bytes, so an unchanged group is never rewritten (avoids sync ping-pong)
    guard let data = try? encoder.encode(local), cloud.data(forKey: groupPrefix + group) != data else { return }
    cloud.set(data, forKey: groupPrefix + group)
  }
}

struct MasteryChecklistView: View {
  @StateObject private var store = MasteryStore()
  @AppStorage("mastery.snapshot.updated") private var updatedAt = ""
  var body: some View {
    ScrollView {
      VStack(spacing: 12) {
        if !updatedAt.isEmpty {
          HStack {
            Text(t("checklistUpdated")); Spacer(); Text(updatedAt).monospacedDigit()
          }
          .font(.caption).foregroundStyle(.secondary).padding(.horizontal, 4)
        }
        ForEach(masteryCategories(), id: \.key) { category in
          MasteryCategoryCard(category: category.key, store: store)
        }
      }.padding(12)
    }.navigationTitle(t("masteryRankChecklist")).navigationBarTitleDisplayMode(.inline)
      .task {
        if let url = URL(string: masteryUpdatedUrl()), let data = try? await API.fetchData(url),
          let date = masteryUpdatedAt(body: String(decoding: data, as: UTF8.self))
        {
          updatedAt = date
        }
      }
  }
}

private struct MasteryCategoryCard: View {
  let category: String
  @ObservedObject var store: MasteryStore
  @State private var items: [MasteryEntry] = []
  @State private var failed = false

  var body: some View {
    NavigationLink {
      MasteryCategoryList(category: category, store: store, items: $items)
    } label: {
      VStack(alignment: .leading, spacing: 12) {
        HStack {
          Text(MasteryCategoryList.title(for: category)).font(.headline)
          Spacer()
          Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.secondary)
        }
        if items.isEmpty {
          if failed { Text(t("unableToLoad")).font(.subheadline).foregroundStyle(.secondary) } else { ProgressView() }
        } else {
          let progress = masteryProgress(entries: items, marked: store.completed)
          HStack {
            Text("\(progress.completed) / \(progress.total)").font(.subheadline.weight(.medium).monospacedDigit()).foregroundStyle(.secondary)
            Spacer()
            Text(tf("masteryPoints", progress.points.formatted()))
              .font(.subheadline.weight(.semibold)).foregroundStyle(WFStyle.accent)
          }
          ProgressView(value: Double(progress.completed), total: Double(progress.total)).tint(WFStyle.accent)
        }
      }.padding(16).frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
    }.buttonStyle(.plain).disabled(items.isEmpty).task { await load() }
  }

  private func load() async {
    let cacheKey = "mastery.\(category).checklist.v2"
    if let data = UserDefaults.standard.data(forKey: cacheKey), let cached = try? parse(data) { items = cached }
    do {
      guard let address = masteryUrl(category: category), let url = URL(string: address) else { throw URLError(.badURL) }
      let data = try await API.fetchData(url)
      let result = try parse(data)
      guard !result.isEmpty else { throw URLError(.cannotParseResponse) }
      guard !Task.isCancelled else { return }
      items = result
      UserDefaults.standard.set(data, forKey: cacheKey)
      failed = false
    } catch { if !Task.isCancelled { failed = items.isEmpty } }
  }

  private func parse(_ data: Data) throws -> [MasteryEntry] {
    try parseMastery(category: category, body: String(decoding: data, as: UTF8.self))
  }

}

private struct MasteryCategoryList: View {
  let category: String
  @ObservedObject var store: MasteryStore
  @Binding var items: [MasteryEntry]
  @State private var search = ""
  @State private var filter = 0
  static func title(for category: String) -> String {
    td(masteryCategories().first { $0.key == category }?.title ?? category)
  }
  private var visible: [MasteryEntry] {
    items.filter { item in
      let done = store.marks[item.id]?.completed == true
      return (search.isEmpty || item.name.localizedCaseInsensitiveContains(search)) && (filter == 0 || (filter == 1 ? !done : done))
    }
  }

  private var groupNames: [String] {
    var seen = Set<String>()
    return items.compactMap(\.group).filter { seen.insert($0).inserted }
  }

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 16) {
        Picker(t("filter"), selection: $filter) {
          Text(t("all")).tag(0)
          Text(t("remaining")).tag(1)
          Text(t("completed")).tag(2)
        }.pickerStyle(.segmented)
        if items.isEmpty {
          ProgressView().frame(maxWidth: .infinity).padding()
        } else if visible.isEmpty {
          ContentUnavailableView("noItemsFound", systemImage: "magnifyingglass")
        } else {
          LazyVStack(alignment: .leading, spacing: 16) {
            if groupNames.isEmpty {
              itemRows(visible)
            } else {
              ForEach(groupNames, id: \.self) { group in
                let allItems = items.filter { $0.group == group }
                let matching = visible.filter { $0.group == group }
                if !matching.isEmpty {
                  Section {
                    itemRows(matching)
                  } header: {
                    let completed = masteryProgress(entries: allItems, marked: store.completed).completed
                    HStack {
                      Text(td(group)).font(.headline)
                      Spacer()
                      Text("\(completed) / \(allItems.count)").font(.subheadline.monospacedDigit()).foregroundStyle(.secondary)
                    }.padding(.horizontal, 4).padding(.bottom, 2)
                  }
                }
              }
              let ungrouped = visible.filter { $0.group == nil }
              if !ungrouped.isEmpty { itemRows(ungrouped) }
            }
          }

        }
      }.padding(12)
    }.navigationTitle(Self.title(for: category)).navigationBarTitleDisplayMode(.inline)
      .searchable(text: $search)
  }

  private func itemRows(_ rows: [MasteryEntry]) -> some View {
    ForEach(rows) { item in
      let done = store.marks[item.id]?.completed == true
      Button {
        store.toggle(item.id)
      } label: {
        HStack(spacing: 12) {
          if let image = item.image, let url = URL(string: image) {
            ThumbnailImage(url: url, maxPixelSize: 160).frame(width: 52, height: 52)
          }
          VStack(alignment: .leading, spacing: 4) {
            Text(item.name).font(.headline).foregroundStyle(.primary)
            if let level = item.level {
              Text(tf("rankAndMastery", level, item.mastery.formatted())).font(.caption).foregroundStyle(.secondary)
            } else {
              Text(tf("masteryPoints", item.mastery.formatted())).font(.caption).foregroundStyle(.secondary)
            }
          }
          Spacer()
          Image(systemName: done ? "checkmark.circle.fill" : "circle")
            .font(.title2).foregroundStyle(done ? WFStyle.accent : Color.secondary)
        }.padding(12).frame(maxWidth: .infinity, alignment: .leading)
          .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
      }.buttonStyle(.plain).accessibilityLabel(item.name).accessibilityValue(done ? t("completed") : t("notCompleted"))
    }
  }

}
