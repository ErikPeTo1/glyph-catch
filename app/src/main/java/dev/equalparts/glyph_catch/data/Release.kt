package dev.equalparts.glyph_catch.data

/**
 * Lets these Pokémon go, from the PC or from their details: they stay in the Pokédex, the team
 * and the companion forget them, and each one leaves a Rare Candy behind.
 */
suspend fun releasePokemon(db: PokemonDatabase, preferences: PreferencesManager, ids: List<String>) {
    if (ids.isEmpty()) return
    // A fused Kyurem lets its Reshiram or Zekrom out first: releasing one never loses the other
    ids.forEach { id ->
        db.pokemonDao().getCaughtPokemon(id)?.takeIf { it.fusedWith != null }?.let { KyuremFusion.split(db, it) }
    }
    HeldItems.returnToBag(db, db.pokemonDao().getHeldItems(ids))
    db.pokemonDao().deleteCaught(ids)
    preferences.forgetMissingPokemon(db)
    preferences.releasedCount += ids.size
    WrappedLog.edit(preferences) { WrappedLog.withReleased(it, ids.size) }
    val inventoryDao = db.inventoryDao()
    if (inventoryDao.getItem(Item.RARE_CANDY.ordinal) == null) {
        inventoryDao.insertItem(InventoryItem(itemId = Item.RARE_CANDY.ordinal, quantity = ids.size))
    } else {
        inventoryDao.addItems(Item.RARE_CANDY.ordinal, ids.size)
    }
}
