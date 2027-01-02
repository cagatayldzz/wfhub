import SwiftUI

/// The Home screen, the Tenno's overview, kept to what matters now: the resets and the open worlds, today's objectives, Baro and
/// what is running for a limited time. Everything else is on the Activities and Codex tabs. Which requests it makes and how their answers are read is the core's (`home_requests`, `parse_home`).
/// Android: `HomeScreen`.
struct HomeView: View {
  @EnvironmentObject private var ads: AdsManager
  @AppStorage("tennoName") private var name = "Tenno"
  @AppStorage("platform") private var platform = "pc"
  @AppStorage(WorldState.providerKey) private var providerChoice = ""
  @AppStorage(HomeLayout.storageKey) private var storedLayout = ""
  @Environment(\.locale) private var locale
  @State private var data = HomeView.empty
  @State private var loading = true
  /// The platform `data` was loaded for: a section that fails to refresh keeps its last value, but never one of another platform.
  @State private var loadedPlatform = ""

  /// Nothing loaded yet, which is not the same as failed.
  private static var empty: HomeState {
    var state = parseHome(responses: [], language: "en")
    state.failed = []
    return state
  }

  var body: some View {
    ScrollView {
      LazyVStack(alignment: .leading, spacing: 28) {
        HomeHeader(name: name)

        if let other = alternativeProvider(current: WorldState.provider(for: providerChoice), failed: data.failed) {
          switchProviderCard(other)
        }

        ForEach(Array(data.banners.enumerated()), id: \.offset) { _, banner in
          if let url = URL(string: banner.link) {
            Link(destination: url) { HomeBannerCard(banner: banner) }.buttonStyle(.plain)
          }
        }

        // Until the first answer for this platform the screen keeps its shape, instead of filling up piece by piece.
        if loading || loadedPlatform != platform {
          HomeSkeleton()
        } else {
          content
        }

        footer
      }
      .padding(.horizontal, 16).padding(.bottom, 24)
    }
    .navigationBarHidden(true)
    .refreshable { await load() }
    .task(id: platform + providerChoice) {
      await load()
      while !Task.isCancelled {
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
        await load()
      }
    }
  }

  /// The parts in the order the user chose (`EditHomeView`), without the hidden ones.
  @ViewBuilder private var content: some View {
    ForEach(HomeLayout(stored: storedLayout).visible) { part($0) }

    if ads.ready {
      HomeAdBanner()
    }
  }

  @ViewBuilder private func part(_ part: HomeBlock) -> some View {
    switch part {
    case .worlds:
      if !data.cycles.isEmpty {
        block(t("homeWorlds"), destination: { CyclesView() }) { HomeCycleStrip(cycles: data.cycles) }
      }

    case .today:
      VStack(alignment: .leading, spacing: 12) {
        HomeSectionHeader(title: t("homeToday"), top: 0)
        today
      }

    case .mastery:
      HomeRows {
        NavigationLink {
          MasteryChecklistView().seasonalBackground()
        } label: {
          HomeRow(title: t("masteryRankChecklist"), detail: "") {
            Image(systemName: "checklist")
          } trailing: {
            Image(systemName: "chevron.right")
          }
        }.buttonStyle(.plain)
      }

    case .trader:
      if let trader = data.trader {
        NavigationLink {
          screen("voidTrader", "Baro Ki'Teer")
        } label: {
          HomeTraderCard(trader: trader)
        }.buttonStyle(.plain)
      }

    case .alerts:
      if !data.alerts.isEmpty {
        block(t("alerts"), destination: { screen("alerts", "Alerts") }) {
          HomeRows {
            ForEach(Array(data.alerts.prefix(2).enumerated()), id: \.offset) { index, entry in
              if index > 0 { HomeDivider() }
              if let alert = entry.alert { AlertHomeRow(entry: entry, alert: alert) }
            }
          }
        }
      }

    case .events:
      if !data.events.isEmpty {
        block(t("events"), destination: { screen("events", "Events") }) { events }
      }

    case .news:
      if !data.news.isEmpty {
        block(t("news"), destination: { screen("news", "News") }) { news }
      }
    }
  }

  private var today: some View {
    HomeRows {
      if let sortie = data.sortie {
        NavigationLink {
          screen("sortie", "Sortie")
        } label: {
          HomeHuntRow(title: td("Sortie"), icon: "scope", hunt: sortie)
        }.buttonStyle(.plain)
        HomeDivider()
      }
      if let hunt = data.archonHunt {
        NavigationLink {
          screen("archonHunt", "Archon Hunt")
        } label: {
          HomeHuntRow(title: t("archonHunt"), icon: "diamond.fill", hunt: hunt)
        }.buttonStyle(.plain)
        HomeDivider()
      }
      if let honor = data.steelPath {
        NavigationLink {
          screen("steelPath", "Steel Path")
        } label: {
          // Steel Essence is what Teshin takes.
          HomeRow(title: honor.reward, detail: "\(t("homeTeshin")) · \(honor.cost) Steel Essence") {
            Image(systemName: "shield.fill")
          } trailing: {
            HomeTimer(expiry: honor.expiry)
          }
        }.buttonStyle(.plain)
        HomeDivider()
      }
      if let circuit = data.circuit {
        HomeRow(title: t("homeCircuit"), detail: (circuit.warframes.isEmpty ? circuit.weapons : circuit.warframes).joined(separator: " · ")) {
          Image(systemName: "arrow.triangle.2.circlepath")
        } trailing: {
          EmptyView()
        }
        HomeDivider()
      }
      ChecklistRow()
    }
  }

  private var events: some View {
    HomeRows {
      ForEach(Array(data.events.prefix(3).enumerated()), id: \.offset) { index, event in
        if index > 0 { HomeDivider(leading: 14) }
        HomeRow(
          title: event.title,
          detail: [event.node, event.progress.map { String(format: "%.0f%%", $0) }].compactMap { $0 }.joined(separator: " · ")
        ) {
          HomeTimer(expiry: event.expiry)
        }
      }
    }
  }

  /// The three newest; the rest is behind "View all".
  private var news: some View {
    HomeRows {
      ForEach(Array(data.news.prefix(3).enumerated()), id: \.offset) { index, item in
        if index > 0 { HomeDivider(leading: 14) }
        let row = HomeRow(
          title: item.title,
          detail: item.date.flatMap(screenDate)?.formatted(.dateTime.day().month().year().locale(locale)) ?? ""
        ) {
          EmptyView()
        }
        if let url = item.link.flatMap(URL.init(string:)) {
          Link(destination: url) { row }.buttonStyle(.plain)
        } else {
          row
        }
      }
    }
  }

  private func block<Destination: View, Content: View>(
    _ title: String, @ViewBuilder destination: @escaping () -> Destination, @ViewBuilder content: () -> Content
  ) -> some View {
    VStack(alignment: .leading, spacing: 12) {
      HomeSectionHeader(title: title, top: 0, destination: destination)
      content()
    }
  }

  private func screen(_ endpoint: String, _ fallback: String) -> DataScreen {
    DataScreen(route: activityRoute(endpoint: endpoint, fallback: fallback), kind: .activity)
  }

  @ViewBuilder private var footer: some View {
    if !data.stale.isEmpty {
      Text(t("showingLastKnownData")).font(.caption).foregroundStyle(.secondary).frame(maxWidth: .infinity)
    }
    if !data.failed.isEmpty {
      VStack(spacing: 8) {
        Text(t("someContentFailedToLoad")).font(.footnote).foregroundStyle(.secondary)
        Button(t("retry")) { Task { await load() } }
      }.frame(maxWidth: .infinity)
    }
  }

  /// Shown when the data source does not answer: choosing the other one loads the screen again through it.
  private func switchProviderCard(_ other: WorldStateProvider) -> some View {
    WFCard {
      VStack(alignment: .leading, spacing: 10) {
        Label(t("switchProviderTitle"), systemImage: "wifi.exclamationmark").font(.headline)
        Text(t("switchProviderMessage")).font(.subheadline).foregroundStyle(.secondary)
        Button(tf("switchProviderButton", WorldState.name(of: other))) {
          loading = true
          data.failed = []
          providerChoice = providerSetting(provider: other)
        }
        .buttonStyle(.bordered)
      }.frame(maxWidth: .infinity, alignment: .leading)
    }
  }

  @MainActor private func load() async {
    let selectedPlatform = platform
    let language = resolveLanguage(preferred: [locale.language.languageCode?.identifier ?? "en"])
    let responses = await WorldState.responses(platform: selectedPlatform, requests: homeRequests(platform: selectedPlatform))
    guard !Task.isCancelled, platform == selectedPlatform else { return }
    let refreshed = parseHome(responses: responses, language: language)
    data = mergeHome(previous: data, refreshed: refreshed, previousPlatform: loadedPlatform.isEmpty ? selectedPlatform : loadedPlatform, platform: selectedPlatform)
    loadedPlatform = selectedPlatform
    loading = false
  }
}

extension WorldState {
  /// Makes the requests of the core (`home_requests`) at once; a request that fails has no body.
  static func responses(platform: String, requests: [HomeRequest]) async -> [HomeResponse] {
    await withTaskGroup(of: HomeResponse.self, returning: [HomeResponse].self) { group in
      for request in requests {
        group.addTask {
          // The game state goes through the provider router (first party, fallback); the site's banners are a plain request.
          if let endpoint = request.endpoint {
            let answer = try? await WorldState.get(platform: platform, endpoint: endpoint)
            return HomeResponse(key: request.key, body: answer?.text, stale: answer?.stale ?? false)
          }
          guard let url = URL(string: request.url) else { return HomeResponse(key: request.key, body: nil, stale: false) }
          return HomeResponse(key: request.key, body: try? await API.fetchText(url), stale: false)
        }
      }
      var responses: [HomeResponse] = []
      for await response in group { responses.append(response) }
      return responses
    }
  }
}

struct Countdown: View {
  let expiry: String?
  var body: some View {
    TimelineView(.periodic(from: .now, by: 60)) { context in
      if let expiry, let text = countdown(expiry: expiry, nowUnix: Int64(context.date.timeIntervalSince1970)) {
        Text(text).fontWeight(.bold)
      }
    }
  }
}
