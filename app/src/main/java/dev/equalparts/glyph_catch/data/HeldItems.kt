package dev.equalparts.glyph_catch.data

import androidx.room.withTransaction

/**
 * Items a Pokémon holds: one each, taken from the Bag when given and back to it when taken away,
 * swapped for another or when the Pokémon is released.
 */
object HeldItems {
    fun of(pokemon: CaughtPokemon): Item? = pokemon.heldItem?.let { Item.entries.getOrNull(it) }

    /** Gives [item] to the Pokémon; what it held before goes back to the Bag. `false` if there's none left. */
    suspend fun give(db: PokemonDatabase, pokemonId: String, item: Item): Boolean = db.withTransaction {
        val inventory = db.inventoryDao()
        if ((inventory.getItem(item.ordinal)?.quantity ?: 0) <= 0) return@withTransaction false
        val pokemon = db.pokemonDao().getCaughtPokemon(pokemonId) ?: return@withTransaction false
        if (pokemon.heldItem == item.ordinal) return@withTransaction true
        inventory.useItem(item.ordinal)
        pokemon.heldItem?.let { returnToBag(db, listOf(it)) }
        db.pokemonDao().updateHeldItem(pokemonId, item.ordinal)
        matchForm(db, pokemon, item)
        true
    }

    /** Takes back what the Pokémon holds, into the Bag. */
    suspend fun take(db: PokemonDatabase, pokemonId: String) = db.withTransaction {
        val held = db.pokemonDao().getCaughtPokemon(pokemonId)?.heldItem ?: return@withTransaction
        db.pokemonDao().updateHeldItem(pokemonId, null)
        returnToBag(db, listOf(held))
        db.pokemonDao().getCaughtPokemon(pokemonId)?.let { matchForm(db, it, null) }
    }

    /** Genesect takes the color of the Drive it holds, and Rotom the shape of its appliance. */
    private suspend fun matchForm(db: PokemonDatabase, pokemon: CaughtPokemon, held: Item?) {
        val form = Forms.heldForm(pokemon.speciesId, held) ?: return
        db.pokemonDao().updateForm(pokemon.id, form)
        db.pokemonDao().insertForm(PokedexForm(pokemon.speciesId, form))
    }

    /** Puts these items (by ordinal) back in the Bag, for Pokémon that are leaving. */
    suspend fun returnToBag(db: PokemonDatabase, items: List<Int>) {
        val inventory = db.inventoryDao()
        items.groupingBy { it }.eachCount().forEach { (item, count) ->
            if (inventory.getItem(item) == null) {
                inventory.insertItem(InventoryItem(itemId = item, quantity = count))
            } else {
                inventory.addItems(item, count)
            }
        }
    }
}
