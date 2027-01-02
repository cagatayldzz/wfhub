package com.wfhub.cagatayldzz.data

import com.wfhub.cagatayldzz.BuildConfig
import kotlinx.coroutines.CancellationException
import uniffi.wfhub_core.Verdict
import uniffi.wfhub_core.WorldStateProvider
import uniffi.wfhub_core.WorldStateRouter
import uniffi.wfhub_core.providerFromSetting

/**
 * The live game state. Which addresses are asked, in which order, and whether an answer is good enough is decided by the Rust core
 * (`WorldStateRouter`: first party first and the community API as its one fallback, or only the community API, see
 * `wfhub-core/src/provider.rs`); this does the requests.
 */
object WorldState {
  /** The choices, in the order they are listed. */
  val providers = listOf(WorldStateProvider.WF_HUB, WorldStateProvider.LEGACY)

  fun name(provider: WorldStateProvider) = if (provider == WorldStateProvider.WF_HUB) "WFHub" else "WarframeStat.us"

  /** The provider of a stored choice; `null` is the one the app was built with. */
  fun provider(choice: String?): WorldStateProvider = providerFromSetting(choice ?: BuildConfig.WORLDSTATE_PROVIDER)

  /** An answer of one section: `stale` when only an old copy of the game state could be had. */
  class Answer(val body: String, val provider: WorldStateProvider, val stale: Boolean)

  @Volatile private var router = WorldStateRouter(providerFromSetting(BuildConfig.WORLDSTATE_PROVIDER))

  /** Applies the device's own choice (`"wfhub"` or `"legacy"`); `null` keeps the one the app was built with. */
  fun configure(override: String?) {
    router = WorldStateRouter(provider(override))
  }

  /**
   * A section of the game state. Each provider is asked once (only a request that got no answer is sent again); the fallback is only for failures another provider may not
   * have (timeouts, 429, 5xx) and for a first-party copy that is stale. Throws when nothing answered.
   */
  suspend fun get(platform: String, endpoint: String): Answer {
    val router = router
    var staleAnswer: Answer? = null
    var failure: Exception? = null
    for (candidate in router.plan(platform, endpoint, System.currentTimeMillis())) {
      val answer = Http.request(candidate.url, retryStatuses = false)
      when (router.judge(candidate.provider, answer.status?.toUShort(), answer.stale, System.currentTimeMillis())) {
        Verdict.ACCEPT -> return Answer(answer.body.orEmpty(), candidate.provider, false)
        Verdict.ACCEPT_STALE -> if (staleAnswer == null) staleAnswer = Answer(answer.body.orEmpty(), candidate.provider, true)
        Verdict.FALLBACK -> if (failure == null) failure = answer.failure()
        // A stale copy that is already in hand is still better than this error.
        Verdict.FAIL -> return staleAnswer ?: throw answer.failure()
      }
    }
    return staleAnswer ?: throw (failure ?: IllegalStateException("no provider answered"))
  }

  /** `get`, but a failure is `null` (one failed section must not fail a whole screen). */
  suspend fun getOrNull(platform: String, endpoint: String): Answer? =
    try {
      get(platform, endpoint)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }
}
