import SwiftUI
import UIKit

extension WidgetSettings {
  var accent: Color {
    Color(
      uiColor: UIColor { traits in
        let hex = traits.userInterfaceStyle == .dark ? accentDark : accentLight
        return UIColor(
          red: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: 1)
      })
  }

  func text(_ key: String) -> String { translate(language: language, key: key) }
  func data(_ text: String) -> String { translateData(language: language, text: text) }
}

/// The background of every widget: the system's, with a faint glow of the theme at the top.
struct WidgetBackground: View {
  let accent: Color

  var body: some View {
    ZStack {
      Color(uiColor: .systemBackground)
      LinearGradient(colors: [accent.opacity(0.18), .clear], startPoint: .top, endPoint: .center)
    }
  }
}

/// The time left until `end`, ticking by itself: a clock within a day, days and hours before that.
struct Remaining: View {
  let end: Date
  let now: Date

  var body: some View {
    if end.timeIntervalSince(now) < 86_400 {
      Text(timerInterval: now...max(end, now), countsDown: true)
    } else {
      Text(end, style: .relative)
    }
  }
}
