import SwiftUI

// The daily objective checklist. The player ticks it by hand; which objectives there are and when they reset is decided by the shared
// core (`objective_list`). The one stored text stays in this device's preferences (no iCloud, no game account).

private let storageKey = "objectives"

private func currentList(_ stored: String, at date: Date) -> ObjectiveList {
  objectiveList(stored: stored, language: currentLanguageCode(), nowUnix: Int64(date.timeIntervalSince1970))
}

/// The Home screen's way into the checklist, with today's progress.
struct ChecklistCard: View {
  @AppStorage(storageKey) private var stored = ""

  var body: some View {
    NavigationLink {
      ChecklistView().seasonalBackground()
    } label: {
      TimelineView(.periodic(from: .now, by: 15)) { context in
        let list = currentList(stored, at: context.date)
        let total = max(Int(list.total), 1)
        WFCard {
          HStack(spacing: 14) {
            ZStack {
              Circle().stroke(WFStyle.accent.opacity(0.18), lineWidth: 6)
              Circle().trim(from: 0, to: Double(list.done) / Double(total))
                .stroke(WFStyle.accent, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                .rotationEffect(.degrees(-90))
              Text("\(list.done)/\(list.total)").font(.caption.bold().monospacedDigit())
            }
            .frame(width: 52, height: 52)
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
              Text(t("dailyChecklist")).font(.headline)
              Text(tf("checklistProgress", Int(list.done), Int(list.total))).font(.subheadline).foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(.secondary)
          }
        }
      }
    }
    .buttonStyle(.plain)
  }
}

struct ChecklistView: View {
  @AppStorage(storageKey) private var stored = ""
  @State private var editing = false
  @State private var newTitle = ""
  @State private var newRule = ResetRule.daily

  private static var now: Int64 { Int64(Date().timeIntervalSince1970) }

  var body: some View {
    TimelineView(.periodic(from: .now, by: 15)) { context in
      let list = currentList(stored, at: context.date)
      List {
        Section {
          Text(t("checklistLocalNote")).font(.footnote).foregroundStyle(.secondary)
        }
        section(t("daily"), list.items.filter { $0.rule != .weekly }, at: context.date)
        section(t("weekly"), list.items.filter { $0.rule == .weekly }, at: context.date)
        if editing && list.canAdd {
          Section {
            TextField(t("checklistNewObjective"), text: $newTitle).submitLabel(.done).onSubmit(add)
            Picker(t("checklistNewObjective"), selection: $newRule) {
              Text(t("daily")).tag(ResetRule.daily)
              Text(t("weekly")).tag(ResetRule.weekly)
            }.pickerStyle(.segmented)
            Button(t("checklistAdd"), action: add).disabled(newTitle.trimmingCharacters(in: .whitespaces).isEmpty)
          }
        }
      }
      .scrollContentBackground(.hidden)
    }
    .navigationTitle(t("dailyChecklist"))
    .navigationBarTitleDisplayMode(.inline)
    .toolbar {
      Button(t(editing ? "checklistFinish" : "checklistEdit")) { editing.toggle() }
    }
  }

  @ViewBuilder private func section(_ title: String, _ items: [Objective], at date: Date) -> some View {
    let shown = editing ? items : items.filter { !$0.hidden }
    if !shown.isEmpty {
      Section(title) {
        ForEach(shown, id: \.id) { item in
          if editing { editRow(item) } else { row(item, at: date) }
        }
      }
    }
  }

  private func row(_ item: Objective, at date: Date) -> some View {
    Button {
      stored = objectiveSetDone(stored: stored, id: item.id, done: !item.done, nowUnix: Self.now)
    } label: {
      HStack(spacing: 12) {
        Image(systemName: item.done ? "checkmark.circle.fill" : "circle").font(.title3)
          .foregroundStyle(item.done ? WFStyle.accent : Color.secondary)
        Text(item.title).strikethrough(item.done).foregroundStyle(item.done ? .secondary : .primary)
          .frame(maxWidth: .infinity, alignment: .leading)
        // Plain text, not `Countdown`: a timeline of its own takes all the width the row offers, and the list never settles its layout.
        if let left = countdown(expiry: item.resetsAt, nowUnix: Int64(date.timeIntervalSince1970)) {
          Text(left).font(.caption.bold()).foregroundStyle(.secondary)
        }
      }
      .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(item.done ? .isSelected : [])
  }

  @ViewBuilder private func editRow(_ item: Objective) -> some View {
    if item.custom {
      HStack {
        Text(item.title).frame(maxWidth: .infinity, alignment: .leading)
        Button(role: .destructive) {
          stored = objectiveRemove(stored: stored, id: item.id)
        } label: {
          Image(systemName: "trash")
        }
        .buttonStyle(.borderless)
        .accessibilityLabel("\(t("checklistDelete")): \(item.title)")
      }
    } else {
      Toggle(
        item.title,
        isOn: Binding(
          get: { !item.hidden },
          set: { stored = objectiveSetHidden(stored: stored, id: item.id, hidden: !$0) }))
    }
  }

  private func add() {
    let changed = objectiveAdd(stored: stored, title: newTitle, rule: newRule)
    guard changed != stored else { return }
    stored = changed
    newTitle = ""
  }
}
