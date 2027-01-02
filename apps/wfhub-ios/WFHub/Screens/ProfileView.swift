import SwiftUI

/// The Tenno's profile: name and platform, how far the mastery and daily checklists are and the market favorites. The settings
/// are behind the gear at the top left.
struct ProfileView: View {
  @Binding var showSettings: Bool
  @AppStorage("tennoName") private var storedName = "Tenno"
  @AppStorage("platform") private var platform = "pc"
  @AppStorage("objectives") private var objectives = ""
  @State private var name = ""
  @State private var mastered = 0
  @FocusState private var editingName: Bool

  private let platforms: [(String, String)] = [("pc", "PC"), ("xb1", "Xbox"), ("swi", "Nintendo Switch"), ("ps4", "PlayStation")]

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 22) {
        header
        numbers
        SettingsGroup {
          HStack(spacing: 12) {
            SettingsIcon(symbol: "person.fill", color: SettingColor.blue)
            Text(t("tennoName")).lineLimit(1)
            TextField("Tenno", text: $name).textInputAutocapitalization(.never).autocorrectionDisabled()
              .multilineTextAlignment(.trailing).submitLabel(.done).focused($editingName)
          }.settingsRow()
          SettingsDivider()
          PickerRow(icon: "gamecontroller.fill", color: SettingColor.purple, title: "platform", value: platformName) {
            Picker(t("platform"), selection: $platform) {
              ForEach(platforms, id: \.0) { code, title in Text(title).tag(code) }
            }
          }
        }
        MarketFavorites()
      }.padding(.horizontal, 16).padding(.top, 12).padding(.bottom, 32)
    }
    .scrollDismissesKeyboard(.interactively)
    .navigationTitle(t("settingsProfile"))
    .toolbar {
      ToolbarItem(placement: .topBarLeading) {
        Button {
          showSettings = true
        } label: {
          Image(systemName: "gearshape")
        }
        .accessibilityLabel(t("settings"))
      }
    }
    .onAppear {
      name = storedName
      // Read again each time: the checklist changes it.
      mastered = MasteryStore().completed.count
    }
    // Changes apply at once, so there is no save button.
    .onChange(of: name) { _, value in
      let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
      storedName = trimmed.isEmpty ? "Tenno" : trimmed
    }
    // iCloud may change it while the screen is open.
    .onChange(of: storedName) { _, value in if !editingName { name = value } }
  }

  private var platformName: String { platforms.first { $0.0 == platform }?.1 ?? "PC" }

  private var header: some View {
    VStack(spacing: 8) {
      Image("Logo").resizable().scaledToFit().frame(width: 88, height: 88).clipShape(Circle()).accessibilityHidden(true)
      Text(storedName).font(.title2.weight(.bold)).lineLimit(1).minimumScaleFactor(0.6)
      Text(platformName).font(.subheadline).foregroundStyle(.secondary)
    }.frame(maxWidth: .infinity)
  }

  /// The two checklists side by side, each opening its screen.
  private var numbers: some View {
    HStack(spacing: 12) {
      NavigationLink {
        MasteryChecklistView().seasonalBackground()
      } label: {
        tile("\(t("masteryRankChecklist")) · \(t("completed"))", value: "\(mastered)", symbol: "checkmark.seal.fill", color: SettingColor.green)
      }
      NavigationLink {
        ChecklistView().seasonalBackground()
      } label: {
        TimelineView(.periodic(from: .now, by: 15)) { context in
          let list = objectiveList(stored: objectives, language: currentLanguageCode(), nowUnix: Int64(context.date.timeIntervalSince1970))
          tile(t("dailyChecklist"), value: "\(list.done)/\(list.total)", symbol: "checklist", color: SettingColor.orange)
        }
      }
    }
    .buttonStyle(.plain)
    .fixedSize(horizontal: false, vertical: true)
  }

  private func tile(_ title: String, value: String, symbol: String, color: Color) -> some View {
    VStack(alignment: .leading, spacing: 8) {
      HStack(alignment: .top) {
        SettingsIcon(symbol: symbol, color: color)
        Spacer(minLength: 4)
        Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(.secondary).accessibilityHidden(true)
      }
      VStack(alignment: .leading, spacing: 2) {
        Text(value).font(.title2.weight(.heavy)).monospacedDigit()
        Text(title).font(.footnote.weight(.medium)).foregroundStyle(.secondary).multilineTextAlignment(.leading)
      }
    }
    .padding(14)
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
    .contentShape(Rectangle())
  }
}
