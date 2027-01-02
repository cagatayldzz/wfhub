import SwiftUI

func screenDate(_ text: String) -> Date? {
  expiryUnix(expiry: text).map { Date(timeIntervalSince1970: TimeInterval($0)) }
}

private func itemImage(_ category: String, _ value: Any?) -> URL? {
  URL(string: itemImageUrl(category: category, image: value as? String ?? ""))
}

struct CodexTile: View {
  let item: [String: Any]
  let category: String
  var body: some View { ArtworkCard(title: itemTitle(item), image: itemImage(category, item["imageName"])) }
}

struct CodexDetail: View {
  let item: [String: Any]
  let category: String
  let slug: String
  /// The stats and damage as the shared core shows them, the same as on Android.
  private var parsed: CodexItem? {
    guard let data = try? JSONSerialization.data(withJSONObject: item), let body = String(data: data, encoding: .utf8) else { return nil }
    return try? parseItem(category: category, body: body)
  }
  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        VStack(spacing: 10) {
          ThumbnailImage(url: itemImage(category, item["imageName"]), maxPixelSize: 800)
            .frame(height: 190).frame(maxWidth: .infinity)
          Text(itemTitle(item)).font(.title2.bold()).foregroundStyle(.white).multilineTextAlignment(.center)
        }.padding(20).frame(maxWidth: .infinity).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 12))
        CodexPriceCard(category: category, slug: slug)
        if let description = item["description"] as? String, !description.isEmpty {
          WFCard {
            VStack(alignment: .leading, spacing: 10) {
              Text(t("description")).font(.headline)
              Text(description).font(.subheadline).foregroundStyle(.secondary).textSelection(.enabled)
            }
          }
        }
        if let stats = parsed?.stats, !stats.isEmpty {
          lines(t("information"), stats)
        }
        if let abilities = item["abilities"] as? [[String: Any]], !abilities.isEmpty {
          WFCard {
            VStack(alignment: .leading, spacing: 14) {
              Text(t("abilities")).font(.headline)
              ForEach(Array(abilities.enumerated()), id: \.offset) { _, ability in
                HStack(alignment: .top, spacing: 12) {
                  ThumbnailImage(
                    url: ability["imageName"] == nil ? URL(string: publicUrl(path: "codex/ability.png")) : itemImage(category, ability["imageName"]),
                    maxPixelSize: 192
                  )
                    .frame(width: 48, height: 48).background(WFStyle.artwork).clipShape(RoundedRectangle(cornerRadius: 7))
                  VStack(alignment: .leading, spacing: 4) {
                    Text(ability["name"] as? String ?? "Ability").font(.subheadline.bold())
                    if let description = ability["description"] as? String { Text(description).font(.subheadline).foregroundStyle(.secondary) }
                  }
                }
              }
            }
          }
        }
        if let damage = parsed?.damage, !damage.isEmpty {
          lines(t("damage"), damage)
        }
      }.padding(12)
    }
  }
  /// A card of `label: value` rows; a row without a value is a header, indented by its depth.
  private func lines(_ title: String, _ lines: [DetailLine]) -> some View {
    WFCard {
      VStack(alignment: .leading, spacing: 10) {
        Text(title).font(.headline)
        ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
          HStack {
            Text(td(line.label)).foregroundStyle(line.value == nil ? .primary : .secondary).fontWeight(line.value == nil ? .bold : .regular)
            Spacer()
            if let value = line.value { Text(value).fontWeight(.semibold) }
          }.font(.subheadline).padding(.leading, CGFloat(line.depth) * 12)
        }
      }
    }
  }
}
