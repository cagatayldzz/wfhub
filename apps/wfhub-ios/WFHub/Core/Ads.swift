import AppTrackingTransparency
import Combine
import GoogleMobileAds
import SwiftUI
import UserMessagingPlatform

@MainActor
final class AdsManager: ObservableObject {
  @Published private(set) var ready = false
  @Published private(set) var privacyOptionsRequired = false
  private var updatingAds = false
  private var consentFlowCompleted = false
  private var sdkStarted = false
  private var loadedWidth: CGFloat = 0
  private(set) lazy var banner: BannerView = {
    let view = BannerView()
    #if DEBUG || targetEnvironment(simulator)
      view.adUnitID = "ca-app-pub-3940256099942544/2435281174"
    #else
      view.adUnitID = "ca-app-pub-6626336739486650/9106298353"
    #endif
    view.delegate = bannerDelegate
    return view
  }()
  private let bannerDelegate = BannerDelegate()
  private var removal: AnyCancellable?

  init() {
    // Buying "Remove ads" takes the banner away at once; a refund brings ads back.
    removal = RemoveAds.shared.$owned.dropFirst().removeDuplicates().receive(on: DispatchQueue.main).sink { [weak self] owned in
      Task { @MainActor in
        if owned { self?.stopAds() } else { await self?.prepare() }
      }
    }
  }

  private func stopAds() {
    ready = false
    // No banner was made if no ad was ever loaded.
    guard loadedWidth != 0 else { return }
    loadedWidth = 0
    banner.isAutoloadEnabled = false
    banner.removeFromSuperview()
  }

  // Loads once per width; the same BannerView is reused so scrolling never creates new ad requests.
  func loadBanner(width: CGFloat) {
    guard ready, UIApplication.shared.applicationState == .active, width != loadedWidth else { return }
    guard let rootViewController = UIApplication.shared.connectedScenes
      .compactMap({ $0 as? UIWindowScene })
      .first(where: { $0.activationState == .foregroundActive && $0.keyWindow != nil })?
      .keyWindow?.rootViewController
    else { return }
    loadedWidth = width
    banner.rootViewController = rootViewController
    banner.adSize = largeAnchoredAdaptiveBanner(width: width)
    banner.load(Request())
  }

  func prepare() async {
    #if targetEnvironment(simulator)
      // AdMob's WebKit initialization can stall Simulator shutdown. Opt in when testing ads.
      guard ProcessInfo.processInfo.arguments.contains("--enable-test-ads") else { return }
    #endif
    guard !updatingAds, UIApplication.shared.applicationState == .active else { return }
    updatingAds = true
    defer { updatingAds = false }

    // Without ads there is nothing to ask consent for.
    await RemoveAds.shared.refresh()
    guard !RemoveAds.shared.owned else { return }

    if !consentFlowCompleted {
      do {
        try await ConsentInformation.shared.requestConsentInfoUpdate(with: RequestParameters())
        guard UIApplication.shared.applicationState == .active else { return }
        try await ConsentForm.loadAndPresentIfRequired(from: nil)
      } catch {
        adLog("Ad privacy update failed: \(error.localizedDescription)")
      }
      consentFlowCompleted = true
      privacyOptionsRequired = ConsentInformation.shared.privacyOptionsRequirementStatus == .required
    }
    await startAdsIfAllowed()
  }

  func showPrivacyOptions() async {
    guard privacyOptionsRequired, !updatingAds, UIApplication.shared.applicationState == .active else { return }
    updatingAds = true
    defer { updatingAds = false }

    do {
      try await ConsentForm.presentPrivacyOptionsForm(from: nil)
    } catch {
      adLog("Privacy options failed: \(error.localizedDescription)")
    }
    await startAdsIfAllowed()
  }

  private func startAdsIfAllowed() async {
    guard ConsentInformation.shared.canRequestAds else {
      ready = false
      loadedWidth = 0
      return
    }
    guard UIApplication.shared.applicationState == .active else { return }
    if !sdkStarted {
      if ATTrackingManager.trackingAuthorizationStatus == .notDetermined {
        await ATTrackingManager.requestTrackingAuthorization()
      }
      guard UIApplication.shared.applicationState == .active else { return }
      await MobileAds.shared.start()
      sdkStarted = true
    }
    guard UIApplication.shared.applicationState == .active, !RemoveAds.shared.owned else { return }
    ready = true
  }
}

/// Ad results are only logged in debug builds; release builds do no string work for them.
@inline(__always) private func adLog(_ message: @autoclosure () -> String) {
  #if DEBUG
    print(message())
  #endif
}

final class BannerDelegate: NSObject, BannerViewDelegate {
  func bannerViewDidReceiveAd(_ bannerView: BannerView) { adLog("Ad loaded") }
  func bannerView(_ bannerView: BannerView, didFailToReceiveAdWithError error: Error) {
    adLog("Ad failed: \(error.localizedDescription)")
  }
}

struct HomeAdBanner: View {
  @EnvironmentObject private var ads: AdsManager
  @Environment(\.scenePhase) private var scenePhase
  // The banner follows the width its parent offers, not the screen: on iPhone Duo the side tab bar makes the content narrower than the screen.
  @State private var available: CGFloat = 0

  var body: some View {
    let width = min(max(available, 200), 728)
    Group {
      if available > 0, scenePhase == .active {
        BannerContainer(banner: ads.banner)
          .frame(width: width, height: largeAnchoredAdaptiveBanner(width: width).size.height)
          .onAppear { ads.loadBanner(width: width) }
          .onChange(of: width) { _, newWidth in ads.loadBanner(width: newWidth) }
      } else {
        Color.clear.frame(height: 50)
      }
    }
    .frame(maxWidth: .infinity)
    .background(
      GeometryReader { proxy in
        Color.clear
          .onAppear { available = proxy.size.width }
          .onChange(of: proxy.size.width) { _, newWidth in available = newWidth }
      }
    )
  }
}

private struct BannerContainer: UIViewRepresentable {
  let banner: BannerView

  func makeUIView(context: Context) -> UIView {
    let host = UIView()
    banner.translatesAutoresizingMaskIntoConstraints = false
    host.addSubview(banner)
    NSLayoutConstraint.activate([
      banner.topAnchor.constraint(equalTo: host.topAnchor),
      banner.centerXAnchor.constraint(equalTo: host.centerXAnchor)
    ])
    return host
  }

  func updateUIView(_ host: UIView, context: Context) {}

  static func dismantleUIView(_ host: UIView, coordinator: ()) {
    host.subviews.forEach { $0.removeFromSuperview() }
  }
}
