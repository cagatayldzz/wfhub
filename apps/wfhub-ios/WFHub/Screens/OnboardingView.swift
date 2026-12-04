import SwiftUI

/// The welcome screens of the first launch: the language (the one of the phone, or English when the phone's is not one of
/// ours, and it can be changed here), what the app offers, and the profile (Tenno name and platform).
struct OnboardingView: View {
  let onFinish: () -> Void
  @AppStorage("appLanguage") private var language = "system"
  @AppStorage("tennoName") private var storedName = "Tenno"
  @AppStorage("platform") private var storedPlatform = "pc"
  @State private var page = 0
  @State private var name = ""
  @State private var platform = "pc"
  @FocusState private var editingName: Bool
  private let lastPage = 2

  private static let languages: [(String, String)] = [
    ("de", "Deutsch"), ("en", "English"), ("es", "Español"), ("fr", "Français"),
    ("it", "Italiano"), ("ja", "日本語"), ("ko", "한국어"), ("pl", "Polski"),
    ("pt", "Português"), ("ru", "Русский"), ("th", "ไทย"), ("tr", "Türkçe"),
    ("uk", "Українська"), ("zh", "简体中文"), ("zh-Hant", "繁體中文")
  ]
  private static let platforms: [(String, String)] = [("pc", "PC"), ("xb1", "Xbox"), ("swi", "Nintendo Switch"), ("ps4", "PlayStation")]
  private let features: [(icon: String, key: String)] = [
    ("clock.arrow.circlepath", "onboardingCycles"),
    ("bolt.fill", "onboardingActivities"),
    ("bag.fill", "onboardingMarket"),
    ("book.fill", "onboardingCodex")
  ]

  /// The language shown as chosen: the one of the phone while nothing was picked.
  private var shownLanguage: String {
    language == "system" ? resolveLanguage(preferred: Locale.preferredLanguages) : language
  }

  var body: some View {
    ZStack {
      Color(uiColor: .systemBackground).ignoresSafeArea()
      VStack(spacing: 0) {
        TabView(selection: $page) {
          welcomePage.tag(0)
          featuresPage.tag(1)
          profilePage.tag(2)
        }
        .tabViewStyle(.page(indexDisplayMode: .never))
        HStack(spacing: 8) {
          ForEach(0...lastPage, id: \.self) { index in
            Capsule()
              .fill(index == page ? AppTheme.standard.accent : Color.secondary.opacity(0.35))
              .frame(width: index == page ? 22 : 8, height: 8)
          }
        }
        .animation(.easeInOut(duration: 0.2), value: page)
        .padding(.vertical, 18)
        .accessibilityHidden(true)
        Button {
          if page == lastPage {
            finish()
          } else {
            editingName = false
            withAnimation { page += 1 }
          }
        } label: {
          Text(page == lastPage ? t("onboardingStart") : t("onboardingNext")).font(.headline).foregroundStyle(AppTheme.standard.onFace)
            .frame(maxWidth: .infinity).padding(.vertical, 16)
            .background(AppTheme.standard.face).clipShape(RoundedRectangle(cornerRadius: 12))
        }
        .frame(maxWidth: 280)
        .padding(.horizontal, 40)
        .padding(.bottom, 24)
      }
      .frame(maxWidth: 480)
    }
    // Always the default look, whatever theme was saved.
    .tint(AppTheme.standard.accent)
    .onAppear {
      name = storedName == "Tenno" ? "" : storedName
      platform = storedPlatform
    }
  }

  private func finish() {
    let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
    storedName = trimmed.isEmpty ? "Tenno" : trimmed
    storedPlatform = platform
    // Keeps the language shown here, even when it is the one of the phone.
    language = shownLanguage
    onFinish()
  }

  private var welcomePage: some View {
    VStack(spacing: 16) {
      Spacer(minLength: 0)
      Image("Logo").resizable().scaledToFit()
        .frame(width: 120, height: 120).clipShape(RoundedRectangle(cornerRadius: 27))
        .accessibilityHidden(true)
      Text(t("onboardingWelcome"))
        .font(.system(size: 26, weight: .bold)).multilineTextAlignment(.center).padding(.top, 12)
      Menu {
        ForEach(Self.languages, id: \.0) { code, title in
          Button {
            language = code
          } label: {
            if shownLanguage == code { Label(title, systemImage: "checkmark") } else { Text(title) }
          }
        }
      } label: {
        HStack(spacing: 8) {
          Image(systemName: "globe").foregroundStyle(AppTheme.standard.accent)
          Text(Self.languages.first { $0.0 == shownLanguage }?.1 ?? "English").foregroundStyle(.primary)
          Image(systemName: "chevron.up.chevron.down").font(.system(size: 12, weight: .bold)).foregroundStyle(.secondary)
        }
        .font(.system(size: 16, weight: .semibold))
        .padding(.horizontal, 14).frame(minHeight: 44)
        .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 12))
      }
      .accessibilityLabel(t("onboardingLanguage"))
      .padding(.top, 20)
      Spacer(minLength: 0)
    }
    .padding(.horizontal, 24)
  }

  private var featuresPage: some View {
    VStack(spacing: 20) {
      Spacer(minLength: 0)
      Text(t("onboardingFeaturesTitle")).font(.system(size: 26, weight: .bold)).multilineTextAlignment(.center)
      VStack(spacing: 14) {
        ForEach(features, id: \.key) { feature in
          HStack(spacing: 16) {
            Image(systemName: feature.icon).font(.system(size: 22, weight: .semibold)).foregroundStyle(AppTheme.standard.accent)
              .frame(width: 52, height: 52).background(AppTheme.standard.accent.opacity(0.1)).clipShape(RoundedRectangle(cornerRadius: 12))
            Text(t(feature.key)).font(.system(size: 16, weight: .medium)).frame(maxWidth: .infinity, alignment: .leading)
          }
        }
      }
      .padding(.horizontal, 24).padding(.top, 8)
      Spacer(minLength: 0)
    }
  }

  private var profilePage: some View {
    VStack(spacing: 20) {
      Spacer(minLength: 0)
      Text(t("onboardingProfileTitle")).font(.system(size: 26, weight: .bold)).multilineTextAlignment(.center)
      VStack(spacing: 0) {
        HStack(spacing: 12) {
          Image(systemName: "person.crop.circle").font(.system(size: 17, weight: .semibold)).foregroundStyle(AppTheme.standard.accent)
            .frame(width: 34, height: 34).background(AppTheme.standard.accent.opacity(0.1)).clipShape(RoundedRectangle(cornerRadius: 9))
          TextField("Tenno", text: $name).textInputAutocapitalization(.never).autocorrectionDisabled()
            .font(.body.weight(.semibold)).focused($editingName).submitLabel(.done)
        }.padding(16)
        Divider().padding(.leading, 60)
        Menu {
          ForEach(Self.platforms, id: \.0) { code, title in
            Button {
              platform = code
            } label: {
              if platform == code { Label(title, systemImage: "checkmark") } else { Text(title) }
            }
          }
        } label: {
          HStack(spacing: 12) {
            Image(systemName: "gamecontroller").font(.system(size: 17, weight: .semibold)).foregroundStyle(AppTheme.standard.accent)
              .frame(width: 34, height: 34).background(AppTheme.standard.accent.opacity(0.1)).clipShape(RoundedRectangle(cornerRadius: 9))
            Text(t("platform")).foregroundStyle(.primary)
            Spacer()
            Text(Self.platforms.first { $0.0 == platform }?.1 ?? "PC").foregroundStyle(.secondary)
            Image(systemName: "chevron.up.chevron.down").font(.system(size: 12, weight: .bold)).foregroundStyle(.secondary)
          }.padding(16)
        }
      }
      .background(Color(uiColor: .secondarySystemBackground)).clipShape(RoundedRectangle(cornerRadius: 14))
      .padding(.horizontal, 24)
      Spacer(minLength: 0)
    }
    .onTapGesture { editingName = false }
  }
}
