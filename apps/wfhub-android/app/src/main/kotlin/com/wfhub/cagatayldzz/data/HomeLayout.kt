package com.wfhub.cagatayldzz.data

/**
 * The parts of the Home screen that can be moved and hidden, in their default order. The header, the banners and the notices
 * about loading stay where they are. iOS: `HomeBlock`.
 */
enum class HomeBlock(val id: String) {
  Worlds("worlds"), Today("today"), Mastery("mastery"), Trader("trader"), Alerts("alerts"), Events("events"), News("news")
}

/** The chosen order and visibility, stored as `worlds,today,-mastery,…` (a leading `-` hides). Empty is the default. */
data class HomeLayout(val order: List<HomeBlock>, val hidden: Set<HomeBlock>) {
  val visible: List<HomeBlock> get() = order.filter { it !in hidden }

  val stored: String get() = order.joinToString(",") { (if (it in hidden) "-" else "") + it.id }

  fun toggle(block: HomeBlock) = copy(hidden = if (block in hidden) hidden - block else hidden + block)

  /** [block] moved by [step] places, staying inside the list. */
  fun move(block: HomeBlock, step: Int): HomeLayout {
    val from = order.indexOf(block)
    val to = (from + step).coerceIn(0, order.lastIndex)
    return copy(order = order.toMutableList().apply { add(to, removeAt(from)) })
  }

  companion object {
    fun of(stored: String): HomeLayout {
      val order = mutableListOf<HomeBlock>()
      val hidden = mutableSetOf<HomeBlock>()
      for (entry in stored.split(",")) {
        val block = HomeBlock.entries.firstOrNull { it.id == entry.removePrefix("-") } ?: continue
        if (block in order) continue
        order.add(block)
        if (entry.startsWith("-")) hidden.add(block)
      }
      // A part that is not in the stored layout (added by an update) goes after its neighbour of the default order.
      HomeBlock.entries.forEachIndexed { index, block ->
        if (block !in order) {
          val previous = HomeBlock.entries.take(index).lastOrNull { it in order }
          order.add(previous?.let { order.indexOf(it) + 1 } ?: 0, block)
        }
      }
      return HomeLayout(order, hidden)
    }
  }
}
