package com.wfhub.cagatayldzz.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings.Global
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.navigation.NavController
import com.wfhub.cagatayldzz.R
import com.wfhub.cagatayldzz.data.AppIcons
import com.wfhub.cagatayldzz.data.HomeBlock
import com.wfhub.cagatayldzz.data.HomeLayout
import com.wfhub.cagatayldzz.data.Settings
import com.wfhub.cagatayldzz.data.WorldState
import com.wfhub.cagatayldzz.notify.Notifications
import com.wfhub.cagatayldzz.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.wfhub_core.Choice
import uniffi.wfhub_core.NotifyPrefs
import uniffi.wfhub_core.WorldStateProvider
import uniffi.wfhub_core.categoryRoutes
import uniffi.wfhub_core.languages
import uniffi.wfhub_core.platforms

private enum class Step { Welcome, News, Live, Explore, Track, Widgets, Notify, Look, Home, Profile }

private class Feature(val icon: ImageVector, val key: String)

private val WelcomeGold: Color @Composable get() = MaterialTheme.colorScheme.primary
private val WelcomeSurface: Color @Composable get() = MaterialTheme.colorScheme.surfaceVariant
private val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

/**
 * The welcome screens of the first launch: the language, what the app offers, the reminders, the look, the Home screen and the
 * profile. A player who updates is shown what is new instead of the tour. Watched again from the settings ([replay]) it has
 * nothing to set. iOS: `OnboardingView`.
 */
@Composable
fun OnboardingScreen(settings: Settings, replay: Boolean = false, onComplete: () -> Unit) {
  // Read once, as the screens open: finishing changes it.
  val returning = rememberSaveable { settings.returning }
  val steps = if (replay) {
    listOf(Step.Welcome, Step.Live, Step.Explore, Step.Track, Step.Widgets)
  } else {
    val first = if (returning) listOf(Step.Welcome, Step.News) else listOf(Step.Welcome, Step.Live, Step.Explore, Step.Track)
    first + listOf(Step.Widgets, Step.Notify, Step.Look, Step.Home, Step.Profile)
  }
  val last = steps.lastIndex
  val pager = rememberPagerState(pageCount = { steps.size })
  val scope = rememberCoroutineScope()
  val focus = LocalFocusManager.current
  var name by rememberSaveable { mutableStateOf(settings.tennoName.takeUnless { it == "Tenno" }.orEmpty()) }
  var platform by rememberSaveable { mutableStateOf(settings.platform) }
  var provider by rememberSaveable { mutableStateOf(settings.worldStateProvider) }

  fun go(page: Int) {
    focus.clearFocus()
    scope.launch { pager.animateScrollToPage(page) }
  }

  BackHandler(replay || pager.currentPage > 0) {
    if (pager.currentPage == 0) onComplete() else go(pager.currentPage - 1)
  }

  Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    Box(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxWidth().height(320.dp).background(Brush.verticalGradient(listOf(WelcomeGold.copy(alpha = 0.18f), Color.Transparent))))
      Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        TopBar(pager.currentPage, last, { go(pager.currentPage - 1) }) { go(last) }
        HorizontalPager(pager, modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().weight(1f)) { page ->
          val active = pager.currentPage == page
          BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
              Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(horizontal = 24.dp, vertical = 16.dp),
              verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              when (steps[page]) {
                Step.Welcome -> WelcomePage(settings)
                Step.News -> FeaturePage(
                  "onboardingNewsTitle", "onboardingNewsDetail",
                  features = listOf(
                    Feature(Icons.Filled.Widgets, "whatsNewWidgetsText"),
                    Feature(Icons.Filled.Notifications, "onboardingNewsNotify"),
                    Feature(Icons.Filled.Checklist, "onboardingChecklist"),
                    Feature(Icons.Filled.Sensors, "onboardingNightwaveTrack"),
                    Feature(Icons.Filled.LocalOffer, "onboardingMarketTools"),
                    Feature(Icons.Filled.Search, "onboardingSearch"),
                    Feature(Icons.Filled.GpsFixed, "onboardingNewsStats"),
                    Feature(Icons.Filled.Dashboard, "onboardingNewsHome"),
                    Feature(Icons.Filled.Apps, "onboardingNewsIcons"),
                  ),
                ) { ChecklistDemo(active) }
                Step.Live -> FeaturePage(
                  "onboardingLiveTitle",
                  features = listOf(
                    Feature(Icons.Filled.Schedule, "onboardingCycles"),
                    Feature(Icons.Filled.Bolt, "onboardingActivities"),
                    Feature(Icons.Filled.ShoppingCart, "onboardingBaro"),
                    Feature(Icons.Filled.Sensors, "onboardingNightwave"),
                    Feature(Icons.Filled.Warning, "onboardingAlerts"),
                  ),
                ) { CycleDemo(active) }
                Step.Explore -> FeaturePage(
                  "onboardingExploreTitle",
                  features = listOf(
                    Feature(Icons.Filled.ShoppingBag, "onboardingMarket"),
                    Feature(Icons.Filled.LocalOffer, "onboardingMarketTools"),
                    Feature(Icons.AutoMirrored.Filled.MenuBook, "onboardingCodex"),
                    Feature(Icons.Filled.GpsFixed, "onboardingNewsStats"),
                    Feature(Icons.Filled.Search, "onboardingSearch"),
                  ),
                ) { SearchDemo(active) }
                Step.Track -> FeaturePage(
                  "onboardingTrackTitle",
                  features = listOf(
                    Feature(Icons.Filled.Checklist, "onboardingChecklist"),
                    Feature(Icons.Filled.AddCircle, "onboardingObjectives"),
                    Feature(Icons.Filled.Sensors, "onboardingNightwaveTrack"),
                    Feature(Icons.Filled.Verified, "onboardingMastery"),
                    Feature(Icons.Filled.PhoneAndroid, "checklistLocalNote"),
                  ),
                ) { ChecklistDemo(active) }
                Step.Widgets -> FeaturePage(
                  "whatsNewWidgetsTitle", "onboardingWidgetsHint", isNew = true,
                  features = listOf(
                    Feature(Icons.Filled.Public, "widgetCyclesDescription"),
                    Feature(Icons.Filled.ShoppingCart, "widgetBaroDescription"),
                    Feature(Icons.Filled.Checklist, "widgetChecklistDescription"),
                  ),
                ) { WidgetDemo(active) }
                Step.Notify -> NotifyPage(active)
                Step.Look -> LookPage(settings)
                Step.Home -> HomePage(settings)
                Step.Profile -> ProfilePage(name, { name = it }, platform, { platform = it }, provider, { provider = it })
              }
            }
          }
        }
        Button(
          onClick = {
            focus.clearFocus()
            if (pager.currentPage == last) {
              if (!replay) {
                settings.finishOnboarding(name, platform)
                settings.updateWorldStateProvider(provider)
              }
              onComplete()
            } else {
              go(pager.currentPage + 1)
            }
          },
          modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).widthIn(max = 472.dp).fillMaxWidth().heightIn(min = 52.dp),
          shape = RoundedCornerShape(14.dp),
        ) { Text(t(if (pager.currentPage != last) "onboardingNext" else if (replay) "onboardingDone" else "onboardingStart"), fontWeight = FontWeight.SemiBold) }
      }
    }
  }
}

@Composable
private fun TopBar(page: Int, last: Int, onBack: () -> Unit, onSkip: () -> Unit) {
  Row(
    Modifier.widthIn(max = 520.dp).fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(Modifier.size(48.dp)) {
      if (page > 0) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("onboardingBack"), tint = WelcomeGold) }
    }
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      repeat(last + 1) { step ->
        val color by animateColorAsState(if (step <= page) WelcomeGold else Muted.copy(alpha = 0.25f), label = "step")
        Box(Modifier.weight(1f).height(5.dp).background(color, CircleShape))
      }
    }
    Box(Modifier.widthIn(min = 56.dp), contentAlignment = Alignment.Center) {
      if (page < last) TextButton(onSkip) { Text(t("onboardingSkip"), maxLines = 1) }
    }
  }
}

@Composable
private fun PageTitle(titleKey: String, detailKey: String? = null, isNew: Boolean = false) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (isNew) Badge(t("onboardingNew").uppercase(), WelcomeGold.copy(alpha = 0.14f), WelcomeGold)
    Text(
      t(titleKey), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
    )
    if (detailKey != null) Hint(t(detailKey))
  }
}

@Composable
private fun Badge(text: String, background: Color, color: Color) {
  Text(
    text, Modifier.background(background, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
    color = color, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
  )
}

@Composable
private fun Hint(text: String) {
  Text(text, style = MaterialTheme.typography.bodyMedium, color = Muted, textAlign = TextAlign.Center)
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(WelcomeSurface), content = content)
}

@Composable
private fun RowDivider(start: Int = 68) {
  HorizontalDivider(Modifier.padding(start = start.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun IconTile(icon: ImageVector) {
  Box(Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(WelcomeGold.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
    Icon(icon, null, Modifier.size(22.dp), tint = WelcomeGold)
  }
}

@Composable
private fun SectionLabel(key: String) {
  Text(t(key), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall, color = Muted)
}

@Composable
private fun ChoiceButton(title: String, chosen: Boolean, modifier: Modifier = Modifier, choose: () -> Unit) {
  Row(
    modifier.clip(RoundedCornerShape(14.dp)).background(WelcomeSurface)
      .border(2.dp, if (chosen) WelcomeGold else Color.Transparent, RoundedCornerShape(14.dp))
      .selectable(chosen, role = Role.RadioButton, onClick = choose).heightIn(min = 52.dp).padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      if (chosen) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null, Modifier.size(20.dp),
      tint = if (chosen) WelcomeGold else Muted,
    )
    Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
  }
}

/** Buttons two to a row. */
@Composable
private fun ChoiceGrid(choices: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    for (row in choices.chunked(2)) {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((code, title) in row) ChoiceButton(title, code == selected, Modifier.weight(1f)) { onPick(code) }
        if (row.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun WelcomePage(settings: Settings) {
  Image(painterResource(R.drawable.wfhub_logo), contentDescription = null, modifier = Modifier.size(112.dp).clip(RoundedCornerShape(25.dp)))
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Badge("3.0", WelcomeGold, MaterialTheme.colorScheme.onPrimary)
    PageTitle("onboardingWelcome", "onboardingTagline")
  }
  val choices = languages()
  Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Stat(categoryRoutes().size, "onboardingStatCategories", Modifier.weight(1f))
    Stat(choices.size, "onboardingStatLanguages", Modifier.weight(1f))
    Stat(colorThemes.size, "onboardingStatThemes", Modifier.weight(1f))
  }
  val label = t("onboardingLanguage")
  WelcomeChoice(settings.languageCode, choices, settings::updateLanguage) { open ->
    Row(
      Modifier.clip(CircleShape).background(WelcomeSurface).semantics { contentDescription = label }
        .clickable(onClick = open).heightIn(min = 48.dp).padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(Icons.Filled.Language, null, Modifier.size(18.dp), tint = WelcomeGold)
      Text(choices.firstOrNull { it.code == settings.languageCode }?.title ?: "English", fontWeight = FontWeight.SemiBold)
      Icon(Icons.Filled.UnfoldMore, null, Modifier.size(16.dp), tint = Muted)
    }
  }
}

/** A number of the app with its label under it; the text holds the number (`%lld`), which is shown large. */
@Composable
private fun Stat(count: Int, key: String, modifier: Modifier) {
  Column(
    modifier.fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(WelcomeSurface).semantics(mergeDescendants = true) {}
      .padding(horizontal = 4.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text("$count", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = WelcomeGold)
    Text(t(key).replace("%lld", "").trim(), style = MaterialTheme.typography.bodySmall, color = Muted, textAlign = TextAlign.Center)
  }
}

@Composable
private fun FeaturePage(
  titleKey: String, detailKey: String? = null, isNew: Boolean = false, features: List<Feature>, demo: @Composable () -> Unit,
) {
  PageTitle(titleKey, detailKey, isNew)
  demo()
  Card {
    features.forEachIndexed { index, feature ->
      if (index > 0) RowDivider()
      Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        IconTile(feature.icon)
        Text(t(feature.key), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      }
    }
  }
}

/** The reminders, as `NotificationsScreen` sets them: a switch stays off when the player does not allow notifications. */
@Composable
private fun NotifyPage(active: Boolean) {
  val context = LocalContext.current
  var prefs by remember { mutableStateOf(Notifications.read(context)) }
  var pending by remember { mutableStateOf<NotifyPrefs?>(null) }
  var denied by remember { mutableStateOf(false) }

  fun save(value: NotifyPrefs) {
    prefs = value
    Notifications.write(context, value)
    Notifications.refresh(context)
  }

  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) pending?.let(::save)
    denied = !granted
    pending = null
  }

  fun toggle(on: Boolean, value: NotifyPrefs) {
    if (!on) return save(value)
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      pending = value
      permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
      save(value)
    } else {
      denied = true
    }
  }

  PageTitle("onboardingNotifyTitle", "onboardingNotifyHint", isNew = true)
  NotificationDemo(active)
  Card {
    SwitchRow(t("notifyBaro"), prefs.baro, Icons.Filled.ShoppingCart) { toggle(it, prefs.copy(baro = it)) }
    RowDivider()
    SwitchRow(t("notifyCetus"), prefs.cetus, Icons.Filled.NightsStay) { toggle(it, prefs.copy(cetus = it)) }
    RowDivider()
    SwitchRow(t("notifyVallis"), prefs.vallis, Icons.Filled.Thermostat) { toggle(it, prefs.copy(vallis = it)) }
    RowDivider()
    SwitchRow(t("notifyDaily"), prefs.daily, Icons.Filled.WbSunny) { toggle(it, prefs.copy(daily = it)) }
    RowDivider()
    SwitchRow(t("notifyWeekly"), prefs.weekly, Icons.Filled.CalendarMonth) { toggle(it, prefs.copy(weekly = it)) }
  }
  if (denied) Hint(t("notifyDenied"))
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, icon: ImageVector? = null, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp)
      .padding(horizontal = if (icon == null) 16.dp else 12.dp, vertical = if (icon == null) 4.dp else 10.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (icon != null) IconTile(icon)
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    Switch(checked = checked, onCheckedChange = null)
  }
}

@Composable
private fun LookPage(settings: Settings) {
  val context = LocalContext.current
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  var icon by remember { mutableStateOf(AppIcons.selected(context)) }
  PageTitle("onboardingThemeTitle", "onboardingThemeHint")
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    for (option in listOf("system", "light", "dark")) {
      ChoiceButton(t(option), settings.theme == option, Modifier.weight(1f)) { settings.updateTheme(option) }
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SectionLabel("appIconTitle")
    // The icon changes when the app is left (`AppIcons.apply`).
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      for (choice in AppIcons.all) {
        val chosen = icon == choice.id
        val name = t(choice.nameKey)
        Box(
          Modifier.border(2.5.dp, if (chosen) WelcomeGold else Color.Transparent, RoundedCornerShape(16.dp))
            .semantics { contentDescription = name }
            .selectable(chosen, role = Role.RadioButton) {
              AppIcons.choose(context, choice.id)
              icon = choice.id
            }.padding(4.dp),
        ) {
          Box(Modifier.size(56.dp).clip(RoundedCornerShape(13.dp)).background(colorResource(choice.background)), contentAlignment = Alignment.Center) {
            Image(painterResource(choice.foreground), null, Modifier.requiredSize(84.dp))
          }
        }
      }
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    for (row in colorThemes.chunked(4)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (theme in row) {
          val chosen = settings.colorTheme == theme.id
          Column(
            Modifier.weight(1f).selectable(chosen, role = Role.RadioButton) { settings.updateColorTheme(theme.id) },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              Modifier.border(2.5.dp, if (chosen) (if (dark) theme.dark else theme.light) else Color.Transparent, CircleShape)
                .padding(5.dp).size(52.dp).background(theme.face, CircleShape),
              contentAlignment = Alignment.Center,
            ) { Icon(themeIcon(theme.id), null, Modifier.size(22.dp), tint = theme.onFace) }
            Text(
              t(theme.title), fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, maxLines = 2,
              fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
              color = if (chosen) MaterialTheme.colorScheme.onBackground else Muted,
            )
          }
        }
        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
      }
    }
  }
}

/** Which parts the Home screen shows and which tab the app opens on; the order is changed in the settings. */
@Composable
private fun HomePage(settings: Settings) {
  val layout = HomeLayout.of(settings.homeLayout)
  PageTitle("onboardingHomeTitle", "onboardingHomeHint", isNew = true)
  Card {
    layout.order.forEachIndexed { index, block ->
      if (index > 0) RowDivider(16)
      val title = when (block) {
        HomeBlock.Worlds -> t("homeWorlds")
        HomeBlock.Today -> t("homeToday")
        HomeBlock.Mastery -> t("masteryRankChecklist")
        HomeBlock.Trader -> "Baro Ki'Teer"
        HomeBlock.Alerts -> t("alerts")
        HomeBlock.Events -> t("events")
        HomeBlock.News -> t("news")
      }
      SwitchRow(title, block !in layout.hidden) { settings.updateHomeLayout(layout.toggle(block).stored) }
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SectionLabel("startTab")
    ChoiceGrid(Settings.START_TABS.map { it to t(it) }, settings.startTab, settings::updateStartTab)
  }
}

@Composable
private fun ProfilePage(
  name: String, onName: (String) -> Unit, platform: String, onPlatform: (String) -> Unit,
  provider: WorldStateProvider, onProvider: (WorldStateProvider) -> Unit,
) {
  val focus = LocalFocusManager.current
  PageTitle("onboardingProfileTitle", "onboardingProfileHint")
  Card {
    TextField(
      value = name, onValueChange = onName, modifier = Modifier.fillMaxWidth().padding(4.dp),
      label = { Text(t("tennoName")) }, placeholder = { Text("Tenno") }, singleLine = true,
      leadingIcon = { Icon(Icons.Filled.AccountCircle, null, tint = WelcomeGold) },
      colors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
      ),
    )
  }
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SectionLabel("platform")
    ChoiceGrid(platforms().map { it.code to it.title }, platform) {
      focus.clearFocus()
      onPlatform(it)
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SectionLabel("dataSource")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      for (option in WorldState.providers) {
        ChoiceButton(WorldState.name(option), provider == option, Modifier.weight(1f)) { onProvider(option) }
      }
    }
    Text(t("dataSourceHint"), style = MaterialTheme.typography.bodySmall, color = Muted)
  }
}

/** Counts through the steps of a demo again and again while its page is shown; with animations off it stays on the last one. */
@Composable
private fun demoStep(active: Boolean, count: Int, pause: Long): Int {
  val context = LocalContext.current
  var step by remember { mutableIntStateOf(0) }
  LaunchedEffect(active) {
    val still = Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    step = if (still) count - 1 else 0
    while (active && !still) {
      delay(pause)
      step = (step + 1) % count
    }
  }
  return step
}

/** The card a demo plays in. A demo is a picture of the app, not live data, and TalkBack skips it. */
@Composable
private fun DemoCard(content: @Composable ColumnScope.() -> Unit) {
  Column(
    Modifier.fillMaxWidth().clearAndSetSemantics {}.clip(RoundedCornerShape(16.dp)).background(WelcomeSurface)
      .heightIn(min = 132.dp).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    content = content,
  )
}

@Composable
private fun CycleDemo(active: Boolean) {
  val night = demoStep(active, 2, 1800) == 1
  val progress by animateFloatAsState(if (night) 0.82f else 0.3f, label = "cycle")
  DemoCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Icon(
        if (night) Icons.Filled.NightsStay else Icons.Filled.WbSunny, null, Modifier.size(44.dp),
        tint = if (night) Color(0xFF6E6CD8) else Color(0xFFFF9F0A),
      )
      Column {
        Text("Cetus", style = MaterialTheme.typography.titleMedium)
        Text(t(if (night) "night" else "day"), style = MaterialTheme.typography.bodyMedium, color = Muted)
      }
    }
    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(7.dp))
  }
}

@Composable
private fun SearchDemo(active: Boolean) {
  val word = "Wisp Prime"
  // One step for each letter, then a few with the result.
  val step = demoStep(active, word.length + 10, 180)
  val typed = word.take(step)
  val found by animateFloatAsState(if (step >= word.length) 1f else 0f, label = "found")
  DemoCard {
    Row(
      Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.Filled.Search, null, Modifier.size(18.dp), tint = Muted)
      Text(typed.ifEmpty { t("search") }, style = MaterialTheme.typography.bodyMedium, color = if (typed.isEmpty()) Muted else MaterialTheme.colorScheme.onSurface)
    }
    Row(Modifier.alpha(found), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      IconTile(Icons.Filled.AutoAwesome)
      Column(Modifier.weight(1f)) {
        Text(word, style = MaterialTheme.typography.titleSmall)
        Text(t("warframes"), style = MaterialTheme.typography.bodySmall, color = Muted)
      }
      Icon(Icons.Filled.ChevronRight, null, tint = Muted)
    }
  }
}

@Composable
private fun ChecklistDemo(active: Boolean) {
  val objectives = listOf("objectiveTribute", "objectiveSortie", "objectiveNightwaveDaily")
  // The last step is a pause with everything ticked.
  val step = demoStep(active, objectives.size + 2, 800)
  val progress by animateFloatAsState(minOf(step, objectives.size) / objectives.size.toFloat(), label = "ticked")
  DemoCard {
    objectives.forEachIndexed { index, key ->
      val done = step > index
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null, tint = if (done) WelcomeGold else Muted)
        Text(
          t(key), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
          textDecoration = if (done) TextDecoration.LineThrough else null,
          color = if (done) Muted else MaterialTheme.colorScheme.onSurface,
        )
      }
    }
    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
  }
}

/** The three widgets in small, their numbers moving. */
@Composable
private fun WidgetDemo(active: Boolean) {
  val step = demoStep(active, 4, 1100)
  val ticked = minOf(step + 1, 3)
  val progress by animateFloatAsState(ticked / 3f, label = "widget")
  DemoCard {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      WidgetTile("Cetus", Modifier.weight(1f)) {
        Icon(
          if (step % 2 == 0) Icons.Filled.WbSunny else Icons.Filled.NightsStay, null, Modifier.size(30.dp),
          tint = if (step % 2 == 0) Color(0xFFFF9F0A) else Color(0xFF6E6CD8),
        )
      }
      WidgetTile("Baro", Modifier.weight(1f)) { Icon(Icons.Filled.ShoppingCart, null, Modifier.size(30.dp), tint = WelcomeGold) }
      WidgetTile("$ticked/3", Modifier.weight(1f)) {
        CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(30.dp), strokeWidth = 4.dp)
      }
    }
  }
}

@Composable
private fun WidgetTile(label: String, modifier: Modifier, picture: @Composable () -> Unit) {
  Column(
    modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).heightIn(min = 92.dp).padding(vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
  ) {
    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { picture() }
    Text(label, style = MaterialTheme.typography.labelMedium)
  }
}

/** Notifications arriving one after the other. */
@Composable
private fun NotificationDemo(active: Boolean) {
  val titles = listOf(t("notifyBaroTitle"), tf("notifyCetusTitle", 5), t("notifyDailyTitle"))
  val step = demoStep(active, titles.size, 2000)
  Row(
    Modifier.fillMaxWidth().clearAndSetSemantics {}.clip(RoundedCornerShape(20.dp)).background(WelcomeSurface).heightIn(min = 72.dp).padding(12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Image(painterResource(R.drawable.wfhub_logo), null, Modifier.size(40.dp).clip(RoundedCornerShape(9.dp)))
    Column {
      Text("WFHub", style = MaterialTheme.typography.labelMedium, color = WelcomeGold)
      AnimatedContent(titles[step], label = "notification") { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
    }
  }
}

@Composable
private fun WelcomeChoice(selected: String, choices: List<Choice>, onPick: (String) -> Unit, trigger: @Composable (() -> Unit) -> Unit) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    trigger { expanded = true }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      for (choice in choices) {
        DropdownMenuItem(
          text = { Text(choice.title) },
          trailingIcon = if (choice.code == selected) { { Icon(Icons.Filled.Check, null, tint = WelcomeGold) } } else null,
          onClick = { onPick(choice.code); expanded = false },
        )
      }
    }
  }
}

/** The icon of each theme in the picker (iOS uses SF Symbols). */
private fun themeIcon(id: String): androidx.compose.ui.graphics.vector.ImageVector = when (id) {
  "tau" -> Icons.Filled.Casino
  "winter" -> Icons.Filled.AcUnit
  "newYear" -> Icons.Filled.CardGiftcard
  "grineer" -> Icons.Filled.LocalFireDepartment
  "corpus" -> Icons.Filled.Memory
  "infested" -> Icons.Filled.BugReport
  "orokin" -> Icons.Filled.AutoAwesome
  "sentient" -> Icons.Filled.Visibility
  "void" -> Icons.Filled.NightsStay
  "duviri" -> Icons.Filled.Air
  "hex" -> Icons.Filled.Headphones
  "cetus" -> Icons.Filled.WbTwilight
  "stalker" -> Icons.Filled.CenterFocusStrong
  "narmer" -> Icons.Filled.WorkspacePremium
  "murmur" -> Icons.Filled.Landscape
  "scaldra" -> Icons.Filled.Shield
  "techrot" -> Icons.Filled.Tv
  "anarchs" -> Icons.Filled.Flag
  "halloween" -> Icons.Filled.TheaterComedy
  "valentine" -> Icons.Filled.Favorite
  "ramadan" -> Icons.Filled.Bedtime
  else -> Icons.Filled.Brush
}

@Composable
fun ThemeScreen(nav: NavController) {
  val settings = LocalSettings.current
  val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  DetailScreen(nav, "") {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
      Text(t("theme"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
      for ((group, themes) in colorThemes.groupBy { it.group }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (group.isNotEmpty()) Text(
            t(group).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
          )
          Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            themes.forEachIndexed { index, theme ->
              if (index > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = MaterialTheme.colorScheme.outlineVariant)
              Row(
                Modifier.fillMaxWidth().clickable { settings.updateColorTheme(theme.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(theme.face), contentAlignment = Alignment.Center) {
                  Icon(themeIcon(theme.id), null, Modifier.size(22.dp), tint = theme.onFace)
                }
                Text(t(theme.title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (settings.colorTheme == theme.id) Icon(Icons.Outlined.Check, null, tint = if (dark) theme.dark else theme.light)
              }
            }
          }
        }
      }
    }
  }
}
