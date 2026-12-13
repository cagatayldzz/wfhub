import Foundation

/// The live game state. Which addresses are asked, in which order, and whether an answer is good enough is decided by the Rust core
/// (`WorldStateRouter`: the first-party API first and the community API as its one fallback, or only the community API, see
/// `crates/wfhub-core/src/provider.rs`); this does the requests.
enum WorldState {
  /// An answer of one section: `stale` when only an old copy of the game state could be had.
  struct Answer {
    let text: String
    let provider: WorldStateProvider
    let stale: Bool
  }

  private struct Failure: LocalizedError {
    let status: Int?
    let underlying: Error?
    var errorDescription: String? {
      if let underlying { return underlying.localizedDescription }
      return HTTPURLResponse.localizedString(forStatusCode: status ?? 0)
    }
  }

  /// `legacy` (api.warframestat.us) unless the app is built for the rollout (`WFHubWorldStateProvider` in Info.plist, set in
  /// project.yml: `wfhub`) or this device was switched (`defaults write ... worldStateProvider wfhub`). Rolling back is the old value.
  private static func configured() -> WorldStateProvider {
    let device = UserDefaults.standard.string(forKey: "worldStateProvider")
    let build = Bundle.main.object(forInfoDictionaryKey: "WFHubWorldStateProvider") as? String
    return providerFromSetting(value: device ?? build)
  }

  private static let router = WorldStateRouter(preferred: configured())

  private static var nowMs: Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

  /// A section of the game state. At most two requests, one per provider; the fallback is only for failures another provider may not
  /// have (timeouts, 429, 5xx) and for a first-party copy that is stale. Throws when nothing answered.
  static func get(platform: String, endpoint: String) async throws -> Answer {
    var stale: Answer?
    var failure: Error?
    for candidate in router.plan(platform: platform, endpoint: endpoint, nowMs: nowMs) {
      guard let url = URL(string: candidate.url) else { continue }
      let reply = await API.request(url)
      if reply.cancelled { throw CancellationError() }
      switch router.judge(provider: candidate.provider, status: reply.status.map(UInt16.init), stale: reply.stale, nowMs: nowMs) {
      case .accept:
        return Answer(text: String(decoding: reply.data ?? Data(), as: UTF8.self), provider: candidate.provider, stale: false)
      case .acceptStale:
        if stale == nil {
          stale = Answer(text: String(decoding: reply.data ?? Data(), as: UTF8.self), provider: candidate.provider, stale: true)
        }
      case .fallback:
        if failure == nil { failure = Failure(status: reply.status, underlying: reply.error) }
      case .fail:
        throw Failure(status: reply.status, underlying: reply.error)
      }
    }
    if let stale { return stale }
    throw failure ?? URLError(.cannotConnectToHost)
  }
}
