package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.data.Http
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import uniffi.wfhub_core.Choice
import uniffi.wfhub_core.feedbackErrorKey
import uniffi.wfhub_core.feedbackIsValid
import uniffi.wfhub_core.feedbackRequest
import uniffi.wfhub_core.languages
import uniffi.wfhub_core.platforms
import java.util.Locale

private const val SITE = "https://wfhub.cagatayldzz.com"

@Composable
fun SettingsScreen(nav: NavController) {
  val settings = LocalSettings.current
  var name by rememberSaveable { mutableStateOf(settings.tennoName) }
  var platform by rememberSaveable { mutableStateOf(settings.platform) }
  val uri = LocalUriHandler.current
  val focus = LocalFocusManager.current
  val colors = MaterialTheme.colorScheme
  val activeTheme = colorThemes.firstOrNull { it.id == settings.colorTheme } ?: colorThemes.first()

  Column(Modifier.fillMaxSize().imePadding()) {
    Column(
      Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Text(t("settings"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSectionTitle(t("profile"))
        SettingsCard {
          Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsIcon(Icons.Outlined.AccountCircle)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              val nameLabel = t("tennoName")
              Text(nameLabel, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
              BasicTextField(
                value = name,
                onValueChange = { name = it; settings.saveProfile(it, platform) },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = nameLabel },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
              )
            }
          }
          SettingsDivider()
          SettingsPicker(Icons.Outlined.SportsEsports, t("platform"), platform, platforms()) { platform = it; settings.saveProfile(name, it) }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSectionTitle(t("preferences"))
        SettingsCard {
          SettingsPicker(Icons.Outlined.Language, t("language"), settings.language, listOf(Choice("system", t("system"))) + languages(), settings::updateLanguage)
          SettingsDivider()
          val appearances = listOf(Choice("system", t("system")), Choice("light", t("light")), Choice("dark", t("dark")))
          SettingsPicker(Icons.Outlined.Brightness6, t("appearance"), settings.theme, appearances, settings::updateTheme)
          SettingsDivider()
          SettingsRow(Icons.Outlined.Palette, t("theme"), t(activeTheme.title)) { nav.navigate("themes") }
        }
      }

      SettingsCard {
        SettingsRow(Icons.Outlined.StarOutline, t("rateApp")) { settings.rating.openByHand() }
        SettingsDivider()
        SettingsRow(Icons.Outlined.ChatBubbleOutline, t("feedback")) { nav.navigate("feedback") }
        SettingsDivider()
        SettingsRow(Icons.Outlined.PrivacyTip, t("privacyPolicy")) { uri.openUri("$SITE/legal/privacy-policy") }
        // Shown only where the consent form says people may change their ad choices (as on iOS).
        if (com.wfhub.cagatayldzz.ads.Ads.privacyOptionsRequired) {
          val activity = LocalContext.current as? android.app.Activity
          SettingsDivider()
          SettingsRow(Icons.Outlined.PrivacyTip, t("privacyOptions")) { activity?.let(com.wfhub.cagatayldzz.ads.Ads::showPrivacyOptions) }
        }
      }
    }

  }
}

@Composable
private fun SettingsSectionTitle(title: String) {
  Text(
    title.uppercase(Locale.forLanguageTag(LocalSettings.current.languageCode)),
    modifier = Modifier.padding(horizontal = 4.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 1.sp,
    fontSize = 12.sp,
  )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) { Column(content = content) }
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
  val accent = MaterialTheme.colorScheme.primary
  Box(
    Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(accent.copy(alpha = 0.12f)),
    contentAlignment = Alignment.Center,
  ) { Icon(icon, null, Modifier.size(19.dp), tint = accent) }
}

@Composable
private fun SettingsDivider() {
  HorizontalDivider(Modifier.padding(start = 62.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, value: String? = null, picker: Boolean = false, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 60.dp).padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingsIcon(icon)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      if (value == null) {
        Text(title, fontWeight = FontWeight.SemiBold)
      } else {
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
      }
    }
    Icon(
      if (picker) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight,
      null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun SettingsPicker(icon: ImageVector, title: String, selected: String, choices: List<Choice>, onPick: (String) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    SettingsRow(icon, title, choices.firstOrNull { it.code == selected }?.title ?: selected, picker = true) { open = true }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      choices.forEach { choice ->
        DropdownMenuItem(
          text = { Text(choice.title) },
          trailingIcon = if (choice.code == selected) { { Icon(Icons.Outlined.Check, null) } } else null,
          onClick = { onPick(choice.code); open = false },
        )
      }
    }
  }
}

@Composable
fun FeedbackScreen(nav: NavController) {
  var title by rememberSaveable { mutableStateOf("") }
  var message by rememberSaveable { mutableStateOf("") }
  var category by rememberSaveable { mutableStateOf("bug") }
  var sending by remember { mutableStateOf(false) }
  var sent by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()
  val valid = feedbackIsValid(title, message)

  val colors = MaterialTheme.colorScheme
  val theme = LocalColorTheme.current
  DetailScreen(nav, "") {
    Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
      Text(t("feedback"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
      Text(t("feedbackIntro"), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FeedbackLabel(t("category"))
        SegmentedControl(listOf("bug" to t("bugReport"), "suggestion" to t("suggestion"), "other" to t("other")), category) { category = it }
      }
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FeedbackLabel(t("title"))
        FeedbackField(title, { title = it }, t("feedbackTitlePlaceholder"), singleLine = true)
        Text(t("characters3To120"), fontSize = 12.sp, color = colors.onSurfaceVariant)
      }
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FeedbackLabel(t("message"))
        FeedbackField(message, { message = it }, "", singleLine = false)
        Text(t("characters10To4000"), fontSize = 12.sp, color = colors.onSurfaceVariant)
      }
      error?.let { Text(t(it), style = MaterialTheme.typography.bodyMedium, color = colors.error) }
      val enabled = valid && !sending
      Box(
        Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.55f).clip(RoundedCornerShape(12.dp)).background(theme.face)
          .clickable(enabled = enabled) {
            sending = true
            error = null
            scope.launch {
              try {
                val request = feedbackRequest(title, category, message)
                val status = Http.post(request.url, request.body)
                feedbackErrorKey(status.toUShort())?.let { error = it } ?: run { sent = true }
              } catch (e: CancellationException) {
                throw e
              } catch (e: Exception) {
                error = "feedbackSendFailed"
              } finally {
                sending = false
              }
            }
          }.padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
      ) { Text(t("sendFeedback"), style = MaterialTheme.typography.titleMedium, color = theme.onFace) }
    }
  }
  if (sent) {
    AlertDialog(
      onDismissRequest = { sent = false; nav.popBackStack() },
      confirmButton = { TextButton(onClick = { sent = false; nav.popBackStack() }) { Text(t("ok")) } },
      title = { Text(t("feedbackThanks")) },
    )
  }
}

@Composable
private fun FeedbackLabel(text: String) {
  Text(text.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A text box as iOS's feedback form: a rounded filled field without an outline. */
@Composable
private fun FeedbackField(value: String, onChange: (String) -> Unit, placeholder: String, singleLine: Boolean) {
  val colors = MaterialTheme.colorScheme
  BasicTextField(
    value = value, onValueChange = onChange, singleLine = singleLine,
    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface), cursorBrush = SolidColor(colors.primary),
    modifier = Modifier.fillMaxWidth(),
    decorationBox = { inner ->
      Box(Modifier.fillMaxWidth().then(if (singleLine) Modifier else Modifier.heightIn(min = 160.dp)).clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant).padding(16.dp)) {
        if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        inner()
      }
    },
  )
}
