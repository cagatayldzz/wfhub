package com.wfhub.cagatayldzz.ui.screens

import uniffi.wfhub_core.privacyPolicyUrl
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
import androidx.compose.material.icons.outlined.Check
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
import com.wfhub.cagatayldzz.data.WorldState
import uniffi.wfhub_core.providerFromSetting
import uniffi.wfhub_core.providerSetting
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import uniffi.wfhub_core.Choice
import uniffi.wfhub_core.feedbackErrorKey
import uniffi.wfhub_core.feedbackIsValid
import uniffi.wfhub_core.feedbackRequest
import uniffi.wfhub_core.languages
import uniffi.wfhub_core.platforms
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.wfhub.cagatayldzz.BuildConfig
import com.wfhub.cagatayldzz.data.Settings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.LaunchedEffect


@Composable
fun SettingsScreen(nav: NavController, onReplayTour: () -> Unit) {
  val settings = LocalSettings.current
  var name by rememberSaveable { mutableStateOf(settings.tennoName) }
  var platform by rememberSaveable { mutableStateOf(settings.platform) }
  val uri = LocalUriHandler.current
  val context = LocalContext.current
  val activity = context as? android.app.Activity
  val removeAds = com.wfhub.cagatayldzz.billing.RemoveAds
  LaunchedEffect(Unit) { removeAds.loadProduct() }
  val focus = LocalFocusManager.current
  val colors = MaterialTheme.colorScheme
  val activeTheme = colorThemes.firstOrNull { it.id == settings.colorTheme } ?: colorThemes.first()

  Column(Modifier.fillMaxSize().imePadding()) {
    Column(
      Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
      Text(t("settings"), fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))

      SettingsGroup(t("settingsProfile")) {
        Row(
          Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SettingsIcon(Icons.Filled.Person, SettingColor.blue)
          val nameLabel = t("tennoName")
          Text(nameLabel)
          BasicTextField(
            value = name,
            onValueChange = { name = it; settings.saveProfile(it, platform) },
            modifier = Modifier.weight(1f).semantics { contentDescription = nameLabel },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, textAlign = TextAlign.End),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
          )
        }
        SettingsDivider()
        SettingsPicker(Icons.Filled.SportsEsports, SettingColor.purple, t("platform"), platform, platforms()) {
          platform = it
          settings.saveProfile(name, it)
        }
      }

      SettingsGroup(t("settingsLook")) {
        SettingsRow(Icons.Filled.Palette, SettingColor.orange, t("theme"), value = t(activeTheme.title)) { nav.navigate("themes") }
        SettingsDivider()
        SettingsRow(Icons.Filled.Apps, SettingColor.purple, t("appIconTitle")) { nav.navigate("app-icon") }
        SettingsDivider()
        SettingsRow(Icons.Filled.Dashboard, SettingColor.blue, t("editHomeScreen")) { nav.navigate("editHome") }
        SettingsDivider()
        SettingsRow(Icons.Filled.Widgets, SettingColor.teal, t("widgetHelpTitle")) { nav.navigate("widget-help") }
        SettingsDivider()
        val appearances = listOf(Choice("system", t("system")), Choice("light", t("light")), Choice("dark", t("dark")))
        SettingsPicker(Icons.Filled.Contrast, SettingColor.gray, t("appearance"), settings.theme, appearances, settings::updateTheme)
      }

      SettingsGroup(t("settingsGeneral")) {
        val choices = listOf(Choice("system", t("system"))) + languages()
        SettingsPicker(Icons.Filled.Language, SettingColor.blue, t("language"), settings.language, choices, settings::updateLanguage)
        SettingsDivider()
        val sources = WorldState.providers.map { Choice(providerSetting(it), WorldState.name(it)) }
        SettingsPicker(Icons.Filled.Dns, SettingColor.teal, t("dataSource"), providerSetting(settings.worldStateProvider), sources) {
          settings.updateWorldStateProvider(providerFromSetting(it))
        }
        SettingsDivider()
        SettingsPicker(Icons.Filled.Home, SettingColor.green, t("startTab"), settings.startTab, Settings.START_TABS.map { Choice(it, t(it)) }, settings::updateStartTab)
        SettingsDivider()
        SettingsRow(Icons.Filled.Notifications, SettingColor.orange, t("notifications")) { nav.navigate("notifications") }
      }

      SettingsGroup(t("about"), footer = "WFHub · ${t("version")} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n\n${t("notAffiliated")}") {
        SettingsRow(Icons.Filled.PlayArrow, SettingColor.teal, t("replayTour"), titleColor = colors.primary, end = null, onClick = onReplayTour)
        SettingsDivider()
        SettingsRow(Icons.Filled.Star, SettingColor.yellow, t("rateApp"), end = Icons.AutoMirrored.Filled.OpenInNew) { settings.rating.openByHand() }
        SettingsDivider()
        SettingsRow(Icons.Filled.Email, SettingColor.green, t("feedback")) { nav.navigate("feedback") }
        SettingsDivider()
        SettingsRow(Icons.Filled.NewReleases, SettingColor.purple, t("whatsNew")) { nav.navigate("whatsNew") }
        SettingsDivider()
        SettingsRow(Icons.Filled.Share, SettingColor.blue, t("shareApp"), end = null) { AboutLinks.share(context) }
        SettingsDivider()
        SettingsRow(Icons.Filled.Public, SettingColor.teal, t("website"), end = Icons.AutoMirrored.Filled.OpenInNew) { uri.openUri(AboutLinks.WEBSITE) }
        SettingsDivider()
        SettingsRow(Icons.Filled.Code, SettingColor.gray, t("sourceCode"), end = Icons.AutoMirrored.Filled.OpenInNew) { uri.openUri(AboutLinks.SOURCE) }
        val price = removeAds.price
        if (removeAds.owned) {
          SettingsDivider()
          SettingsRow(Icons.Filled.CheckCircle, SettingColor.green, t("adsRemoved"), end = null) {}
        } else if (price != null) {
          SettingsDivider()
          SettingsRow(Icons.Filled.Block, SettingColor.purple, t("removeAds"), value = price, end = null) { activity?.let(removeAds::purchase) }
          SettingsDivider()
          SettingsRow(Icons.Filled.Refresh, SettingColor.blue, t("restorePurchases"), end = null) { removeAds.restore() }
        }
        SettingsDivider()
        SettingsRow(Icons.Filled.PrivacyTip, SettingColor.gray, t("privacyPolicy"), end = Icons.AutoMirrored.Filled.OpenInNew) {
          uri.openUri(privacyPolicyUrl())
        }
        // Shown only where the consent form says people may change their ad choices (as on iOS).
        if (com.wfhub.cagatayldzz.ads.Ads.privacyOptionsRequired) {
          SettingsDivider()
          SettingsRow(Icons.Filled.PrivacyTip, SettingColor.gray, t("privacyOptions")) {
            activity?.let(com.wfhub.cagatayldzz.ads.Ads::showPrivacyOptions)
          }
        }
      }
    }
  }
  removeAds.message?.let { key ->
    AlertDialog(
      onDismissRequest = { removeAds.message = null },
      confirmButton = { TextButton(onClick = { removeAds.message = null }) { Text(t("ok")) } },
      title = { Text(t(key)) },
    )
  }
}

/** The colours behind the pictures of the settings rows, the ones of the iPhone app. */
private object SettingColor {
  val blue = Color(0xFF3478F6)
  val purple = Color(0xFF8E5BD9)
  val orange = Color(0xFFE5811F)
  val yellow = Color(0xFFD99A0B)
  val green = Color(0xFF2E9E6B)
  val teal = Color(0xFF0F8A9D)
  val gray = Color(0xFF727C8C)
}

/** A titled group of rows in one rounded card, with a footer under it. */
@Composable
private fun SettingsGroup(title: String, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, Modifier.padding(horizontal = 16.dp), color = muted, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      contentColor = MaterialTheme.colorScheme.onSurface,
    ) { Column(content = content) }
    if (footer != null) {
      Text(footer, Modifier.fillMaxWidth().padding(top = 8.dp), color = muted, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
  }
}

/** A white symbol on a small rounded square of colour, at the start of a settings row. */
@Composable
private fun SettingsIcon(icon: ImageVector, color: Color) {
  Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(color), contentAlignment = Alignment.Center) {
    Icon(icon, null, Modifier.size(19.dp), tint = Color.White)
  }
}

@Composable
private fun SettingsDivider() {
  HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
}

/** [end] is the mark after the value: a chevron for a screen, an arrow for a web page, none for an action. */
@Composable
private fun SettingsRow(
  icon: ImageVector,
  color: Color,
  title: String,
  value: String? = null,
  titleColor: Color = Color.Unspecified,
  valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  end: ImageVector? = Icons.AutoMirrored.Filled.KeyboardArrowRight,
  onClick: () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingsIcon(icon, color)
    Text(title, Modifier.weight(1f), color = titleColor)
    if (value != null) Text(value, color = valueColor, maxLines = 1)
    if (end != null) Icon(end, null, Modifier.size(18.dp), tint = valueColor)
  }
}

@Composable
private fun SettingsPicker(icon: ImageVector, color: Color, title: String, selected: String, choices: List<Choice>, onPick: (String) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    SettingsRow(
      icon, color, title, value = choices.firstOrNull { it.code == selected }?.title ?: selected,
      valueColor = MaterialTheme.colorScheme.primary, end = Icons.Filled.UnfoldMore,
    ) { open = true }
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
