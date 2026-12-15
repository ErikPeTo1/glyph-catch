package dev.equalparts.glyph_catch.data

import androidx.room.withTransaction
import dev.equalparts.glyph_catch.gameplay.spawner.BIRCH_POOL
import dev.equalparts.glyph_catch.gameplay.spawner.SPIRITOMB_POOL

/** One of a kind: the developer's Eevee, Birch's Poochyena and the Spiritomb of the Odd Keystones. */
val GIFT_POOLS = setOf(NpcEvents.GIFT_POOL, BIRCH_POOL, SPIRITOMB_POOL)

val CaughtPokemon.isGift: Boolean get() = spawnPoolName in GIFT_POOLS

/**
 * Lets these Pokémon go, from the PC or from their details: they stay in the Pokédex, the team
 * and the companion forget them, and each one leaves a Rare Candy behind.
 */
suspend fun releasePokemon(db: PokemonDatabase, preferences: PreferencesManager, ids: List<String>) {
    val uniqueIds = ids.distinct()
    if (uniqueIds.isEmpty()) return
    val deleted = db.withTransaction {
        val dao = db.pokemonDao()
        // A fused Kyurem lets its Reshiram or Zekrom out first: releasing one never loses the other
        uniqueIds.forEach { id ->
            dao.getCaughtPokemon(id)?.takeIf { it.fusedWith != null }?.let { KyuremFusion.split(db, it) }
        }
        val held = dao.getHeldItems(uniqueIds)
        val removed = dao.deleteCaught(uniqueIds)
        if (removed > 0) {
            HeldItems.returnToBag(db, held)
            db.inventoryDao().grantItem(Item.RARE_CANDY.ordinal, removed)
        }
        removed
    }
    if (deleted == 0) return
    preferences.forgetMissingPokemon(db)
    preferences.releasedCount += deleted
    WrappedLog.edit(preferences) { WrappedLog.withReleased(it, deleted) }
}
