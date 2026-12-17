package com.wfhub.cagatayldzz.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import uniffi.wfhub_core.ratingReviewUrl

/** Pick stars and Submit, then a thank-you with a button to write a review in Google Play. [onClose] gets `true` when the player gave stars. */
@Composable
fun RatingDialog(onClose: (rated: Boolean) -> Unit) {
  val colors = MaterialTheme.colorScheme
  val context = LocalContext.current
  var stars by remember { mutableIntStateOf(0) }
  var submitted by remember { mutableStateOf(false) }
  AlertDialog(
    onDismissRequest = { if (!submitted) onClose(false) },
    title = { Text(t(if (submitted) "ratingThanks" else "ratingTitle"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
    text = {
      Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(t(if (submitted) "ratingWriteHint" else "ratingHint"), color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          for (value in 1..5) {
            val label = tf("ratingStars", value)
            Icon(
              Icons.Filled.Star, null,
              tint = if (value > stars) colors.onSurfaceVariant.copy(alpha = 0.35f) else if (submitted) Color(0xFFF29A2E) else colors.primary,
              modifier = Modifier.size(40.dp).semantics { contentDescription = label }.clickable(enabled = !submitted) { stars = value },
            )
          }
        }
      }
    },
    confirmButton = {
      if (submitted) {
        TextButton({
          context.startActivity(Intent(Intent.ACTION_VIEW, ratingReviewUrl("android").toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
          onClose(true)
        }) { Text(t("ratingWrite")) }
      } else {
        TextButton({ submitted = true }, enabled = stars > 0) { Text(t("ratingSubmit")) }
      }
    },
    dismissButton = { TextButton({ onClose(submitted) }) { Text(t(if (submitted) "ok" else "ratingCancel")) } },
  )
}
