import SwiftUI

/// Which parts the Home screen shows and in which order (opened from the settings). Changes apply at once.
/// Android: `EditHomeScreen`.
struct EditHomeView: View {
  @AppStorage(HomeLayout.storageKey) private var storedLayout = ""

  var body: some View {
    let layout = HomeLayout(stored: storedLayout)
    List {
      Section {
        ForEach(layout.order) { block in
          Toggle(block.title, isOn: shown(block)).tint(WFStyle.accent)
        }
        .onMove { source, destination in
          var changed = layout
          changed.order.move(fromOffsets: source, toOffset: destination)
          storedLayout = changed.stored
        }
      } footer: {
        Text(t("editHomeScreenHint"))
      }

      Section {
        Button(t("resetToDefault")) { storedLayout = "" }.disabled(storedLayout.isEmpty)
      }
    }
    // The drag handles are there without an Edit button.
    .environment(\.editMode, .constant(.active))
    .scrollContentBackground(.hidden)
    .seasonalBackground()
    .navigationTitle(t("editHomeScreen"))
    .navigationBarTitleDisplayMode(.inline)
  }

  private func shown(_ block: HomeBlock) -> Binding<Bool> {
    Binding(
      get: { !HomeLayout(stored: storedLayout).hidden.contains(block) },
      set: { show in
        var changed = HomeLayout(stored: storedLayout)
        if show { changed.hidden.remove(block) } else { changed.hidden.insert(block) }
        storedLayout = changed.stored
      })
  }
}
