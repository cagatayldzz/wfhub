import SwiftUI

/// The Codex tab: search, the mastery checklist, then every category in the sections of the core.
struct CodexCategoriesView: View {
  @State private var counts: [String: UInt32] = [:]
  private let sections = codexSections()
  private let columns = Array(repeating: GridItem(.flexible(), spacing: 10), count: 3)

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 10) {
        NavigationLink {
          CodexSearchView()
        } label: {
          searchBar
        }.buttonStyle(.plain)
        NavigationLink {
          MasteryChecklistView()
        } label: {
          masteryRow
        }.buttonStyle(.plain)
        ForEach(sections, id: \.titleKey) { section in
          header(section)
          LazyVGrid(columns: columns, spacing: 10) {
            ForEach(section.categories) { route in
              category(route) { CodexCategoryTile(title: route.title, image: image(route), count: counts[route.endpoint]) }
            }
          }
        }
      }
      .padding(.horizontal, 16).padding(.top, 8).padding(.bottom, 24)
    }
    .navigationTitle(t("codex"))
    .task { await loadCounts() }
  }

  private func image(_ route: Route) -> URL? { URL(string: categoryImageUrl(category: route.endpoint)) }

  private func category(_ route: Route, @ViewBuilder label: () -> some View) -> some View {
    NavigationLink {
      DataScreen(route: route, kind: .category)
    } label: {
      label()
    }.buttonStyle(.plain)
  }

  private var searchBar: some View {
    HStack(spacing: 10) {
      Image(systemName: "magnifyingglass").foregroundStyle(WFStyle.accent)
      Text(t("codexSearchHint")).foregroundStyle(.secondary).lineLimit(1)
      Spacer(minLength: 0)
    }
    .padding(.horizontal, 14).frame(minHeight: 44)
    .background(Color(uiColor: .secondarySystemBackground), in: Capsule())
    .contentShape(Capsule())
  }

  private var masteryRow: some View {
    HStack(spacing: 12) {
      Image(systemName: "checklist").font(.title3).foregroundStyle(WFStyle.accent)
        .accessibilityHidden(true)
      Text(t("masteryRankChecklist")).font(.subheadline.bold()).foregroundStyle(.white)
      Spacer(minLength: 0)
      Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.white.opacity(0.55))
        .accessibilityHidden(true)
    }
    .padding(.horizontal, 16).padding(.vertical, 10).frame(minHeight: 52)
    .background(WFStyle.artwork, in: RoundedRectangle(cornerRadius: 12))
    .contentShape(Rectangle())
  }

  private func header(_ section: CodexSection) -> some View {
    let total = section.categories.reduce(0) { $0 + Int(counts[$1.endpoint] ?? 0) }
    return HStack(spacing: 8) {
      Capsule().fill(WFStyle.accent).frame(width: 3, height: 18)
      Text(t(section.titleKey)).font(.title3.bold())
      Spacer()
      if total > 0 { Text(total, format: .number).font(.subheadline.monospacedDigit()).foregroundStyle(.secondary) }
    }
    .padding(.top, 14)
    .accessibilityElement(children: .combine)
    .accessibilityAddTraits(.isHeader)
  }

  /// The counts are decoration: without them the screen works the same, so a failure stays silent.
  private func loadCounts() async {
    guard counts.isEmpty, let url = URL(string: codexManifestUrl()), let body = try? await API.fetchText(url) else { return }
    counts = (try? parseCodexCounts(body: body)) ?? [:]
  }
}

private struct CodexCategoryTile: View {
  let title: String
  let image: URL?
  let count: UInt32?

  var body: some View {
    VStack(spacing: 4) {
      ThumbnailImage(url: image, maxPixelSize: 300)
        .frame(height: 68).frame(maxWidth: .infinity)
      Text(td(title)).font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
        .lineLimit(2).minimumScaleFactor(0.8).multilineTextAlignment(.center).frame(maxWidth: .infinity, minHeight: 32)
      // A space keeps the tiles of a row equally tall while the counts load.
      Group {
        if let count { Text(count, format: .number) } else { Text(" ") }
      }.font(.caption2.monospacedDigit()).foregroundStyle(.white.opacity(0.55))
    }
    .padding(8)
    .background(WFStyle.artwork)
    .clipShape(RoundedRectangle(cornerRadius: 12))
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
  }
}
