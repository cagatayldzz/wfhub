import AppTrackingTransparency
import GoogleMobileAds
import SwiftUI
import UserMessagingPlatform

@MainActor
final class AdsManager: ObservableObject {
  @Published private(set) var ready = false
  @Published private(set) var privacyOptionsRequired = false
  private var started = false
  private var sdkStarted = false
  private var loadedWidth: CGFloat = 0
  private(set) lazy var banner: BannerView = {
    let view = BannerView()
    #if DEBUG
      view.adUnitID = "ca-app-pub-3940256099942544/2435281174"
    #else
      view.adUnitID = "ca-app-pub-6626336739486650/9106298353"
    #endif
    view.delegate = bannerDelegate
    return view
  }()
  private let bannerDelegate = BannerDelegate()

  // Loads once per width; the same BannerView is reused so scrolling never creates new ad requests.
  func loadBanner(width: CGFloat) {
    guard ready, width != loadedWidth else { return }
    loadedWidth = width
    banner.rootViewController =
      UIApplication.shared.connectedScenes
      .compactMap { ($0 as? UIWindowScene)?.keyWindow?.rootViewController }.first
    banner.adSize = currentOrientationAnchoredAdaptiveBanner(width: width)
    banner.load(Request())
  }

  func prepare() async {
    guard !started else { return }
    started = true
    do {
      try await ConsentInformation.shared.requestConsentInfoUpdate(with: RequestParameters())
      try await ConsentForm.loadAndPresentIfRequired(from: nil)
    } catch {
      adLog("Ad privacy update failed: \(error.localizedDescription)")
    }
    privacyOptionsRequired = ConsentInformation.shared.privacyOptionsRequirementStatus == .required
    await startAdsIfAllowed()
  }

  func showPrivacyOptions() async {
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
      return
    }
    if !sdkStarted {
      if ATTrackingManager.trackingAuthorizationStatus == .notDetermined {
        await ATTrackingManager.requestTrackingAuthorization()
      }
      await MobileAds.shared.start()
      sdkStarted = true
    }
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
  // The banner follows the width its parent offers, not the screen: on iPhone Duo the side tab bar makes the content narrower than the screen.
  @State private var available: CGFloat = 0

  var body: some View {
    let width = min(max(available, 200), 728)
    Group {
      if available > 0 {
        BannerContainer(banner: ads.banner)
          .frame(width: width, height: currentOrientationAnchoredAdaptiveBanner(width: width).size.height)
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
