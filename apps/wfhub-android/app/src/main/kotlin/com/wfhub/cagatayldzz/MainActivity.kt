package com.wfhub.cagatayldzz

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wfhub.cagatayldzz.data.AppIcons
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.ui.WFHubApp
import com.wfhub.cagatayldzz.widget.WFWidget

class MainActivity : ComponentActivity() {
  /** The screen a tapped widget asked for, until it is shown. */
  private var widgetScreen by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val settings = Settings(applicationContext)
    val previewOnboarding = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 &&
      intent.getBooleanExtra("onboarding", false)
    // Ads only once it is known that they were not bought away.
    com.wfhub.cagatayldzz.billing.RemoveAds.start(this) { com.wfhub.cagatayldzz.ads.Ads.prepare(this) }
    // Not again when the activity is rebuilt or brought back from the recent apps.
    if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
      widgetScreen = intent.getStringExtra(EXTRA_WIDGET)
    }
    setContent { WFHubApp(settings, previewOnboarding, widgetScreen) { widgetScreen = null } }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    widgetScreen = intent.getStringExtra(EXTRA_WIDGET)
  }

  override fun onResume() {
    super.onResume()
    com.wfhub.cagatayldzz.billing.RemoveAds.loadProduct()
    com.wfhub.cagatayldzz.billing.RemoveAds.refresh()
  }

  override fun onStop() {
    super.onStop()
    WFWidget.appLeft(applicationContext)
    if (!isChangingConfigurations) AppIcons.apply(applicationContext)
  }

  companion object {
    const val EXTRA_WIDGET = "widget"
  }
}
