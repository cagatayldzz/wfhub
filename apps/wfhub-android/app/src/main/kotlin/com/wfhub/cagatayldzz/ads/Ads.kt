package com.wfhub.cagatayldzz.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.wfhub.cagatayldzz.BuildConfig
import com.wfhub.cagatayldzz.billing.RemoveAds

private const val TAG = "WFHubAds"

/** What iOS's `AdsManager` does: asks for consent (Google's UMP), then starts the Mobile Ads SDK; `ready` says banners may load. */
object Ads {
  private var sdkReady by mutableStateOf(false)
  val ready get() = sdkReady && !RemoveAds.owned
  var privacyOptionsRequired by mutableStateOf(false)
    private set
  private var started = false
  private var sdkStarted = false

  fun prepare(activity: Activity) {
    if (started || RemoveAds.owned || activity.isDestroyed) return
    started = true
    val consent = UserMessagingPlatform.getConsentInformation(activity)
    consent.requestConsentInfoUpdate(
      activity, ConsentRequestParameters.Builder().build(),
      {
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
          error?.let { Log.w(TAG, "Consent form failed: ${it.message}") }
          update(activity, consent)
        }
      },
      { error ->
        Log.w(TAG, "Ad privacy update failed: ${error.message}")
        update(activity, consent)
      },
    )
  }

  fun showPrivacyOptions(activity: Activity) {
    UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
      error?.let { Log.w(TAG, "Privacy options failed: ${it.message}") }
      update(activity, UserMessagingPlatform.getConsentInformation(activity))
    }
  }

  private fun update(activity: Activity, consent: ConsentInformation) {
    privacyOptionsRequired = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    if (!consent.canRequestAds()) {
      sdkReady = false
      return
    }
    if (sdkStarted) {
      sdkReady = true
      return
    }
    sdkStarted = true
    val context = activity.applicationContext
    val main = Handler(Looper.getMainLooper())
    // The SDK starts off the main thread (Google's advice; it can take long and would freeze the screen), and banners load only
    // once it says it is up.
    Thread {
      try {
        MobileAds.initialize(context) { main.post { sdkReady = true } }
      } catch (e: Throwable) {
        Log.w(TAG, "Mobile Ads did not start: ${e.message}")
        sdkStarted = false
      }
    }.start()
  }

  private var banner: AdView? = null
  private var bannerWidth = 0

  /** "Remove ads" was bought: the banner goes, and with `ready` false no other is made. */
  fun remove() {
    banner?.let {
      (it.parent as? ViewGroup)?.removeView(it)
      it.destroy()
    }
    banner = null
  }

  /**
   * The one banner of the app, kept as iOS does: scrolling the Home list away and back must not make a new ad request (or a
   * new view) every time. It is made again only when the width changes. It lives on the application context, so it never holds
   * on to a closed screen.
   */
  fun banner(context: Context, width: Int): AdView {
    val current = banner
    if (current != null && bannerWidth == width) return current
    current?.let { it.destroy() }
    return AdView(context.applicationContext).apply {
      adUnitId = BuildConfig.ADMOB_BANNER_ID
      setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context.applicationContext, width))
      adListener = object : AdListener() {
        override fun onAdLoaded() { if (BuildConfig.DEBUG) Log.d(TAG, "Ad loaded") }
        override fun onAdFailedToLoad(error: LoadAdError) { if (BuildConfig.DEBUG) Log.w(TAG, "Ad failed: ${error.message}") }
      }
      loadAd(AdRequest.Builder().build())
    }.also {
      banner = it
      bannerWidth = width
    }
  }
}

/** The adaptive banner of the Home screen; it follows the width it is given (up to 728dp), like iOS's `HomeAdBanner`. */
@Composable
fun HomeAdBanner(modifier: Modifier = Modifier) {
  BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    val width = maxWidth.value.toInt().coerceIn(200, 728)
    val context = LocalContext.current
    val view = remember(width) { Ads.banner(context, width) }
    val height = remember(view) { view.adSize?.height ?: 50 }
    // The ad stops while the app is in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { view.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { view.resume() }
    Box(Modifier.heightIn(min = height.dp)) {
      AndroidView(
        // The view outlives this item: leave the old parent first, or adding it again throws.
        factory = {
          (view.parent as? ViewGroup)?.removeView(view)
          view
        },
        onRelease = { (it.parent as? ViewGroup)?.removeView(it) },
      )
    }
  }
}
