import SwiftUI

/// The look of the app (not the icon). A theme sets the accent colour, the main button, the titles, the tone of the pictures
/// that come from the server (the activity icons), and a faint layer behind the screens: a glow at the top, drifting
/// particles (snow, sparks, spores...) and a few soft symbols. Kept in `UserDefaults` under `colorTheme`.
enum AppTheme: String, CaseIterable {
  case standard, tau, winter, newYear
  case grineer, corpus, infested, orokin, sentient, void, duviri, hex, cetus
  case stalker, narmer, murmur, scaldra, techrot, anarchs
  case halloween, valentine, ramadan

  static let storageKey = "colorTheme"

  /// The theme chosen now (read where the views cannot observe it, like the texts).
  static var current: AppTheme {
    AppTheme(rawValue: UserDefaults.standard.string(forKey: storageKey) ?? "") ?? .standard
  }

  /// The picker's groups, in order: the key of the heading (none for the first) and the themes in it.
  /// Updates are the themes of an update or expansion; the Orokin Era is the ancient side of the lore (the Orokin, the Sentients
  /// who fought them in the Old War, and the Void they sailed); factions are the enemies of today.
  static let groups: [(titleKey: String?, themes: [AppTheme])] = [
    (nil, [.standard]),
    ("themeGroupUpdates", [.tau, .hex, .duviri, .cetus]),
    ("themeGroupFactions", [.grineer, .corpus, .infested, .stalker, .narmer, .murmur, .scaldra, .techrot, .anarchs]),
    ("themeGroupOrokin", [.orokin, .sentient, .void]),
    ("themeGroupSeasonal", [.winter, .newYear, .halloween, .valentine, .ramadan])
  ]

  /// The key of its name in `Localizable.strings`.
  var nameKey: String {
    switch self {
    case .standard: return "themeDefault"
    case .tau: return "themeTau"
    case .winter: return "themeWinter"
    case .newYear: return "themeNewYear"
    case .grineer: return "themeGrineer"
    case .corpus: return "themeCorpus"
    case .infested: return "themeInfested"
    case .orokin: return "themeOrokin"
    case .sentient: return "themeSentient"
    case .void: return "themeVoid"
    case .duviri: return "themeDuviri"
    case .hex: return "themeHex"
    case .cetus: return "themeCetus"
    case .stalker: return "themeStalker"
    case .narmer: return "themeNarmer"
    case .murmur: return "themeMurmur"
    case .scaldra: return "themeScaldra"
    case .techrot: return "themeTechrot"
    case .anarchs: return "themeAnarchs"
    case .halloween: return "themeHalloween"
    case .valentine: return "themeValentine"
    case .ramadan: return "themeRamadan"
    }
  }

  var iconName: String {
    switch self {
    case .standard: return "paintbrush.fill"
    case .tau: return "suit.spade.fill"
    case .winter: return "snowflake"
    case .newYear: return "gift.fill"
    case .grineer: return "flame.fill"
    case .corpus: return "cpu"
    case .infested: return "ladybug.fill"
    case .orokin: return "sparkles"
    case .sentient: return "eye.fill"
    case .void: return "moon.stars.fill"
    case .duviri: return "wind"
    case .hex: return "headphones"
    case .cetus: return "sun.horizon.fill"
    case .stalker: return "scope"
    case .narmer: return "crown.fill"
    case .murmur: return "mountain.2.fill"
    case .scaldra: return "shield.lefthalf.filled"
    case .techrot: return "tv.fill"
    case .anarchs: return "flag.fill"
    case .halloween: return "theatermasks.fill"
    case .valentine: return "heart.fill"
    case .ramadan: return "moon.fill"
    }
  }

  /// Particles drifting behind the screens.
  struct Particles {
    let dark: UInt32
    let light: UInt32
    var rising = false
    var count = 12
    var speed: ClosedRange<CGFloat> = 22...52
    var opacity = 1.0
    /// How much taller than wide each particle is (rain falls in streaks).
    var stretch: CGFloat = 1
  }

  struct Look {
    /// The accent colour in the light and the dark look, the main button, the text on it, and the titles.
    let accentLight: UInt32
    let accentDark: UInt32
    let face: UInt32
    var onFace: UInt32 = 0x000000
    let title: UInt32
    /// How far the hue of the gold pictures from the server is turned (degrees), and how much colour they keep.
    let hue: Double
    var saturation = 1.0
    /// The glow at the top of the screen (`nil` for none), as colour and strength in the dark and the light look.
    var glow: (color: UInt32, dark: Double, light: Double)?
    var particles: Particles?
    /// Soft symbols placed around the screen, in order.
    var symbols: [String] = []
  }

  var look: Look {
    switch self {
    case .standard:
      return Look(accentLight: 0x735409, accentDark: 0xE0C773, face: 0xE0C773, title: 0xD4BA70, hue: 0)
    case .tau:
      // From the official Tau page: coral red (menu, tab underline), the deep red glow of the logo, black and warm brown.
      return Look(
        accentLight: 0xB8302A, accentDark: 0xE85850, face: 0xE85850, onFace: 0x14090A, title: 0xF3D9A8, hue: -45,
        glow: (0x8A2A1E, 0.3, 0.14),
        particles: Particles(dark: 0xFF9A5A, light: 0xC8602A, rising: true, count: 8, speed: 8...20),
        symbols: ["🃏", "♠️", "🎲", "♦️", "🃏", "🎰", "♠️", "🎲", "♦️", "🃏", "♠️"])
    case .winter:
      return Look(
        accentLight: 0x2F7DB8, accentDark: 0x7CC4EE, face: 0x7CC4EE, title: 0x7CC4EE, hue: 150,
        glow: (0x7FD4F2, 0.16, 0.22), particles: Particles(dark: 0xFFFFFF, light: 0x8CBFE0, count: 18))
    case .newYear:
      return Look(
        accentLight: 0xC48F1E, accentDark: 0xF2C14E, face: 0xD94452, onFace: 0xFFF6E8, title: 0xF2C14E, hue: -45,
        glow: (0xD94452, 0.16, 0.12), particles: Particles(dark: 0xFFFFFF, light: 0x8CBFE0, count: 18, opacity: 0.6),
        symbols: ["🎄", "⭐️", "🎅", "🎁", "🦌", "✨", "🔔", "🎄", "⛄️", "🎁", "⭐️"])
    case .grineer:
      return Look(
        accentLight: 0xB4501A, accentDark: 0xE0732B, face: 0xE0732B, title: 0xE8894A, hue: -20,
        glow: (0xC4501A, 0.2, 0.14), particles: Particles(dark: 0xFFB070, light: 0xE0732B, rising: true, count: 10, speed: 30...60),
        symbols: ["⚙️", "🔥", "⚙️", "🔧"])
    case .corpus:
      return Look(
        accentLight: 0x0E8FA8, accentDark: 0x4FD8F0, face: 0x4FD8F0, title: 0x7FE3F5, hue: 140,
        glow: (0x2BC4E0, 0.16, 0.14), particles: Particles(dark: 0x9FEFFF, light: 0x2BA8C4, rising: true, count: 9, speed: 14...30))
    case .infested:
      return Look(
        accentLight: 0x3D8A22, accentDark: 0x8BD04A, face: 0x8BD04A, title: 0xA6DC6C, hue: 75,
        glow: (0x8A1F3D, 0.24, 0.14), particles: Particles(dark: 0xA6DC6C, light: 0x5C9A2E, rising: true, count: 10, speed: 12...28),
        symbols: ["☣️", "🦠", "☣️"])
    case .orokin:
      return Look(
        accentLight: 0x8C6B1F, accentDark: 0xF0D98A, face: 0xF0D98A, title: 0xF5E2A0, hue: 0,
        glow: (0xFFE9A8, 0.14, 0.2), particles: Particles(dark: 0xFFE08F, light: 0xC9A23A, rising: true, count: 10, speed: 10...24))
    case .sentient:
      return Look(
        accentLight: 0x7A3FC4, accentDark: 0xB98CF2, face: 0xB98CF2, title: 0xC9A8F5, hue: -140,
        glow: (0x6F3FD0, 0.22, 0.14), particles: Particles(dark: 0x5FE0D0, light: 0x2BA89A, rising: true, count: 10, speed: 14...34))
    case .void:
      return Look(
        accentLight: 0x5B3FA8, accentDark: 0x9B7BE8, face: 0x9B7BE8, title: 0xB59CF0, hue: -150,
        glow: (0x3A1F7A, 0.34, 0.16), particles: Particles(dark: 0xB9A0FF, light: 0x7A5AD0, rising: true, count: 12, speed: 12...30))
    case .duviri:
      return Look(
        accentLight: 0x8A6A3C, accentDark: 0xD9B98A, face: 0xD9B98A, title: 0xE6CBA0, hue: 0, saturation: 0.6,
        glow: (0xE8C99A, 0.1, 0.18), particles: Particles(dark: 0xF1DDBA, light: 0xC9A870, count: 7, speed: 12...26))
    case .hex:
      // From the official 1999 page: mint (menu, main button), amber headlines, sand tab underline, black, orange sparks.
      return Look(
        accentLight: 0x2E8A78, accentDark: 0xA8E8E0, face: 0xA8E8E0, title: 0xF8B828, hue: 125,
        glow: (0x8A5A14, 0.24, 0.12),
        particles: Particles(dark: 0xF8A030, light: 0xC8701A, rising: true, count: 8, speed: 24...50),
        symbols: ["💾", "📼", "🕹️", "✨", "📼", "💾"])
    case .cetus:
      return Look(
        accentLight: 0xC0601A, accentDark: 0xFF9B4A, face: 0xFF9B4A, title: 0xFFB070, hue: -23,
        glow: (0xFF7A3A, 0.22, 0.16), particles: Particles(dark: 0xFFD08A, light: 0xE0902A, rising: true, count: 8, speed: 8...20))
    case .stalker:
      // The assassin: shiny grey, an ominous jade glow (Jade Shadows), his bow, scythe and knives.
      return Look(
        accentLight: 0x4A5666, accentDark: 0xC4CCD8, face: 0x9AA6B6, title: 0xD8DEE6, hue: 0, saturation: 0.12,
        glow: (0x2E5A44, 0.3, 0.14),
        particles: Particles(dark: 0x7FD6A0, light: 0x3E8A62, rising: true, count: 6, speed: 8...18),
        symbols: ["🏹", "🗡️", "💀", "🏹", "🗡️"])
    case .narmer:
      // Golden veils and red Sentient holograms of Ballas's empire.
      return Look(
        accentLight: 0xA8761A, accentDark: 0xE8B84A, face: 0xD43A3A, onFace: 0xFFF1D6, title: 0xF0C860, hue: 0,
        glow: (0x8A1A20, 0.28, 0.14),
        particles: Particles(dark: 0xE05050, light: 0xB02828, rising: true, count: 8, speed: 8...20),
        symbols: ["👁️", "✨", "👁️", "🔻", "✨"])
    case .murmur:
      // Calcified stone constructs of the Void's Indifference: ash, sand, megaliths.
      return Look(
        accentLight: 0x7A6A52, accentDark: 0xCDBFA6, face: 0xB8A890, title: 0xE0D2B4, hue: 0, saturation: 0.3,
        glow: (0x4A3A2A, 0.3, 0.14),
        particles: Particles(dark: 0xD8C8A8, light: 0x9A8864, count: 8, speed: 10...22),
        symbols: ["🗿", "⏳", "🗿", "🪨"])
    case .scaldra:
      // Höllvanian soldiers in 1999: acid-bright Efervon green, olive and khaki, the sun and the moon.
      return Look(
        accentLight: 0x5E8A12, accentDark: 0xC6FF3A, face: 0xC6FF3A, title: 0xD8D08A, hue: 55,
        glow: (0x3A5A1A, 0.28, 0.14),
        particles: Particles(dark: 0xC6FF3A, light: 0x7AA81A, rising: true, count: 8, speed: 10...24),
        symbols: ["☀️", "🌙", "🪖", "☢️", "☀️", "🌙"])
    case .techrot:
      // Organic decay in retro machinery: rotten flesh pink, CRT cyan, old screens and keyboards.
      return Look(
        accentLight: 0xB03A5A, accentDark: 0xE0708A, face: 0xE0708A, title: 0x8FD8C8, hue: -63,
        glow: (0x6A2A3A, 0.3, 0.14),
        particles: Particles(dark: 0x8FD8C8, light: 0x3E9A88, rising: true, count: 8, speed: 14...34),
        symbols: ["📺", "🖥️", "⌨️", "🦠", "📺", "🖥️"])
    case .anarchs:
      // Dax rebels of Perita: patina teal and brass, flags and smoke of a revolt.
      return Look(
        accentLight: 0x1F8A76, accentDark: 0x42C0A0, face: 0xC8873A, title: 0xE8C88A, hue: 105,
        glow: (0x1E5A4E, 0.3, 0.14),
        particles: Particles(dark: 0xD8B070, light: 0xA8782A, count: 8, speed: 10...24),
        symbols: ["🏴", "✊", "⚔️", "🏴", "✊"])
    case .halloween:
      return Look(
        accentLight: 0xD9570A, accentDark: 0xFF7A1A, face: 0xFF7A1A, title: 0xFF9A4A, hue: -20,
        glow: (0x7A2BD0, 0.24, 0.12),
        symbols: ["🎃", "🦇", "🕸️", "👻", "🦇", "🎃", "🕯️", "🕸️", "🦇", "👻", "🎃"])
    case .valentine:
      return Look(
        accentLight: 0xC2185B, accentDark: 0xFF6FA5, face: 0xFF6FA5, title: 0xFF9CC0, hue: -68,
        glow: (0xFF4F8B, 0.2, 0.14), particles: Particles(dark: 0xFF9CC0, light: 0xE0507F, rising: true, count: 8, speed: 14...30),
        symbols: ["💖", "💘", "🌹", "💌", "💖", "💘", "🌹", "💖", "💌", "💘", "💖"])
    case .ramadan:
      return Look(
        accentLight: 0x1F7A4D, accentDark: 0x4FD08F, face: 0x4FD08F, title: 0xF2C14E, hue: 92,
        glow: (0x1F7A4D, 0.26, 0.14), particles: Particles(dark: 0xF2C14E, light: 0xC9A23A, rising: true, count: 7, speed: 8...20),
        symbols: ["🌙", "⭐️", "🏮", "🕌", "✨", "🌙", "🏮", "⭐️", "✨", "🕌", "⭐️"])
    }
  }

  var accent: Color { WFStyle.dynamic(light: look.accentLight, dark: look.accentDark) }
  var face: Color { Color(hex: look.face) }
  var onFace: Color { Color(hex: look.onFace) }
  var title: Color { Color(hex: look.title) }
  var hueShift: Angle { .degrees(look.hue) }
  var saturation: Double { look.saturation }
}

/// The layer of the chosen theme, drawn behind the screens (it takes no touches).
struct ThemeOverlay: View {
  let theme: AppTheme
  @Environment(\.colorScheme) private var colorScheme
  @Environment(\.accessibilityReduceMotion) private var reduceMotion

  /// Where the symbols go (as fractions of the screen), how big and how much they lean.
  private static let places: [(x: Double, y: Double, size: CGFloat, angle: Double)] = [
    (0.14, 0.25, 54, -8), (0.50, 0.07, 30, 10), (0.86, 0.25, 56, 8), (0.08, 0.40, 40, -12), (0.92, 0.42, 52, 6),
    (0.50, 0.30, 26, 0), (0.10, 0.68, 34, 14), (0.88, 0.70, 58, 6), (0.18, 0.90, 50, -6), (0.62, 0.92, 38, 10),
    (0.80, 0.55, 24, -10)
  ]

  var body: some View {
    let look = theme.look
    let dark = colorScheme == .dark
    if look.glow != nil || look.particles != nil || !look.symbols.isEmpty {
      GeometryReader { geometry in
        ZStack {
          if let glow = look.glow {
            LinearGradient(colors: [Color(hex: glow.color).opacity(dark ? glow.dark : glow.light), .clear], startPoint: .top, endPoint: .bottom)
              .frame(height: 280)
              .frame(maxHeight: .infinity, alignment: .top)
          }
          ForEach(Array(look.symbols.enumerated()), id: \.offset) { index, symbol in
            let place = Self.places[index % Self.places.count]
            Text(symbol)
              .font(.system(size: place.size))
              .rotationEffect(.degrees(place.angle))
              .opacity(dark ? 0.16 : 0.2)
              .position(x: place.x * geometry.size.width, y: place.y * geometry.size.height)
          }
          if let particles = look.particles, !reduceMotion, !ProcessInfo.processInfo.isLowPowerModeEnabled {
            ParticleField(particles: particles, dark: dark).opacity(particles.opacity)
          }
        }
      }
      .ignoresSafeArea()
      .allowsHitTesting(false)
      .accessibilityHidden(true)
    }
  }
}
