import SwiftUI

/// The Home screen, the Tenno's overview: the open worlds and the resets on top, then what there is to do today, what is open right
/// now and what is new. Which requests it makes and how their answers are read is the core's (`home_requests`, `parse_home`).
/// Android: `HomeScreen`.
struct HomeView: View {
  @EnvironmentObject private var ads: AdsManager
  @AppStorage("tennoName") private var name = "Tenno"
  @AppStorage("platform") private var platform = "pc"
  @AppStorage(WorldState.providerKey) private var providerChoice = ""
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
      LazyVStack(alignment: .leading, spacing: 12) {
        HomeHeader(name: name)

        if let other = alternativeProvider(current: WorldState.provider(for: providerChoice), failed: data.failed) {
          switchProviderCard(other)
        }

        ForEach(Array(data.banners.enumerated()), id: \.offset) { _, banner in
          if let url = URL(string: banner.link) {
            Link(destination: url) { HomeBannerCard(banner: banner) }.buttonStyle(.plain)
          }
        }

        if !data.cycles.isEmpty {
          HomeSectionHeader(title: t("homeWorlds")) { CyclesView() }
          HomeCycleStrip(cycles: data.cycles)
        }

        if let trader = data.trader {
          NavigationLink {
            screen("voidTrader", "Baro Ki'Teer")
          } label: {
            HomeTraderCard(trader: trader)
          }.buttonStyle(.plain)
        }

        ChecklistCard()

        if data.sortie != nil || data.archonHunt != nil || data.steelPath != nil {
          HomeSectionHeader(title: t("homeToday"))
          if let sortie = data.sortie {
            NavigationLink {
              screen("sortie", "Sortie")
            } label: {
              HomeHuntCard(title: td("Sortie"), hunt: sortie)
            }.buttonStyle(.plain)
          }
          if let hunt = data.archonHunt {
            NavigationLink {
              screen("archonHunt", "Archon Hunt")
            } label: {
              HomeHuntCard(title: t("archonHunt"), hunt: hunt)
            }.buttonStyle(.plain)
          }
          if let honor = data.steelPath {
            NavigationLink {
              screen("steelPath", "Steel Path")
            } label: {
              HomeHonorCard(honor: honor)
            }.buttonStyle(.plain)
          }
        }

        if !data.fissures.isEmpty {
          HomeSectionHeader(title: t("fissures")) { screen("fissures", "Fissures") }
          HomeFissureGrid(fissures: data.fissures) { screen("fissures", "Fissures") }
        }

        if let circuit = data.circuit {
          HomeSectionHeader(title: t("homeCircuit"))
          HomeCircuitCard(circuit: circuit)
        }

        if !data.alerts.isEmpty {
          HomeSectionHeader(title: t("alerts")) { screen("alerts", "Alerts") }
          ForEach(Array(data.alerts.prefix(3).enumerated()), id: \.offset) { _, entry in
            if let alert = entry.alert { AlertDetailCard(entry: entry, alert: alert) }
          }
        }

        if !data.events.isEmpty {
          HomeSectionHeader(title: t("events")) { screen("events", "Events") }
          ForEach(Array(data.events.enumerated()), id: \.offset) { _, event in HomeEventCard(event: event) }
        }

        if let nightwave = data.nightwave {
          NavigationLink {
            screen("nightwave", "Nightwave")
          } label: {
            HomeNightwaveCard(nightwave: nightwave)
          }.buttonStyle(.plain)
        }

        if ads.ready {
          HomeAdBanner().padding(.vertical, 8)
        }

        if !data.news.isEmpty {
          HomeSectionHeader(title: t("news")) { screen("news", "News") }
          HomeNewsCarousel(news: data.news)
        }

        HomeSectionHeader(title: t("codex")) { CodexCategoriesView() }
        codexRow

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

  private func screen(_ endpoint: String, _ fallback: String) -> DataScreen {
    DataScreen(route: activityRoute(endpoint: endpoint, fallback: fallback), kind: .activity)
  }

  private var codexRow: some View {
    HStack(spacing: 8) {
      ForEach(["warframes", "primary", "secondary", "melee"], id: \.self) { category in
        NavigationLink {
          DataScreen(route: Route(title: t(category), endpoint: category), kind: .category)
        } label: {
          HomeCodexTile(category: category)
        }.buttonStyle(.plain)
      }
    }
  }

  @ViewBuilder private var footer: some View {
    if loading { ProgressView().frame(maxWidth: .infinity).padding() }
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
    let responses = await withTaskGroup(of: HomeResponse.self, returning: [HomeResponse].self) { group in
      for request in homeRequests(platform: selectedPlatform) {
        group.addTask {
          // The game state goes through the provider router (first party, fallback); the site's banners are a plain request.
          if let endpoint = request.endpoint {
            let answer = try? await WorldState.get(platform: selectedPlatform, endpoint: endpoint)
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
    guard !Task.isCancelled, platform == selectedPlatform else { return }
    let refreshed = parseHome(responses: responses, language: language)
    data = mergeHome(previous: data, refreshed: refreshed, previousPlatform: loadedPlatform.isEmpty ? selectedPlatform : loadedPlatform, platform: selectedPlatform)
    loadedPlatform = selectedPlatform
    loading = false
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
