package com.wfhub.cagatayldzz.ads

import android.app.Activity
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

private const val TAG = "WFHubAds"

/** What iOS's `AdsManager` does: asks for consent (Google's UMP), then starts the Mobile Ads SDK; `ready` says banners may load. */
object Ads {
  var ready by mutableStateOf(false)
    private set
  var privacyOptionsRequired by mutableStateOf(false)
    private set
  private var started = false
  private var sdkStarted = false

  fun prepare(activity: Activity) {
    if (started) return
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
      ready = false
      return
    }
    if (!sdkStarted) {
      sdkStarted = true
      MobileAds.initialize(activity.applicationContext)
    }
    ready = true
  }
}

/** The adaptive banner of the Home screen; it follows the width it is given (up to 728dp), like iOS's `HomeAdBanner`. */
@Composable
fun HomeAdBanner(modifier: Modifier = Modifier) {
  BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    val width = maxWidth.value.toInt().coerceIn(200, 728)
    val context = LocalContext.current
    val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width) }
    Box(Modifier.heightIn(min = size.height.dp)) {
      AndroidView(
        factory = { ctx ->
          AdView(ctx).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            setAdSize(size)
            adListener = object : AdListener() {
              override fun onAdLoaded() { Log.d(TAG, "Ad loaded") }
              override fun onAdFailedToLoad(error: LoadAdError) { Log.w(TAG, "Ad failed: ${error.message}") }
            }
            loadAd(AdRequest.Builder().build())
          }
        },
        onRelease = { it.destroy() },
      )
    }
  }
}
