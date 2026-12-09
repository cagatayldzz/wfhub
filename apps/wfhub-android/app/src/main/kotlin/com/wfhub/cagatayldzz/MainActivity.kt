package com.wfhub.cagatayldzz

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.ui.WFHubApp

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val settings = Settings(applicationContext)
    val previewOnboarding = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 &&
      intent.getBooleanExtra("onboarding", false)
    com.wfhub.cagatayldzz.ads.Ads.prepare(this)
    setContent { WFHubApp(settings, previewOnboarding) }
  }
}
