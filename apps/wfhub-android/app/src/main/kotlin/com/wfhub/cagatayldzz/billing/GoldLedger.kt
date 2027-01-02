package com.wfhub.cagatayldzz.billing

internal class GoldPack(val productId: String, val gold: Int)

/**
 * The app's own gold, bought with real money and spent inside WFHub only. It has nothing to do with the Warframe Market
 * (the Market tab) or with the game's platinum and credits. iOS: `Core/GoldLedger.swift`.
 *
 * The balance is not stored: it is what was bought minus what was unlocked, so a purchase counts once however often Play
 * hands it over.
 *
 * @param credits gold bought, by purchase token
 * @param icons gold paid, by unlocked icon
 */
internal data class GoldLedger(val credits: Map<String, Int> = emptyMap(), val icons: Map<String, Int> = emptyMap()) {
  val balance get() = (credits.values.sum() - icons.values.sum()).coerceAtLeast(0)

  /** The usual icon is everybody's. */
  fun owns(icon: String) = icon == "Default" || icon in icons

  fun credit(gold: Int, token: String) = copy(credits = credits + (token to gold))

  /** Null when there is not enough gold. */
  fun unlock(icon: String): GoldLedger? = when {
    owns(icon) -> this
    balance < ICON_PRICE -> null
    else -> copy(icons = icons + (icon to ICON_PRICE))
  }

  companion object {
    const val ICON_PRICE = 200
    val packs = listOf(
      GoldPack("gold_small", 200),
      GoldPack("gold_medium", 550),
      GoldPack("gold_large", 1200),
      GoldPack("gold_xlarge", 2600),
      GoldPack("gold_huge", 6000),
    )
  }
}
