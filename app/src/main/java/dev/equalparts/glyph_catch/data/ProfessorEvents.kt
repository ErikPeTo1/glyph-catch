package dev.equalparts.glyph_catch.data

/**
 * Conversations with the professors that show up when the app is opened: Oak's welcome, each
 * regional Pokédex, the Town Map and the key items for legendary Pokémon.
 */
sealed class ProfessorEvent(val professor: Professor, val gifts: List<Item>) {
    data object Intro : ProfessorEvent(Professor.OAK, listOf(Item.POKEDEX_KANTO))

    /** For players who met Oak before he started handing out the Kanto Pokédex. */
    data object KantoPokedex : ProfessorEvent(Professor.OAK, listOf(Item.POKEDEX_KANTO))

    data class RegionPokedex(val region: Region) : ProfessorEvent(region.professor, listOfNotNull(region.pokedex))

    /** Birch thanks you for catching the Poochyena that was chasing him. */
    data object BirchThanks : ProfessorEvent(Professor.BIRCH, emptyList())

    /** Oak explains how to find a hiding legendary with the compass, once the first rumor is out. */
    data object CompassTip : ProfessorEvent(Professor.OAK, emptyList())

    /** With the first rumor out, Oak tells where they're kept: nobody found them in the Pokédex alone. */
    data object RumorTip : ProfessorEvent(Professor.OAK, emptyList())

    /** A few catches after the Eevee, Oak explains friendship and gives Leftovers to start with. */
    data object FriendshipTip : ProfessorEvent(Professor.OAK, listOf(Item.LEFTOVERS))

    /** Each professor's reward for completing their regional Pokédex (see [REGION_REWARDS]). */
    data class RegionComplete(val region: Region) :
        ProfessorEvent(region.professor, listOfNotNull(REGION_REWARDS[region]))

    /** Oak asks which region the player wants to go to next; its professor calls afterwards. */
    data class ChooseRegion(val options: List<Region>) : ProfessorEvent(Professor.OAK, emptyList())

    data object TownMap : ProfessorEvent(Professor.OAK, listOf(Item.TOWN_MAP))

    /** Oak's present for reaching Unova: the whole team earns experience. */
    data object ExpShare : ProfessorEvent(Professor.OAK, listOf(Item.EXP_SHARE))

    /** The reward for completing the national Pokédex. */
    data object ShinyCharm : ProfessorEvent(Professor.OAK, listOf(Item.SHINY_CHARM))

    data class LegendaryGifts(val by: Professor, val items: List<Item>) : ProfessorEvent(by, items)
}

object ProfessorEvents {
    /**
     * Everything the player has earned but not received yet, in the order it's told.
     */
    fun pending(
        introSeen: Boolean,
        pokedexCount: Int,
        owned: Set<Item>,
        chosen: Region? = null,
        openedAt: Map<Region, Int> = emptyMap(),
        compassTip: Boolean = false,
        rumorTip: Boolean = false,
        birchThanks: Boolean = false,
        friendshipTip: Boolean = false,
        completed: Set<Region> = emptySet()
    ): List<ProfessorEvent> {
        val events = mutableListOf<ProfessorEvent>()
        val willOwn = owned.toMutableSet()
        if (!introSeen) {
            events += ProfessorEvent.Intro
        } else if (Item.POKEDEX_KANTO !in owned) {
            events += ProfessorEvent.KantoPokedex
        }

        // One region per stage, in the order the player picks; the last one needs no asking
        val opened = openedAt.toMutableMap()
        var pick = chosen
        var path = RegionPath(willOwn, opened)
        while (true) {
            val stage = path.nextStageAt ?: break
            if (pokedexCount < stage) break
            val next = pick?.takeIf { it in path.remaining } ?: path.remaining.singleOrNull()
            if (next == null) {
                events += ProfessorEvent.ChooseRegion(path.remaining)
                break
            }
            events += ProfessorEvent.RegionPokedex(next)
            willOwn += next.pokedex!!
            opened[next] = pokedexCount
            pick = null
            path = RegionPath(willOwn, opened)
        }
        if (Item.EXP_SHARE !in willOwn && path.remaining.isEmpty()) {
            events += ProfessorEvent.ExpShare
        }
        if (Item.TOWN_MAP !in willOwn && willOwn.containsAll(REGION_POKEDEXES)) {
            events += ProfessorEvent.TownMap
        }

        if (birchThanks) events += ProfessorEvent.BirchThanks
        // Legendaries start hiding with the first rumor, so that's when Oak explains the compass
        if (compassTip && introSeen && pokedexCount >= Rumors.all.minOf { it.unlockAt }) {
            events += ProfessorEvent.CompassTip
        }
        if (rumorTip && introSeen && pokedexCount >= Rumors.all.minOf { it.unlockAt }) {
            events += ProfessorEvent.RumorTip
        }
        if (friendshipTip && introSeen) events += ProfessorEvent.FriendshipTip
        REGION_REWARDS.forEach { (region, reward) ->
            val open = region.pokedex == null || region.pokedex in willOwn
            if (reward !in willOwn && open && region in completed) events += ProfessorEvent.RegionComplete(region)
        }
        if (Item.SHINY_CHARM !in willOwn && pokedexCount >= Pokemon.POKEDEX_SIZE) {
            events += ProfessorEvent.ShinyCharm
        }

        LegendaryItems.species.keys
            .filter {
                it !in willOwn &&
                    path.progress(LegendaryItems.region(it), pokedexCount) >= LegendaryItems.unlockAt(it)
            }
            .groupBy { LegendaryItems.region(it).professor }
            .toSortedMap()
            .forEach { (professor, items) ->
                events += ProfessorEvent.LegendaryGifts(professor, items.sortedBy { LegendaryItems.unlockAt(it) })
            }
        return events
    }

    /**
     * Professors whose number is saved in the Pokégear.
     */
    fun contacts(introSeen: Boolean, owned: Set<Item>): List<Professor> = Professor.entries.filter { professor ->
        val pokedex = Region.ofProfessor(professor).pokedex
        if (pokedex == null) introSeen else pokedex in owned
    }

    suspend fun complete(event: ProfessorEvent, db: PokemonDatabase, preferences: PreferencesManager) {
        val dao = db.inventoryDao()
        if (event is ProfessorEvent.RegionPokedex) {
            val owned = dao.getAllItems()
                .filter { it.quantity > 0 }
                .mapNotNull { Item.entries.getOrNull(it.itemId) }
                .toSet()
            val stageAt = RegionPath(owned, preferences.regionOpenedAt).nextStageAt ?: REGION_STAGES.last()
            // Capped at the stage milestone so catching past it before opening the app never locks legendaries
            val opened = minOf(db.pokemonDao().getUniqueSpeciesCount(), stageAt)
            // Saved before the Pokédex lands in the Bag, so the next check already counts from here
            preferences.regionOpenedAt += event.region to opened
            preferences.chosenRegion = null
        }
        event.gifts.forEach { item ->
            if ((dao.getItem(item.ordinal)?.quantity ?: 0) > 0) return@forEach
            dao.grantItem(item.ordinal, 1)
        }
        if (event is ProfessorEvent.Intro) preferences.professorIntroSeen = true
        if (event is ProfessorEvent.CompassTip) preferences.compassTipSeen = true
        if (event is ProfessorEvent.RumorTip) preferences.rumorTipSeen = true
        if (event is ProfessorEvent.FriendshipTip) preferences.friendshipTipSeen = true
        if (event is ProfessorEvent.BirchThanks) preferences.birchThanksPending = false
        // Like in Ruby and Sapphire: the Poochyena chasing Birch turns up on the Glyph Matrix
        if (event is ProfessorEvent.RegionPokedex &&
            event.region == Region.HOENN
        ) {
            preferences.birchPoochyenaPending = true
        }
    }
}
