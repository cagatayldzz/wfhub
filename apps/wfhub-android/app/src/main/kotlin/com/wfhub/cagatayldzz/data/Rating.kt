package com.wfhub.cagatayldzz.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import uniffi.wfhub_core.ratingAfterCancel
import uniffi.wfhub_core.ratingAfterLaunch
import uniffi.wfhub_core.ratingAfterStars
import uniffi.wfhub_core.ratingDecode
import uniffi.wfhub_core.ratingEncode
import uniffi.wfhub_core.ratingIsDue

/**
 * The stars window ("Enjoying WFHub?"): when it comes up is decided by the shared core (`ratingIsDue`: after a few launches over a few days, a
 * few times at most, never after a rating); this keeps the stored state and opens the window, by itself on the home tab and from Settings.
 * The same as `RatingCenter` of the iOS app.
 */
class Rating(private val prefs: SharedPreferences) {
  var open by mutableStateOf(false)
    private set
  private var byHand = false

  private var state
    get() = ratingDecode(prefs.getString(KEY, "") ?: "")
    set(value) = prefs.edit().putString(KEY, ratingEncode(value)).apply()

  private fun today(): Int = Math.floorDiv(System.currentTimeMillis(), 86_400_000L).toInt()

  /** Counts this launch (once per run of the app). */
  fun countLaunch() {
    if (counted) return
    counted = true
    state = ratingAfterLaunch(state, today())
  }

  /** Opens the window when it is time. */
  fun askIfDue() {
    if (open || !ratingIsDue(state, today())) return
    byHand = false
    open = true
  }

  /** The Settings row: opens the window whatever the record says. */
  fun openByHand() {
    byHand = true
    open = true
  }

  fun close(rated: Boolean) {
    open = false
    // A Cancel of a window the player opened from Settings is not an ask that was made.
    if (byHand && !rated) return
    state = if (rated) ratingAfterStars(state, today()) else ratingAfterCancel(state, today())
  }

  private companion object {
    const val KEY = "ratingState"
    var counted = false
  }
}
