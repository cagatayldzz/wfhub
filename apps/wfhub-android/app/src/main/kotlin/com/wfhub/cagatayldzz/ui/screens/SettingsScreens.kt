package com.wfhub.cagatayldzz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
  var saved by remember { mutableStateOf(false) }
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
                onValueChange = { name = it },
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
          SettingsPicker(Icons.Outlined.SportsEsports, t("platform"), platform, platforms()) { platform = it }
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
        SettingsRow(Icons.Outlined.ChatBubbleOutline, t("feedback")) { nav.navigate("feedback") }
        SettingsDivider()
        SettingsRow(Icons.Outlined.PrivacyTip, t("privacyPolicy")) { uri.openUri("$SITE/legal/privacy-policy") }
      }
    }

    Button(
      onClick = {
        settings.saveProfile(name, platform)
        name = settings.tennoName
        focus.clearFocus()
        saved = true
      },
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp).heightIn(min = 52.dp),
      shape = RoundedCornerShape(12.dp),
    ) { Text(t("save"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
  }
  if (saved) {
    AlertDialog(
      onDismissRequest = { saved = false },
      confirmButton = { TextButton(onClick = { saved = false }) { Text(t("ok")) } },
      title = { Text(t("settingsSaved")) },
    )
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

  DetailScreen(nav, t("feedback")) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Text(t("feedbackIntro"), color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(t("category"), style = MaterialTheme.typography.labelLarge)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("bug" to "bugReport", "suggestion" to "suggestion", "other" to "other").forEach { (code, key) ->
          FilterChip(selected = category == code, onClick = { category = code }, label = { Text(t(key)) })
        }
      }
      OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(t("title")) }, supportingText = { Text(t("characters3To120")) })
      OutlinedTextField(message, { message = it }, Modifier.fillMaxWidth(), minLines = 6, label = { Text(t("message")) }, supportingText = { Text(t("characters10To4000")) })
      error?.let { Text(t(it), color = MaterialTheme.colorScheme.error) }
      Button(
        enabled = valid && !sending,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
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
        },
      ) { Text(t("sendFeedback")) }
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
