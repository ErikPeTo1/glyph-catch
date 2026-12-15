package dev.equalparts.glyph_catch.data

import androidx.room.withTransaction

/**
 * Gems and the typed incenses Howard makes with them: one Incense and [GEMS_PER_INCENSE] Gems of a type
 * give that type's incense. Electric is left out, since charging the phone already brings them.
 * The Sea, Rose, Odd and Rock Incense are the games' own; the rest follow their pattern.
 */
object Incenses {
    const val GEMS_PER_INCENSE = 5

    /** While a typed incense burns, Pokémon of its type weigh this much more, like Water in the rain. */
    const val TYPE_BOOST = 5.0f

    val TYPES: List<Type> = Type.entries - Type.ELECTRIC

    val GEM_OF: Map<Type, Item> = TYPES.zip(
        listOf(
            Item.NORMAL_GEM, Item.FIRE_GEM, Item.WATER_GEM, Item.GRASS_GEM, Item.ICE_GEM, Item.FIGHTING_GEM,
            Item.POISON_GEM, Item.GROUND_GEM, Item.FLYING_GEM, Item.PSYCHIC_GEM, Item.BUG_GEM, Item.ROCK_GEM,
            Item.GHOST_GEM, Item.DRAGON_GEM, Item.DARK_GEM, Item.STEEL_GEM, Item.FAIRY_GEM
        )
    ).toMap()

    val INCENSE_OF: Map<Type, Item> = TYPES.zip(
        listOf(
            Item.NORMAL_INCENSE, Item.FIRE_INCENSE, Item.SEA_INCENSE, Item.ROSE_INCENSE, Item.ICE_INCENSE,
            Item.FIGHTING_INCENSE, Item.POISON_INCENSE, Item.GROUND_INCENSE, Item.FLYING_INCENSE,
            Item.ODD_INCENSE, Item.BUG_INCENSE, Item.ROCK_INCENSE, Item.GHOST_INCENSE, Item.DRAGON_INCENSE,
            Item.DARK_INCENSE, Item.STEEL_INCENSE, Item.FAIRY_INCENSE
        )
    ).toMap()

    val GEMS: List<Item> = GEM_OF.values.toList()
    val TYPED: List<Item> = INCENSE_OF.values.toList()

    /** The plain Incense and every typed one: only one of them burns at a time, the rest wait in line. */
    val ALL: List<Item> = listOf(Item.INCENSE) + TYPED

    private val typeOfIncense = INCENSE_OF.entries.associate { (type, item) -> item to type }

    fun typeOf(incense: Item): Type? = typeOfIncense[incense]

    /** The types Howard can make an incense of with this Bag: an Incense and enough Gems of the type. */
    fun makeable(stock: Map<Item, Int>): List<Type> = if ((stock[Item.INCENSE] ?: 0) < 1) {
        emptyList()
    } else {
        TYPES.filter { (stock[GEM_OF.getValue(it)] ?: 0) >= GEMS_PER_INCENSE }
    }

    /** Howard's work: an Incense and five Gems of [type] for that type's incense, all or nothing. */
    suspend fun infuse(db: PokemonDatabase, type: Type): Boolean = db.withTransaction {
        val dao = db.inventoryDao()
        val stock = dao.getAllItems().mapNotNull { row ->
            Item.entries.getOrNull(row.itemId)?.let { it to row.quantity }
        }
        if (type !in makeable(stock.toMap())) return@withTransaction false
        dao.useItems(Item.INCENSE.ordinal, 1)
        dao.useItems(GEM_OF.getValue(type).ordinal, GEMS_PER_INCENSE)
        val incense = INCENSE_OF.getValue(type)
        dao.insertItem(InventoryItem(itemId = incense.ordinal, quantity = 0))
        dao.addItems(incense.ordinal, 1)
        true
    }

    private val ordinals = ALL.mapTo(HashSet()) { it.ordinal }

    /** The incenses lit and not burnt out, in the order they burn: the first one may be burning, the rest wait. */
    fun line(active: List<ActiveItem>, now: Long): List<ActiveItem> =
        active.filter { it.itemId in ordinals && it.expiresAt > now }.sortedBy { it.activatedAt }

    /** The incense burning right now, if any. */
    fun burning(active: List<ActiveItem>, now: Long = System.currentTimeMillis()): Item? =
        line(active, now).firstOrNull { it.activatedAt <= now }?.let { Item.entries[it.itemId] }

    /**
     * Lights [count] of [incense]: the rows to save. One already in line burns that much longer and
     * pushes back whatever waits behind it; a new one joins the end of the line.
     */
    fun light(active: List<ActiveItem>, incense: Item, now: Long, durationMinutes: Int, count: Int): List<ActiveItem> {
        val line = line(active, now)
        val added = count * durationMinutes * 60_000L
        val own = line.firstOrNull { it.itemId == incense.ordinal }
        if (own == null) {
            val start = maxOf(now, line.maxOfOrNull { it.expiresAt } ?: now)
            return listOf(ActiveItem(itemId = incense.ordinal, activatedAt = start, expiresAt = start + added))
        }
        return line.map { row ->
            when {
                row.itemId == incense.ordinal -> row.copy(expiresAt = row.expiresAt + added)
                row.activatedAt >= own.expiresAt -> row.copy(
                    activatedAt = row.activatedAt + added,
                    expiresAt = row.expiresAt + added
                )
                else -> row
            }
        }
    }

    /**
     * Lays the line out again in [order], from [now], each incense keeping the time it has left: the one
     * burning what's left of it, the waiting ones all of theirs. Incenses left out of [order] are put out.
     */
    fun relay(line: List<ActiveItem>, order: List<Item>, now: Long): List<ActiveItem> {
        var start = now
        return order.mapNotNull { item -> line.firstOrNull { it.itemId == item.ordinal } }.map { row ->
            val left = row.expiresAt - maxOf(now, row.activatedAt)
            row.copy(activatedAt = start, expiresAt = start + left).also { start += left }
        }
    }

    /** Saves the line in [order], putting out the incenses left out of it (their time is lost). */
    suspend fun reorder(db: PokemonDatabase, order: List<Item>, now: Long = System.currentTimeMillis()) =
        db.withTransaction {
            val dao = db.activeItemDao()
            val line = line(dao.getAllRaw(), now)
            line.forEach { dao.deactivateItem(it.itemId) }
            dao.insertAll(relay(line, order, now))
        }
}

val Item.isGem: Boolean get() = this in Incenses.GEMS
val Item.isIncense: Boolean get() = this in Incenses.ALL
