package com.wfhub.cagatayldzz.ui.screens

import android.content.Context
import android.content.Intent

/** The addresses of the "About" rows in the settings. */
object AboutLinks {
  const val STORE = "https://play.google.com/store/apps/details?id=com.wfhub.cagatayldzz"
  const val WEBSITE = "https://wfhub.cagatayldzz.com"
  const val SOURCE = "https://github.com/cagatayldzz/wfhub"

  /** Offers the store link to the apps that can send text. */
  fun share(context: Context) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, STORE)
    context.startActivity(Intent.createChooser(send, null))
  }
}
