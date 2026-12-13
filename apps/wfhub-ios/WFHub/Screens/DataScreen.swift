import SwiftUI

struct DataScreen: View {
  let route: Route
  let kind: RouteKind
  @AppStorage("platform") private var platform = "pc"
  @State private var data: Any?
  @State private var stale = false
  @State private var error: String?
  @State private var search = ""
  @State private var tier = "All"
  private static let tiers = ["All", "Lith", "Meso", "Neo", "Axi", "Requiem", "Omnia"]
  private var isFissures: Bool { route.endpoint == "fissures" }

  private var url: URL? {
    switch kind {
    case .activity: return nil  // asked through `WorldState` (provider and fallback)
    case .category: return URL(string: categoryUrl(category: route.endpoint))
    }
  }

  var body: some View {
    Group {
      if let error {
        ContentUnavailableView {
          Label(t("unableToLoad"), systemImage: "wifi.slash")
        } description: {
          Text(error)
        } actions: {
          Button(t("retry")) { Task { await load() } }
        }
      } else if let data {
        VStack(spacing: 0) {
          if stale {
            Text(t("showingLastKnownData")).font(.footnote).foregroundStyle(.secondary).padding(.horizontal, 16).padding(.vertical, 6)
          }
          if isFissures { tierFilter }
          ScrollView {
            if let items = data as? [[String: Any]] {
              if items.isEmpty { ContentUnavailableView("noDataFound", systemImage: "tray") }
              if kind == .category {
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                  ForEach(Array(items.enumerated()), id: \.offset) { _, item in
                    if matches(item), let slug = item["slug"] as? String {
                      NavigationLink {
                        ItemScreen(category: route.endpoint, slug: slug, title: itemTitle(item))
                      } label: {
                        CodexTile(item: item)
                      }.buttonStyle(.plain)
                    }
                  }
                }.padding(12)
              } else {
                LazyVStack(spacing: 10) {
                  ForEach(Array(items.enumerated()), id: \.offset) { _, item in
                    if matches(item) {
                      if route.endpoint == "news" {
                        NewsDetailRow(item: item)
                      } else if route.endpoint == "flashSales" {
                        FlashSaleCard(item: item)
                      } else {
                        ActivityRow(value: item, endpoint: route.endpoint)
                      }
                    }
                  }
                }.padding(12)
              }
            } else if let object = data as? [String: Any] {
              if route.endpoint == "nightwave" {
                NightwaveView(value: object)
              } else if route.endpoint == "constructionProgress" {
                ConstructionProgressView(value: object)
              } else {
                ActivityRow(value: object, endpoint: route.endpoint).padding(12)
              }
            } else {
              ContentUnavailableView("noDataFound", systemImage: "tray")
            }
          }
          .refreshable { await load() }
        }
        .modifier(SearchIf(enabled: !isFissures && route.endpoint != "news" && data is [[String: Any]], text: $search))
      } else {
        ProgressView()
      }
    }
    .navigationTitle(td(route.title))
    .task(id: platform) {
      await load()
      if kind == .activity {
        while !Task.isCancelled {
          do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
          await load()
        }
      }
    }
  }

  private var tierFilter: some View {
    ScrollView(.horizontal, showsIndicators: false) {
      HStack(spacing: 8) {
        ForEach(Self.tiers, id: \.self) { name in
          Button {
            tier = name
          } label: {
            Text(td(name == "All" ? "All" : name.uppercased()))
              .font(.subheadline.weight(.semibold))
              .padding(.horizontal, 14).padding(.vertical, 8)
              .background(tier == name ? WFStyle.accent : Color(uiColor: .secondarySystemBackground), in: Capsule())
              .foregroundStyle(tier == name ? Color(uiColor: .systemBackground) : Color.primary)
          }.buttonStyle(.plain)
        }
      }.padding(.horizontal, 12).padding(.vertical, 8)
    }.background(.bar)
  }

  private func matches(_ item: [String: Any]) -> Bool {
    if isFissures { return tier == "All" || (item["tier"] as? String)?.caseInsensitiveCompare(tier) == .orderedSame }
    return search.isEmpty || itemTitle(item).localizedCaseInsensitiveContains(search)
      || (item["item"] as? String ?? "").localizedCaseInsensitiveContains(search)
  }

  private func load() async {
    let selectedPlatform = platform
    do {
      let result: Any
      var isStale = false
      switch kind {
      case .activity:
        let answer = try await WorldState.get(platform: selectedPlatform, endpoint: route.endpoint)
        result = try JSONSerialization.jsonObject(with: Data(answer.text.utf8))
        isStale = answer.stale
      case .category:
        guard let url else { error = "Invalid address"; return }
        result = try await API.fetch(url)
      }
      guard !Task.isCancelled, selectedPlatform == platform else { return }
      stale = isStale
      if route.endpoint == "news", let news = result as? [[String: Any]] {
        data = news.sorted { ($0["date"] as? String ?? "") > ($1["date"] as? String ?? "") }
      } else if route.endpoint == "flashSales", let sales = result as? [[String: Any]] {
        data = sales.sorted { ($0["expiry"] as? String ?? "") < ($1["expiry"] as? String ?? "") }
      } else {
        data = result
      }
      error = nil
    } catch {
      guard !Task.isCancelled, selectedPlatform == platform else { return }
      self.error = error.localizedDescription
    }
  }
}

private struct ConstructionProgressView: View {
  let value: [String: Any]

  private func progress(_ key: String) -> Double? {
    let result: Double?
    if let text = value[key] as? String {
      result = Double(text)
    } else if let number = value[key] as? NSNumber {
      result = number.doubleValue
    } else {
      result = nil
    }
    guard let result, result.isFinite, (0...100).contains(result) else { return nil }
    return result
  }

  var body: some View {
    VStack(alignment: .leading, spacing: 12) {
      Text(t("constructionProgressDescription"))
        .font(.subheadline).foregroundStyle(.secondary)
      project("Balor Fomorian", faction: "Grineer", progress: progress("fomorianProgress"))
      project("Razorback Armada", faction: "Corpus", progress: progress("razorbackProgress"))
    }
    .padding(16)
  }

  private func project(_ title: String, faction: String, progress: Double?) -> some View {
    VStack(alignment: .leading, spacing: 12) {
      HStack(alignment: .top) {
        VStack(alignment: .leading, spacing: 4) {
          Text(title).font(.headline)
          Text(faction).font(.caption.weight(.medium)).foregroundStyle(.secondary)
        }
        Spacer()
        if let progress {
          Text(progress / 100, format: .percent.precision(.fractionLength(2)))
            .font(.headline.monospacedDigit()).foregroundStyle(WFStyle.accent)
        } else {
          Text(t("unavailable")).font(.subheadline).foregroundStyle(.secondary)
        }
      }
      if let progress {
        ProgressView(value: progress, total: 100).tint(WFStyle.accent)
          .accessibilityLabel("\(title) construction progress")
      }
    }
    .padding(16)
    .frame(maxWidth: .infinity, alignment: .leading)
    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
  }
}

func itemTitle(_ item: [String: Any]) -> String {
  for key in ["name", "title", "node", "message", "description", "type", "id"] {
    if let value = item[key] as? String, !value.isEmpty { return value }
  }
  return "Details"
}

enum API {
  static func fetchData(_ url: URL) async throws -> Data {
    var request = URLRequest(url: url)
    request.timeoutInterval = 30
    request.setValue("application/json", forHTTPHeaderField: "Accept")
    let (data, response) = try await URLSession.shared.data(for: request)
    guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode) else { throw URLError(.badServerResponse) }
    return data
  }

  static func fetch(_ url: URL) async throws -> Any {
    try JSONSerialization.jsonObject(with: try await fetchData(url))
  }

  /// One answer, whatever it is: `status` is nil when there was none (timeout, no network). `stale` is the first-party API's flag that
  /// its copy of the game state is old. `data` is only there for a 2xx status.
  struct Reply {
    var status: Int?
    var data: Data?
    var stale = false
    var error: Error?
    var cancelled = false
  }

  static func request(_ url: URL) async -> Reply {
    var request = URLRequest(url: url)
    request.timeoutInterval = 30
    request.setValue("application/json", forHTTPHeaderField: "Accept")
    do {
      let (data, response) = try await URLSession.shared.data(for: request)
      guard let http = response as? HTTPURLResponse else { return Reply(error: URLError(.badServerResponse)) }
      let stale = http.value(forHTTPHeaderField: "x-worldstate-stale") == "1"
      return Reply(status: http.statusCode, data: (200..<300).contains(http.statusCode) ? data : nil, stale: stale)
    } catch {
      return Reply(error: error, cancelled: Task.isCancelled || (error as? URLError)?.code == .cancelled)
    }
  }

  /// The body as text, for the Rust core (it parses the JSON).
  static func fetchText(_ url: URL) async throws -> String {
    String(decoding: try await fetchData(url), as: UTF8.self)
  }
}

struct ItemScreen: View {
  let category: String
  let slug: String
  let title: String
  @State private var item: [String: Any]?
  @State private var error: String?
  var body: some View {
    Group {
      if let item {
        CodexDetail(item: item)
      } else if let error {
        ContentUnavailableView {
          Label(t("unableToLoad"), systemImage: "wifi.slash")
        } description: {
          Text(error)
        } actions: {
          Button(t("retry")) { Task { await loadItem() } }
        }
      } else {
        ProgressView()
      }
    }.navigationTitle(title).task { await loadItem() }
  }
  private func loadItem() async {
    do {
      guard let url = URL(string: itemUrl(category: category, slug: slug)) else { throw URLError(.badURL) }
      item = try await API.fetch(url) as? [String: Any]
      if item == nil { throw URLError(.cannotParseResponse) }
      error = nil
    } catch { self.error = error.localizedDescription }
  }
}

private struct SearchIf: ViewModifier {
  let enabled: Bool
  @Binding var text: String
  func body(content: Content) -> some View {
    if enabled { content.searchable(text: $text) } else { content }
  }
}
