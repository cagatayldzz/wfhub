import SwiftUI

/// Search across every Codex category. The core ranks the matches; this loads the index and draws them.
struct CodexSearchView: View {
  private struct Query: Equatable {
    var text: String
    var category: String?
    var loaded: Bool
  }

  @State private var index: SearchIndex?
  @State private var errorKey: String?
  @State private var text = ""
  @State private var category: String?
  @State private var hits: [SearchHit] = []
  private let columns = Array(repeating: GridItem(.flexible(), spacing: 10), count: 2)

  var body: some View {
    Group {
      if index != nil {
        ScrollView {
          if hits.isEmpty, !text.isEmpty { ContentUnavailableView(t("noDataFound"), systemImage: "tray") }
          LazyVGrid(columns: columns, spacing: 10) {
            ForEach(hits, id: \.key) { hit in
              NavigationLink {
                ItemScreen(category: hit.category, slug: hit.slug, title: hit.title)
              } label: {
                VStack(spacing: 4) {
                  ArtworkCard(title: hit.title, image: hit.image.flatMap { URL(string: $0) })
                  Text(td(hit.categoryTitle)).font(.caption).foregroundStyle(.secondary)
                }
              }.buttonStyle(.plain)
            }
          }.padding(12)
        }
      } else if let errorKey {
        ContentUnavailableView {
          Label(t("unableToLoad"), systemImage: "wifi.slash")
        } description: {
          Text(t(errorKey))
        } actions: {
          Button(t("retry")) { Task { await load() } }
        }
      } else {
        ProgressView()
      }
    }
    .navigationTitle(t("search"))
    .searchable(text: $text, placement: .navigationBarDrawer(displayMode: .always))
    .autocorrectionDisabled()
    .toolbar {
      Menu {
        Picker(t("browseCategories"), selection: $category) {
          Text(td("All")).tag(String?.none)
          ForEach(categoryRoutes()) { Text(td($0.title)).tag(String?.some($0.endpoint)) }
        }
      } label: {
        Image(systemName: category == nil ? "line.3.horizontal.decrease.circle" : "line.3.horizontal.decrease.circle.fill")
      }
    }
    .task { await load() }
    .task(id: Query(text: text, category: category, loaded: index != nil)) {
      // Wait for a pause in the typing.
      do { try await Task.sleep(nanoseconds: 200_000_000) } catch { return }
      hits = index?.search(query: text, category: category, limit: 100) ?? []
    }
  }

  private func load() async {
    guard index == nil else { return }
    errorKey = nil
    do {
      guard let url = URL(string: searchIndexUrl()) else { throw URLError(.badURL) }
      let body = try await API.fetchText(url)
      index = try await Task.detached { try SearchIndex(body: body) }.value
    } catch {
      if !Task.isCancelled, let key = API.messageKey(for: error) { errorKey = key }
    }
  }
}

private extension SearchHit {
  var key: String { "\(category)/\(slug)" }
}
