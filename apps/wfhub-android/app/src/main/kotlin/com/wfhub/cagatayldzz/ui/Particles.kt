package com.wfhub.cagatayldzz.ui

import android.content.Context
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** The drifting particles of a theme, as iOS's `AppTheme.Particles` (speed in dp per second). */
internal class Particles(
  val dark: Color, val light: Color, val rising: Boolean = false, val count: Int = 12,
  val speed: ClosedFloatingPointRange<Float> = 22f..52f, val opacity: Float = 1f,
)

private fun p(dark: Long, light: Long, rising: Boolean = false, count: Int = 12, speed: ClosedFloatingPointRange<Float> = 22f..52f, opacity: Float = 1f) =
  Particles(Color(0xFF000000 or dark), Color(0xFF000000 or light), rising, count, speed, opacity)

/** By theme id; the same values as iOS's `AppTheme.look` (themes without an entry have none). */
internal val themeParticles = mapOf(
  "tau" to p(0xFF9A5A, 0xC8602A, true, 8, 8f..20f),
  "winter" to p(0xFFFFFF, 0x8CBFE0, count = 18),
  "newYear" to p(0xFFFFFF, 0x8CBFE0, count = 18, opacity = 0.6f),
  "grineer" to p(0xFFB070, 0xE0732B, true, 10, 30f..60f),
  "corpus" to p(0x9FEFFF, 0x2BA8C4, true, 9, 14f..30f),
  "infested" to p(0xA6DC6C, 0x5C9A2E, true, 10, 12f..28f),
  "orokin" to p(0xFFE08F, 0xC9A23A, true, 10, 10f..24f),
  "sentient" to p(0x5FE0D0, 0x2BA89A, true, 10, 14f..34f),
  "void" to p(0xB9A0FF, 0x7A5AD0, true, 12, 12f..30f),
  "duviri" to p(0xF1DDBA, 0xC9A870, count = 7, speed = 12f..26f),
  "hex" to p(0xF8A030, 0xC8701A, true, 8, 24f..50f),
  "cetus" to p(0xFFD08A, 0xE0902A, true, 8, 8f..20f),
  "stalker" to p(0x7FD6A0, 0x3E8A62, true, 6, 8f..18f),
  "narmer" to p(0xE05050, 0xB02828, true, 8, 8f..20f),
  "murmur" to p(0xD8C8A8, 0x9A8864, count = 8, speed = 10f..22f),
  "scaldra" to p(0xC6FF3A, 0x7AA81A, true, 8, 10f..24f),
  "techrot" to p(0x8FD8C8, 0x3E9A88, true, 8, 14f..34f),
  "anarchs" to p(0xD8B070, 0xA8782A, count = 8, speed = 10f..24f),
  "valentine" to p(0xFF9CC0, 0xE0507F, true, 8, 14f..30f),
  "ramadan" to p(0xF2C14E, 0xC9A23A, true, 7, 8f..20f),
)

private class Particle(
  val x: Float, val phase: Float, val speed: Float, val diameter: Float, val sway: Float,
  val swayDuration: Float, val swayPhase: Float, val opacity: Float,
)

/** Animations are off in the system settings, or the battery saver is on: the particles stay away, as with iOS's Reduce Motion and Low Power Mode. */
private fun motionReduced(context: Context): Boolean {
  val off = AndroidSettings.Global.getFloat(context.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
  val saving = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
  return off || saving
}

/**
 * Soft particles crossing the screen from one edge to the other, swaying a little; each has its own size, speed and start, so the
 * screen is full from the first frame. One clock drives them and it is read only while drawing, so nothing is recomposed per frame.
 */
@Composable
internal fun ParticleField(themeId: String, dark: Boolean, modifier: Modifier = Modifier) {
  val spec = themeParticles[themeId] ?: return
  val context = LocalContext.current
  if (remember { motionReduced(context) }) return
  val particles = remember(themeId) {
    val random = Random(themeId.hashCode())
    List(spec.count) {
      Particle(
        x = random.nextFloat(), phase = random.nextFloat(), speed = spec.speed.start + random.nextFloat() * (spec.speed.endInclusive - spec.speed.start),
        diameter = 2.8f + random.nextFloat() * 3.7f, sway = 6f + random.nextFloat() * 14f, swayDuration = 2.5f + random.nextFloat() * 3f,
        swayPhase = random.nextFloat(), opacity = 0.35f + random.nextFloat() * 0.5f,
      )
    }
  }
  var seconds by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(Unit) {
    val start = withFrameNanos { it }
    while (true) withFrameNanos { seconds = (it - start) / 1_000_000_000f }
  }
  val color = if (dark) spec.dark else spec.light
  Canvas(modifier.fillMaxSize()) {
    val t = seconds
    val height = size.height
    for (particle in particles) {
      val diameter = particle.diameter * density
      val distance = height + 2 * diameter
      val duration = distance / (particle.speed * density)
      val progress = ((particle.phase * duration + t) % duration) / duration
      val y = if (spec.rising) height + diameter - progress * distance else -diameter + progress * distance
      // Back and forth between -sway and +sway, slowing at the ends.
      val x = particle.x * size.width + particle.sway * density * sin(PI.toFloat() * (t / particle.swayDuration + particle.swayPhase))
      val alpha = particle.opacity * spec.opacity
      val radius = diameter / 2f
      drawCircle(
        Brush.radialGradient(0.4f to color.copy(alpha = alpha), 1f to color.copy(alpha = 0f), center = Offset(x, y), radius = radius),
        radius = radius, center = Offset(x, y),
      )
    }
  }
}
