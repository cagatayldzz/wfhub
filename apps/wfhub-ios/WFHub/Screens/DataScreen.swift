import SwiftUI

struct DataScreen: View {
  let route: Route
  let kind: RouteKind
  @AppStorage("platform") private var platform = "pc"
  @State private var data: Any?
  /// The alerts screen shows the core's entries (the same as on Android) in place of the raw answer.
  @State private var alerts: [ActivityEntry] = []
  @State private var stale = false
  @State private var errorKey: String?
  @State private var search = ""
  private var isFissures: Bool { route.endpoint == "fissures" }

  private var url: URL? {
    switch kind {
    case .activity: return nil  // asked through `WorldState` (provider and fallback)
    case .category: return URL(string: categoryUrl(category: route.endpoint))
    }
  }

  var body: some View {
    Group {
      if let errorKey {
        ContentUnavailableView {
          Label(t("unableToLoad"), systemImage: "wifi.slash")
        } description: {
          Text(t(errorKey))
        } actions: {
          Button(t("retry")) { Task { await load() } }
        }
      } else if isFissures, let items = data as? [[String: Any]] {
        VStack(spacing: 0) {
          if stale {
            Text(t("showingLastKnownData")).font(.footnote).foregroundStyle(.secondary).padding(.horizontal, 16).padding(.vertical, 6)
          }
          FissuresView(items: items, refresh: load)
        }
      } else if let data {
        VStack(spacing: 0) {
          if stale {
            Text(t("showingLastKnownData")).font(.footnote).foregroundStyle(.secondary).padding(.horizontal, 16).padding(.vertical, 6)
          }
          ScrollView {
            if route.endpoint == "alerts" {
              if alerts.isEmpty { ContentUnavailableView(t("noDataFound"), systemImage: "tray") }
              LazyVStack(spacing: 10) {
                ForEach(Array(filterEntries(entries: alerts, query: search, tier: "All").enumerated()), id: \.offset) { _, entry in
                  if let alert = entry.alert { AlertDetailCard(entry: entry, alert: alert) }
                }
              }.padding(12)
            } else if let items = data as? [[String: Any]] {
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
              } else if route.endpoint == "archonHunt" {
          HuntView(value: object)
        } else if route.endpoint == "voidTrader" {
                TraderView(value: object)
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

  private func matches(_ item: [String: Any]) -> Bool {
    return search.isEmpty || itemTitle(item).localizedCaseInsensitiveContains(search)
      || (item["item"] as? String ?? "").localizedCaseInsensitiveContains(search)
  }

  private func load() async {
    let selectedPlatform = platform
    do {
      let result: Any
      var isStale = false
      var parsedAlerts: [ActivityEntry] = []
      switch kind {
      case .activity:
        let answer = try await WorldState.get(platform: selectedPlatform, endpoint: route.endpoint)
        result = try JSONSerialization.jsonObject(with: Data(answer.text.utf8))
        isStale = answer.stale
        if route.endpoint == "alerts" { parsedAlerts = try parseActivity(endpoint: route.endpoint, body: answer.text).entries }
      case .category:
        guard let url else { errorKey = failureMessageKey(kind: .decoding); return }
        result = try await API.fetch(url)
      }
      guard !Task.isCancelled, selectedPlatform == platform else { return }
      stale = isStale
      alerts = parsedAlerts
      if route.endpoint == "news", let news = result as? [[String: Any]] {
        data = news.sorted { ($0["date"] as? String ?? "") > ($1["date"] as? String ?? "") }
      } else if route.endpoint == "flashSales", let sales = result as? [[String: Any]] {
        data = sales.sorted { ($0["expiry"] as? String ?? "") < ($1["expiry"] as? String ?? "") }
      } else {
        data = result
      }
      errorKey = nil
    } catch {
      guard !Task.isCancelled, selectedPlatform == platform, let key = API.messageKey(for: error) else { return }
      errorKey = key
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
  struct StatusError: Error {
    let status: Int
  }

  /// The translation key of the text for a failed load; nil for a cancellation, which is not shown (the core decides).
  static func messageKey(for error: Error) -> String? {
    failureKind(failure: transportFailure(error)).map { failureMessageKey(kind: $0) }
  }

  private static func transportFailure(_ error: Error) -> TransportFailure {
    switch error {
    case is CancellationError: return .urlError(code: Int32(URLError.cancelled.rawValue))
    case let error as StatusError: return .status(status: UInt16(clamping: error.status))
    case let error as URLError: return .urlError(code: Int32(clamping: error.errorCode))
    default: return .unreadable
    }
  }

  static func fetchData(_ url: URL, headers: [String: String] = [:]) async throws -> Data {
    let reply = await request(url, headers: headers)
    if reply.cancelled { throw CancellationError() }
    if let data = reply.data { return data }
    throw reply.failure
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
    var retryAfter: String?

    var failure: Error { error ?? status.map { StatusError(status: $0) } ?? URLError(.badServerResponse) }
  }

  private struct ReadKey: Hashable {
    let url: URL
    let retryStatuses: Bool
    let headers: [String: String]
  }

  /// Identical reads that run at the same time share one request.
  private static let reads = SingleFlight<ReadKey, Reply>()

  /// The one way a read goes out. A transient failure is sent again after a wait (which failures and how long: `retry_delay_ms` of
  /// the core). With `retryStatuses: false` an error status is returned at once and only a request that got no answer is sent again
  /// (the live game state, where the core asks the other provider instead). The key is the address (the core builds them, so equal
  /// resources have equal addresses), that choice and the `headers` added to the usual ones.
  static func request(_ url: URL, retryStatuses: Bool = true, headers: [String: String] = [:]) async -> Reply {
    let reply = await reads.run(ReadKey(url: url, retryStatuses: retryStatuses, headers: headers)) {
      var reply = await send(url, headers: headers)
      var retries: UInt32 = 0
      while reply.data == nil, !reply.cancelled, retryStatuses || reply.status == nil {
        guard
          let wait = retryDelayMs(
            failure: transportFailure(reply.failure), retries: retries, retryAfter: reply.retryAfter,
            nowUnix: Int64(Date().timeIntervalSince1970), random: Double.random(in: 0...1))
        else { break }
        do { try await Task.sleep(nanoseconds: wait * 1_000_000) } catch { return Reply(error: error, cancelled: true) }
        reply = await send(url, headers: headers)
        retries += 1
      }
      return reply
    }
    return reply ?? Reply(error: CancellationError(), cancelled: true)
  }

  private static func send(_ url: URL, headers: [String: String]) async -> Reply {
    var request = URLRequest(url: url)
    request.timeoutInterval = 30
    request.setValue("application/json", forHTTPHeaderField: "Accept")
    for (field, value) in headers { request.setValue(value, forHTTPHeaderField: field) }
    do {
      let (data, response) = try await URLSession.shared.data(for: request)
      guard let http = response as? HTTPURLResponse else { return Reply(error: URLError(.badServerResponse)) }
      let stale = http.value(forHTTPHeaderField: "x-worldstate-stale") == "1"
      return Reply(
        status: http.statusCode, data: (200..<300).contains(http.statusCode) ? data : nil, stale: stale,
        retryAfter: http.value(forHTTPHeaderField: "Retry-After"))
    } catch {
      return Reply(error: error, cancelled: Task.isCancelled || (error as? URLError)?.code == .cancelled)
    }
  }

  /// The body as text, for the Rust core (it parses the JSON).
  static func fetchText(_ url: URL, headers: [String: String] = [:]) async throws -> String {
    String(decoding: try await fetchData(url, headers: headers), as: UTF8.self)
  }
}

struct ItemScreen: View {
  let category: String
  let slug: String
  let title: String
  @State private var item: [String: Any]?
  @State private var errorKey: String?
  var body: some View {
    Group {
      if let item {
        CodexDetail(item: item, category: category, slug: slug)
      } else if let errorKey {
        ContentUnavailableView {
          Label(t("unableToLoad"), systemImage: "wifi.slash")
        } description: {
          Text(t(errorKey))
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
      errorKey = nil
    } catch {
      if !Task.isCancelled, let key = API.messageKey(for: error) { errorKey = key }
    }
  }
}

private struct SearchIf: ViewModifier {
  let enabled: Bool
  @Binding var text: String
  func body(content: Content) -> some View {
    if enabled { content.searchable(text: $text) } else { content }
  }
}
