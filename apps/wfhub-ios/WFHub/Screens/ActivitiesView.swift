import SwiftUI

/// The Activities tab: Baro Ki'Teer on top, then every screen in the sections of the core, each tile saying what is open there
/// right now. Android: `ActivitiesScreen`.
struct ActivitiesView: View {
  @AppStorage("platform") private var platform = "pc"
  @AppStorage(WorldState.providerKey) private var providerChoice = ""
  @Environment(\.locale) private var locale
  @State private var data: HomeState?
  /// The platform `data` was loaded for, as on the Home screen.
  @State private var loadedPlatform = ""
  private let sections = activitySections()
  private let columns = Array(repeating: GridItem(.flexible(), spacing: 10, alignment: .top), count: 2)

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 10) {
        NavigationLink {
          destination(activityRoute(endpoint: "voidTrader", fallback: "Baro Ki'Teer"))
        } label: {
          HomeTraderCard(trader: data?.trader ?? TraderSummary(location: nil, arrives: nil, expiry: nil))
        }.buttonStyle(.plain)

        ForEach(sections, id: \.titleKey) { section in
          HomeSectionHeader(title: t(section.titleKey))
          TimelineView(.periodic(from: .now, by: 30)) { context in
            let now = Int64(context.date.timeIntervalSince1970)
            LazyVGrid(columns: columns, spacing: 10) {
              ForEach(section.routes) { route in
                NavigationLink {
                  destination(route)
                } label: {
                  ActivityTile(route: route, status: data.flatMap { activityStatus(home: $0, endpoint: route.endpoint, nowUnix: now) })
                }.buttonStyle(.plain)
              }
            }
          }
        }
      }
      .padding(.horizontal, 16).padding(.top, 8).padding(.bottom, 24)
    }
    .navigationTitle(t("activities"))
    .refreshable { await load() }
    .task(id: platform + providerChoice) {
      while !Task.isCancelled {
        await load()
        do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
      }
    }
  }

  @ViewBuilder private func destination(_ route: Route) -> some View {
    if route.endpoint == "cycles" {
      CyclesView()
    } else {
      DataScreen(route: route, kind: .activity)
    }
  }

  /// The tiles work without their status, so a failure stays silent here; the screen behind a tile reports it.
  @MainActor private func load() async {
    let selectedPlatform = platform
    let language = resolveLanguage(preferred: [locale.language.languageCode?.identifier ?? "en"])
    // The tiles show no news and no banners.
    let requests = homeRequests(platform: selectedPlatform).filter { $0.key != "news" && $0.key != "banners" }
    let responses = await WorldState.responses(platform: selectedPlatform, requests: requests)
    guard !Task.isCancelled, platform == selectedPlatform else { return }
    let refreshed = parseHome(responses: responses, language: language)
    data = data.map { mergeHome(previous: $0, refreshed: refreshed, previousPlatform: loadedPlatform, platform: selectedPlatform) } ?? refreshed
    loadedPlatform = selectedPlatform
  }
}

private struct ActivityTile: View {
  let route: Route
  let status: ActivityStatus?

  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      HStack(alignment: .top) {
        ThumbnailImage(url: URL(string: activityImageUrl(endpoint: route.endpoint)), maxPixelSize: 160, showsPlaceholder: false)
          .hueRotation(WFStyle.hueShift).saturation(WFStyle.saturation)
          .frame(width: 44, height: 44)
        Spacer(minLength: 4)
        if let count = status?.count {
          Text(count, format: .number).font(.subheadline.weight(.black).monospacedDigit()).foregroundStyle(WFStyle.accent)
            .padding(.horizontal, 10).padding(.vertical, 4).background(WFStyle.accent.opacity(0.16), in: Capsule())
        }
      }
      Text(td(route.title)).font(.system(size: 15, weight: .bold)).lineLimit(2).multilineTextAlignment(.leading)
      // Both lines keep their place, so that the tiles are equally tall before and after the status arrives.
      VStack(alignment: .leading, spacing: 1) {
        Text(status?.detail.map { td($0) } ?? " ").font(.caption).foregroundStyle(.secondary).lineLimit(1)
        Group {
          if let expiry = status?.expiry { HomeTimer(expiry: expiry) } else { Text(" ") }
        }.font(.caption.weight(.bold)).foregroundStyle(WFStyle.accent)
      }
    }
    .padding(12)
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12))
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}
