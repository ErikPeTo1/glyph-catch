package dev.equalparts.glyph_catch.screens.inventory

/**
 * The items in the Bag list the details were opened from, in its order, so you can swipe
 * through them. Without one, the details show just that item.
 */
object ItemBrowse {
    var ids: List<Int> = emptyList()

    /** 1 after going to the next item, -1 to the previous one: which way the screens slide. */
    var lastDirection: Int = 1
        private set

    /** The item next to [itemId] in [direction] (1 or -1), wrapping around; null if alone. */
    fun next(itemId: Int, direction: Int): Int? {
        val index = ids.indexOf(itemId)
        if (index == -1 || ids.size < 2) return null
        lastDirection = direction
        return ids[(index + direction).mod(ids.size)]
    }
}
