import SwiftUI

private let nightwaveKinds = ["Daily", "Weekly", "Elite Weekly"]

private enum NightwaveFilter: String, CaseIterable {
  case all, daily, weekly

  func keeps(_ challenge: NightwaveChallenge) -> Bool {
    self == .all || (challenge.kind == "Daily") == (self == .daily)
  }
}

private func kindColor(_ kind: String) -> Color {
  switch kind {
  case "Daily": return WFStyle.dynamic(light: 0x3D6492, dark: 0x8FB8EA)
  case "Elite Weekly": return WFStyle.dynamic(light: 0xA32F3A, dark: 0xF0747F)
  default: return WFStyle.accent
  }
}

/// The Nightwave screen: the season and the standing earned from the open challenges, then the challenges to tick off. Drawn inside
/// the scroll view of `DataScreen`. Android: `NightwaveScreen`.
struct NightwaveView: View {
  let answer: String
  @AppStorage("nightwaveDone") private var marks = ""
  @AppStorage("nightwaveHideDone") private var hideDone = false
  @State private var filter = NightwaveFilter.all

  var body: some View {
    // Redrawn on its own so that a challenge leaves the list soon after it ends.
    TimelineView(.periodic(from: .now, by: 30)) { context in
      let now = Int64(context.date.timeIntervalSince1970)
      if let page = try? parseNightwave(body: answer, stored: marks, nowUnix: now) {
        content(page, now: now)
      } else {
        ContentUnavailableView(t("noDataFound"), systemImage: "tray")
      }
    }
  }

  private func content(_ page: NightwavePage, now: Int64) -> some View {
    let shown = page.challenges.filter { filter.keeps($0) && !(hideDone && $0.done) }
    return LazyVStack(alignment: .leading, spacing: 10) {
      header(page)
      filters(page)
      ForEach(nightwaveKinds, id: \.self) { kind in
        let group = shown.filter { $0.kind == kind }
        if !group.isEmpty {
          HomeSectionHeader(title: td(kind))
          ForEach(group, id: \.id) { challenge in
            ChallengeCard(challenge: challenge, now: now) {
              marks = nightwaveSetDone(
                stored: marks, id: challenge.id, expiry: challenge.expiry, done: !challenge.done,
                nowUnix: Int64(Date().timeIntervalSince1970))
            }
          }
        }
      }
      if shown.isEmpty {
        // Empty because everything is ticked and hidden, or because there is nothing.
        let allDone = page.challenges.contains(where: filter.keeps)
        ContentUnavailableView(t(allDone ? "nightwaveAllDone" : "noDataFound"), systemImage: allDone ? "checkmark.seal" : "tray")
          .padding(.top, 24)
      }
    }.padding(12)
  }

  private func header(_ page: NightwavePage) -> some View {
    VStack(alignment: .leading, spacing: 12) {
      HStack(alignment: .firstTextBaseline) {
        if let season = page.season { Text(tf("seasonNumber", Int(season))).font(.title2.weight(.heavy)) }
        Spacer(minLength: 8)
        HStack(spacing: 5) {
          Image(systemName: "clock").accessibilityHidden(true)
          Countdown(expiry: page.expiry)
        }.font(.subheadline)
      }
      VStack(alignment: .leading, spacing: 6) {
        Text(tf("nightwaveStanding", Int(page.pointsDone), Int(page.pointsTotal))).font(.headline.monospacedDigit())
        ProgressView(value: Double(page.pointsDone), total: Double(max(page.pointsTotal, 1))).tint(WFStyle.accent)
        Text(tf("checklistProgress", Int(page.done), page.challenges.count)).font(.footnote).foregroundStyle(.white.opacity(0.7))
      }
    }
    .foregroundStyle(.white)
    .padding(16)
    .padding(.top, 44)
    .background {
      ZStack {
        Color.black
        ThumbnailImage(url: URL(string: page.image), contentMode: .fill, maxPixelSize: 1200)
        LinearGradient(colors: [.black.opacity(0.25), .black.opacity(0.85)], startPoint: .top, endPoint: .bottom)
      }
      .accessibilityHidden(true)
    }
    .clipShape(RoundedRectangle(cornerRadius: 12))
  }

  private func filters(_ page: NightwavePage) -> some View {
    VStack(alignment: .trailing, spacing: 8) {
      // The number on a segment is what is still to do there.
      Picker(t("nightwave"), selection: $filter) {
        ForEach(NightwaveFilter.allCases, id: \.self) { value in
          Text("\(t(value.rawValue)) (\(page.challenges.filter { value.keeps($0) && !$0.done }.count))").tag(value)
        }
      }.pickerStyle(.segmented)
      Toggle(t("nightwaveHideDone"), isOn: $hideDone).font(.subheadline).tint(WFStyle.accent).padding(.horizontal, 4)
    }
  }
}

/// One challenge; a tap anywhere on the card ticks it or takes the tick back.
private struct ChallengeCard: View {
  let challenge: NightwaveChallenge
  let now: Int64
  let toggle: () -> Void

  var body: some View {
    let color = kindColor(challenge.kind)
    Button(action: toggle) {
      WFCard {
        HStack(spacing: 12) {
          ThumbnailImage(url: URL(string: challenge.image), maxPixelSize: 192, showsPlaceholder: false)
            .frame(width: 40, height: 40)
            .frame(width: 52, height: 52)
            .background(WFStyle.artwork, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(color.opacity(0.5)))
            .accessibilityHidden(true)
          VStack(alignment: .leading, spacing: 4) {
            Text(challenge.title).font(.headline).strikethrough(challenge.done)
            Text(challenge.desc).font(.subheadline).foregroundStyle(.secondary)
            HStack(spacing: 10) {
              Text("+\(challenge.points.formatted())").foregroundStyle(color)
              // Plain text, not `Countdown`: a timeline of its own takes all the width the row offers.
              if let expiry = challenge.expiry, let left = countdown(expiry: expiry, nowUnix: now) {
                Label(left, systemImage: "clock").labelStyle(.titleAndIcon).foregroundStyle(.secondary)
              }
            }.font(.caption.weight(.bold).monospacedDigit())
          }
          .multilineTextAlignment(.leading)
          .frame(maxWidth: .infinity, alignment: .leading)
          Image(systemName: challenge.done ? "checkmark.circle.fill" : "circle").font(.title2)
            .foregroundStyle(challenge.done ? WFStyle.accent : Color.secondary)
            .accessibilityHidden(true)
        }
      }
      .opacity(challenge.done ? 0.55 : 1)
      .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
    .accessibilityAddTraits(challenge.done ? .isSelected : [])
  }
}
