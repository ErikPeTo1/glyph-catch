package dev.equalparts.glyph_catch.data

/**
 * Pokémon species definition for storage in the [Pokemon] object.
 */
data class PokemonSpecies(
    val id: Int,
    val name: String,
    val type1: Type,
    val type2: Type? = null,
    val evolvesTo: MutableList<Int> = mutableListOf(),
    var evolutionRequirement: EvolutionRequirement? = null
)

/**
 * Pokémon type identifiers.
 */
@Suppress("unused")
enum class Type {
    NORMAL, FIRE, WATER, ELECTRIC, GRASS, ICE, FIGHTING, POISON, GROUND,
    FLYING, PSYCHIC, BUG, ROCK, GHOST, DRAGON, DARK, STEEL, FAIRY
}

/**
 * Evolution requirement definition for a [PokemonSpecies].
 */
sealed class EvolutionRequirement {
    data class Level(val level: Int) : EvolutionRequirement()
    data class Stone(val item: Item) : EvolutionRequirement()
    object Trade : EvolutionRequirement()

    /** Levels up while friendship is high enough, at a given time of day for some. */
    data class Friendship(val time: DayTime? = null) : EvolutionRequirement()
}

/**
 * Obtainable item identifiers.
 */
enum class Item {
    FIRE_STONE,
    WATER_STONE,
    THUNDER_STONE,
    LEAF_STONE,
    MOON_STONE,
    SUN_STONE,
    SUPER_ROD,
    RARE_CANDY,
    LINKING_CORD,
    REPEL,
    SHINY_STONE,
    DUSK_STONE,
    DAWN_STONE,
    ICE_STONE,
    OLD_ROD,
    GOOD_ROD,

    // Key items: regional Pokédexes, the Town Map and the items legendary Pokémon need
    POKEDEX_JOHTO,
    POKEDEX_HOENN,
    POKEDEX_SINNOH,
    POKEDEX_UNOVA,
    TOWN_MAP,
    OLD_SEA_MAP,
    TIDAL_BELL,
    CLEAR_BELL,
    METEORITE,
    EON_TICKET,
    BLUE_ORB,
    RED_ORB,
    JADE_ORB,
    ADAMANT_ORB,
    LUSTROUS_ORB,
    GRISEOUS_ORB,
    LUNAR_WING,
    MAGMA_STONE,
    MEMBER_CARD,
    OAKS_LETTER,
    AZURE_FLUTE,
    LIBERTY_PASS,
    LIGHT_STONE,
    DARK_STONE,
    DNA_SPLICERS,
    REVEAL_GLASS,
    POKEDEX_KANTO,
    SHINY_CHARM,
    EXP_SHARE,
    SUPER_REPEL,
    HONEY,
    INCENSE,

    // Fossils dug up in the mine (the saved Bag uses the ordinal: only ever add at the end)
    HELIX_FOSSIL,
    DOME_FOSSIL,
    OLD_AMBER,
    ROOT_FOSSIL,
    CLAW_FOSSIL,
    SKULL_FOSSIL,
    ARMOR_FOSSIL,
    COVER_FOSSIL,
    PLUME_FOSSIL,
    MAX_REVIVE,

    // Held by a Pokémon
    LEFTOVERS,

    // Each professor's reward for completing their regional Pokédex
    ITEMFINDER,
    RADIO_CARD,
    MACH_BIKE,
    POKE_RADAR,
    OVAL_CHARM,
    REVIVE,

    // More treasures from the mine
    HEART_SCALE,
    PRISM_SCALE,
    ODD_KEYSTONE,
    SOOTHE_BELL,
    LUCKY_EGG,
    MAX_REPEL,
    DOUSE_DRIVE,
    SHOCK_DRIVE,
    BURN_DRIVE,
    CHILL_DRIVE,
    MICROWAVE,
    WASHING_MACHINE,
    FRIDGE,
    ELECTRIC_FAN,
    LAWN_MOWER,

    // Gems from the mine, one per type but Electric (see [Incenses])
    NORMAL_GEM,
    FIRE_GEM,
    WATER_GEM,
    GRASS_GEM,
    ICE_GEM,
    FIGHTING_GEM,
    POISON_GEM,
    GROUND_GEM,
    FLYING_GEM,
    PSYCHIC_GEM,
    BUG_GEM,
    ROCK_GEM,
    GHOST_GEM,
    DRAGON_GEM,
    DARK_GEM,
    STEEL_GEM,
    FAIRY_GEM,

    // Typed incenses Howard makes from an Incense and five Gems
    NORMAL_INCENSE,
    FIRE_INCENSE,
    SEA_INCENSE,
    ROSE_INCENSE,
    ICE_INCENSE,
    FIGHTING_INCENSE,
    POISON_INCENSE,
    GROUND_INCENSE,
    FLYING_INCENSE,
    ODD_INCENSE,
    BUG_INCENSE,
    ROCK_INCENSE,
    GHOST_INCENSE,
    DRAGON_INCENSE,
    DARK_INCENSE,
    STEEL_INCENSE,
    FAIRY_INCENSE,

    // What Roark takes for the mine's upgrades
    SPHERE
}

/**
 * The list of Pokémon species that have been added to the game.
 */
@Suppress("unused")
object Pokemon {
    private val entries = mutableMapOf<Int, PokemonSpecies>()

    data class EvolutionFrom(val source: PokemonSpecies, val requirement: EvolutionRequirement)

    infix fun PokemonSpecies.at(level: Int) = EvolutionFrom(this, EvolutionRequirement.Level(level))
    infix fun PokemonSpecies.with(stone: Item) = EvolutionFrom(this, EvolutionRequirement.Stone(stone))
    val PokemonSpecies.byTrade get() = EvolutionFrom(this, EvolutionRequirement.Trade)
    val PokemonSpecies.byFriendship get() = EvolutionFrom(this, EvolutionRequirement.Friendship())
    val PokemonSpecies.byFriendshipByDay get() = EvolutionFrom(this, EvolutionRequirement.Friendship(DayTime.DAY))
    val PokemonSpecies.byFriendshipAtNight get() = EvolutionFrom(this, EvolutionRequirement.Friendship(DayTime.NIGHT))

    private fun add(
        id: Int,
        name: String,
        type1: Type,
        type2: Type? = null,
        from: EvolutionFrom? = null
    ): PokemonSpecies {
        val species = PokemonSpecies(id, name, type1, type2, evolutionRequirement = from?.requirement)
        entries[id] = species
        from?.source?.evolvesTo?.add(id)
        return species
    }

    /**
     * Links an evolution whose pre-evolution has a higher Pokédex number (baby Pokémon).
     */
    private fun evolve(target: PokemonSpecies, from: EvolutionFrom) {
        target.evolutionRequirement = from.requirement
        from.source.evolvesTo.add(target.id)
    }

    val BULBASAUR = add(1, "Bulbasaur", Type.GRASS, Type.POISON)
    val IVYSAUR = add(2, "Ivysaur", Type.GRASS, Type.POISON, from = BULBASAUR at 16)
    val VENUSAUR = add(3, "Venusaur", Type.GRASS, Type.POISON, from = IVYSAUR at 32)
    val CHARMANDER = add(4, "Charmander", Type.FIRE)
    val CHARMELEON = add(5, "Charmeleon", Type.FIRE, from = CHARMANDER at 16)
    val CHARIZARD = add(6, "Charizard", Type.FIRE, Type.FLYING, from = CHARMELEON at 36)
    val SQUIRTLE = add(7, "Squirtle", Type.WATER)
    val WARTORTLE = add(8, "Wartortle", Type.WATER, from = SQUIRTLE at 16)
    val BLASTOISE = add(9, "Blastoise", Type.WATER, from = WARTORTLE at 36)
    val CATERPIE = add(10, "Caterpie", Type.BUG)
    val METAPOD = add(11, "Metapod", Type.BUG, from = CATERPIE at 7)
    val BUTTERFREE = add(12, "Butterfree", Type.BUG, Type.FLYING, from = METAPOD at 10)
    val WEEDLE = add(13, "Weedle", Type.BUG, Type.POISON)
    val KAKUNA = add(14, "Kakuna", Type.BUG, Type.POISON, from = WEEDLE at 7)
    val BEEDRILL = add(15, "Beedrill", Type.BUG, Type.POISON, from = KAKUNA at 10)
    val PIDGEY = add(16, "Pidgey", Type.NORMAL, Type.FLYING)
    val PIDGEOTTO = add(17, "Pidgeotto", Type.NORMAL, Type.FLYING, from = PIDGEY at 18)
    val PIDGEOT = add(18, "Pidgeot", Type.NORMAL, Type.FLYING, from = PIDGEOTTO at 36)
    val RATTATA = add(19, "Rattata", Type.NORMAL)
    val RATICATE = add(20, "Raticate", Type.NORMAL, from = RATTATA at 20)
    val SPEAROW = add(21, "Spearow", Type.NORMAL, Type.FLYING)
    val FEAROW = add(22, "Fearow", Type.NORMAL, Type.FLYING, from = SPEAROW at 20)
    val EKANS = add(23, "Ekans", Type.POISON)
    val ARBOK = add(24, "Arbok", Type.POISON, from = EKANS at 22)
    val PIKACHU = add(25, "Pikachu", Type.ELECTRIC)
    val RAICHU = add(26, "Raichu", Type.ELECTRIC, from = PIKACHU with Item.THUNDER_STONE)
    val SANDSHREW = add(27, "Sandshrew", Type.GROUND)
    val SANDSLASH = add(28, "Sandslash", Type.GROUND, from = SANDSHREW at 22)
    val NIDORAN_F = add(29, "Nidoran♀", Type.POISON)
    val NIDORINA = add(30, "Nidorina", Type.POISON, from = NIDORAN_F at 16)
    val NIDOQUEEN = add(31, "Nidoqueen", Type.POISON, Type.GROUND, from = NIDORINA with Item.MOON_STONE)
    val NIDORAN_M = add(32, "Nidoran♂", Type.POISON)
    val NIDORINO = add(33, "Nidorino", Type.POISON, from = NIDORAN_M at 16)
    val NIDOKING = add(34, "Nidoking", Type.POISON, Type.GROUND, from = NIDORINO with Item.MOON_STONE)
    val CLEFAIRY = add(35, "Clefairy", Type.FAIRY)
    val CLEFABLE = add(36, "Clefable", Type.FAIRY, from = CLEFAIRY with Item.MOON_STONE)
    val VULPIX = add(37, "Vulpix", Type.FIRE)
    val NINETALES = add(38, "Ninetales", Type.FIRE, from = VULPIX with Item.FIRE_STONE)
    val JIGGLYPUFF = add(39, "Jigglypuff", Type.NORMAL, Type.FAIRY)
    val WIGGLYTUFF = add(40, "Wigglytuff", Type.NORMAL, Type.FAIRY, from = JIGGLYPUFF with Item.MOON_STONE)
    val ZUBAT = add(41, "Zubat", Type.POISON, Type.FLYING)
    val GOLBAT = add(42, "Golbat", Type.POISON, Type.FLYING, from = ZUBAT at 22)
    val ODDISH = add(43, "Oddish", Type.GRASS, Type.POISON)
    val GLOOM = add(44, "Gloom", Type.GRASS, Type.POISON, from = ODDISH at 21)
    val VILEPLUME = add(45, "Vileplume", Type.GRASS, Type.POISON, from = GLOOM with Item.LEAF_STONE)
    val PARAS = add(46, "Paras", Type.BUG, Type.GRASS)
    val PARASECT = add(47, "Parasect", Type.BUG, Type.GRASS, from = PARAS at 24)
    val VENONAT = add(48, "Venonat", Type.BUG, Type.POISON)
    val VENOMOTH = add(49, "Venomoth", Type.BUG, Type.POISON, from = VENONAT at 31)
    val DIGLETT = add(50, "Diglett", Type.GROUND)
    val DUGTRIO = add(51, "Dugtrio", Type.GROUND, from = DIGLETT at 26)
    val MEOWTH = add(52, "Meowth", Type.NORMAL)
    val PERSIAN = add(53, "Persian", Type.NORMAL, from = MEOWTH at 28)
    val PSYDUCK = add(54, "Psyduck", Type.WATER)
    val GOLDUCK = add(55, "Golduck", Type.WATER, from = PSYDUCK at 33)
    val MANKEY = add(56, "Mankey", Type.FIGHTING)
    val PRIMEAPE = add(57, "Primeape", Type.FIGHTING, from = MANKEY at 28)
    val GROWLITHE = add(58, "Growlithe", Type.FIRE)
    val ARCANINE = add(59, "Arcanine", Type.FIRE, from = GROWLITHE with Item.FIRE_STONE)
    val POLIWAG = add(60, "Poliwag", Type.WATER)
    val POLIWHIRL = add(61, "Poliwhirl", Type.WATER, from = POLIWAG at 25)
    val POLIWRATH = add(62, "Poliwrath", Type.WATER, Type.FIGHTING, from = POLIWHIRL with Item.WATER_STONE)
    val ABRA = add(63, "Abra", Type.PSYCHIC)
    val KADABRA = add(64, "Kadabra", Type.PSYCHIC, from = ABRA at 16)
    val ALAKAZAM = add(65, "Alakazam", Type.PSYCHIC, from = KADABRA.byTrade)
    val MACHOP = add(66, "Machop", Type.FIGHTING)
    val MACHOKE = add(67, "Machoke", Type.FIGHTING, from = MACHOP at 28)
    val MACHAMP = add(68, "Machamp", Type.FIGHTING, from = MACHOKE.byTrade)
    val BELLSPROUT = add(69, "Bellsprout", Type.GRASS, Type.POISON)
    val WEEPINBELL = add(70, "Weepinbell", Type.GRASS, Type.POISON, from = BELLSPROUT at 21)
    val VICTREEBEL = add(71, "Victreebel", Type.GRASS, Type.POISON, from = WEEPINBELL with Item.LEAF_STONE)
    val TENTACOOL = add(72, "Tentacool", Type.WATER, Type.POISON)
    val TENTACRUEL = add(73, "Tentacruel", Type.WATER, Type.POISON, from = TENTACOOL at 30)
    val GEODUDE = add(74, "Geodude", Type.ROCK, Type.GROUND)
    val GRAVELER = add(75, "Graveler", Type.ROCK, Type.GROUND, from = GEODUDE at 25)
    val GOLEM = add(76, "Golem", Type.ROCK, Type.GROUND, from = GRAVELER.byTrade)
    val PONYTA = add(77, "Ponyta", Type.FIRE)
    val RAPIDASH = add(78, "Rapidash", Type.FIRE, from = PONYTA at 40)
    val SLOWPOKE = add(79, "Slowpoke", Type.WATER, Type.PSYCHIC)
    val SLOWBRO = add(80, "Slowbro", Type.WATER, Type.PSYCHIC, from = SLOWPOKE at 37)
    val MAGNEMITE = add(81, "Magnemite", Type.ELECTRIC, Type.STEEL)
    val MAGNETON = add(82, "Magneton", Type.ELECTRIC, Type.STEEL, from = MAGNEMITE at 30)
    val FARFETCHD = add(83, "Farfetch'd", Type.NORMAL, Type.FLYING)
    val DODUO = add(84, "Doduo", Type.NORMAL, Type.FLYING)
    val DODRIO = add(85, "Dodrio", Type.NORMAL, Type.FLYING, from = DODUO at 31)
    val SEEL = add(86, "Seel", Type.WATER)
    val DEWGONG = add(87, "Dewgong", Type.WATER, Type.ICE, from = SEEL at 34)
    val GRIMER = add(88, "Grimer", Type.POISON)
    val MUK = add(89, "Muk", Type.POISON, from = GRIMER at 38)
    val SHELLDER = add(90, "Shellder", Type.WATER)
    val CLOYSTER = add(91, "Cloyster", Type.WATER, Type.ICE, from = SHELLDER with Item.WATER_STONE)
    val GASTLY = add(92, "Gastly", Type.GHOST, Type.POISON)
    val HAUNTER = add(93, "Haunter", Type.GHOST, Type.POISON, from = GASTLY at 25)
    val GENGAR = add(94, "Gengar", Type.GHOST, Type.POISON, from = HAUNTER.byTrade)
    val ONIX = add(95, "Onix", Type.ROCK, Type.GROUND)
    val DROWZEE = add(96, "Drowzee", Type.PSYCHIC)
    val HYPNO = add(97, "Hypno", Type.PSYCHIC, from = DROWZEE at 26)
    val KRABBY = add(98, "Krabby", Type.WATER)
    val KINGLER = add(99, "Kingler", Type.WATER, from = KRABBY at 28)
    val VOLTORB = add(100, "Voltorb", Type.ELECTRIC)
    val ELECTRODE = add(101, "Electrode", Type.ELECTRIC, from = VOLTORB at 30)
    val EXEGGCUTE = add(102, "Exeggcute", Type.GRASS, Type.PSYCHIC)
    val EXEGGUTOR = add(103, "Exeggutor", Type.GRASS, Type.PSYCHIC, from = EXEGGCUTE with Item.LEAF_STONE)
    val CUBONE = add(104, "Cubone", Type.GROUND)
    val MAROWAK = add(105, "Marowak", Type.GROUND, from = CUBONE at 28)
    val HITMONLEE = add(106, "Hitmonlee", Type.FIGHTING)
    val HITMONCHAN = add(107, "Hitmonchan", Type.FIGHTING)
    val LICKITUNG = add(108, "Lickitung", Type.NORMAL)
    val KOFFING = add(109, "Koffing", Type.POISON)
    val WEEZING = add(110, "Weezing", Type.POISON, from = KOFFING at 35)
    val RHYHORN = add(111, "Rhyhorn", Type.GROUND, Type.ROCK)
    val RHYDON = add(112, "Rhydon", Type.GROUND, Type.ROCK, from = RHYHORN at 42)
    val CHANSEY = add(113, "Chansey", Type.NORMAL)
    val TANGELA = add(114, "Tangela", Type.GRASS)
    val KANGASKHAN = add(115, "Kangaskhan", Type.NORMAL)
    val HORSEA = add(116, "Horsea", Type.WATER)
    val SEADRA = add(117, "Seadra", Type.WATER, from = HORSEA at 32)
    val GOLDEEN = add(118, "Goldeen", Type.WATER)
    val SEAKING = add(119, "Seaking", Type.WATER, from = GOLDEEN at 33)
    val STARYU = add(120, "Staryu", Type.WATER)
    val STARMIE = add(121, "Starmie", Type.WATER, Type.PSYCHIC, from = STARYU with Item.WATER_STONE)
    val MR_MIME = add(122, "Mr. Mime", Type.PSYCHIC, Type.FAIRY)
    val SCYTHER = add(123, "Scyther", Type.BUG, Type.FLYING)
    val JYNX = add(124, "Jynx", Type.ICE, Type.PSYCHIC)
    val ELECTABUZZ = add(125, "Electabuzz", Type.ELECTRIC)
    val MAGMAR = add(126, "Magmar", Type.FIRE)
    val PINSIR = add(127, "Pinsir", Type.BUG)
    val TAUROS = add(128, "Tauros", Type.NORMAL)
    val MAGIKARP = add(129, "Magikarp", Type.WATER)
    val GYARADOS = add(130, "Gyarados", Type.WATER, Type.FLYING, from = MAGIKARP at 20)
    val LAPRAS = add(131, "Lapras", Type.WATER, Type.ICE)
    val DITTO = add(132, "Ditto", Type.NORMAL)
    val EEVEE = add(133, "Eevee", Type.NORMAL)
    val VAPOREON = add(134, "Vaporeon", Type.WATER, from = EEVEE with Item.WATER_STONE)
    val JOLTEON = add(135, "Jolteon", Type.ELECTRIC, from = EEVEE with Item.THUNDER_STONE)
    val FLAREON = add(136, "Flareon", Type.FIRE, from = EEVEE with Item.FIRE_STONE)
    val PORYGON = add(137, "Porygon", Type.NORMAL)
    val OMANYTE = add(138, "Omanyte", Type.ROCK, Type.WATER)
    val OMASTAR = add(139, "Omastar", Type.ROCK, Type.WATER, from = OMANYTE at 40)
    val KABUTO = add(140, "Kabuto", Type.ROCK, Type.WATER)
    val KABUTOPS = add(141, "Kabutops", Type.ROCK, Type.WATER, from = KABUTO at 40)
    val AERODACTYL = add(142, "Aerodactyl", Type.ROCK, Type.FLYING)
    val SNORLAX = add(143, "Snorlax", Type.NORMAL)
    val ARTICUNO = add(144, "Articuno", Type.ICE, Type.FLYING)
    val ZAPDOS = add(145, "Zapdos", Type.ELECTRIC, Type.FLYING)
    val MOLTRES = add(146, "Moltres", Type.FIRE, Type.FLYING)
    val DRATINI = add(147, "Dratini", Type.DRAGON)
    val DRAGONAIR = add(148, "Dragonair", Type.DRAGON, from = DRATINI at 30)
    val DRAGONITE = add(149, "Dragonite", Type.DRAGON, Type.FLYING, from = DRAGONAIR at 55)
    val MEWTWO = add(150, "Mewtwo", Type.PSYCHIC)
    val MEW = add(151, "Mew", Type.PSYCHIC)

    val CHIKORITA = add(152, "Chikorita", Type.GRASS)
    val BAYLEEF = add(153, "Bayleef", Type.GRASS, from = CHIKORITA at 16)
    val MEGANIUM = add(154, "Meganium", Type.GRASS, from = BAYLEEF at 32)
    val CYNDAQUIL = add(155, "Cyndaquil", Type.FIRE)
    val QUILAVA = add(156, "Quilava", Type.FIRE, from = CYNDAQUIL at 14)
    val TYPHLOSION = add(157, "Typhlosion", Type.FIRE, from = QUILAVA at 36)
    val TOTODILE = add(158, "Totodile", Type.WATER)
    val CROCONAW = add(159, "Croconaw", Type.WATER, from = TOTODILE at 18)
    val FERALIGATR = add(160, "Feraligatr", Type.WATER, from = CROCONAW at 30)
    val SENTRET = add(161, "Sentret", Type.NORMAL)
    val FURRET = add(162, "Furret", Type.NORMAL, from = SENTRET at 15)
    val HOOTHOOT = add(163, "Hoothoot", Type.NORMAL, Type.FLYING)
    val NOCTOWL = add(164, "Noctowl", Type.NORMAL, Type.FLYING, from = HOOTHOOT at 20)
    val LEDYBA = add(165, "Ledyba", Type.BUG, Type.FLYING)
    val LEDIAN = add(166, "Ledian", Type.BUG, Type.FLYING, from = LEDYBA at 18)
    val SPINARAK = add(167, "Spinarak", Type.BUG, Type.POISON)
    val ARIADOS = add(168, "Ariados", Type.BUG, Type.POISON, from = SPINARAK at 22)
    val CROBAT = add(169, "Crobat", Type.POISON, Type.FLYING, from = GOLBAT.byFriendship)
    val CHINCHOU = add(170, "Chinchou", Type.WATER, Type.ELECTRIC)
    val LANTURN = add(171, "Lanturn", Type.WATER, Type.ELECTRIC, from = CHINCHOU at 27)
    val PICHU = add(172, "Pichu", Type.ELECTRIC)
    val CLEFFA = add(173, "Cleffa", Type.FAIRY)
    val IGGLYBUFF = add(174, "Igglybuff", Type.NORMAL, Type.FAIRY)
    val TOGEPI = add(175, "Togepi", Type.FAIRY)
    val TOGETIC = add(176, "Togetic", Type.FAIRY, Type.FLYING, from = TOGEPI.byFriendship)
    val NATU = add(177, "Natu", Type.PSYCHIC, Type.FLYING)
    val XATU = add(178, "Xatu", Type.PSYCHIC, Type.FLYING, from = NATU at 25)
    val MAREEP = add(179, "Mareep", Type.ELECTRIC)
    val FLAAFFY = add(180, "Flaaffy", Type.ELECTRIC, from = MAREEP at 15)
    val AMPHAROS = add(181, "Ampharos", Type.ELECTRIC, from = FLAAFFY at 30)
    val BELLOSSOM = add(182, "Bellossom", Type.GRASS, from = GLOOM with Item.SUN_STONE)
    val MARILL = add(183, "Marill", Type.WATER, Type.FAIRY)
    val AZUMARILL = add(184, "Azumarill", Type.WATER, Type.FAIRY, from = MARILL at 18)
    val SUDOWOODO = add(185, "Sudowoodo", Type.ROCK)
    val POLITOED = add(186, "Politoed", Type.WATER, from = POLIWHIRL.byTrade)
    val HOPPIP = add(187, "Hoppip", Type.GRASS, Type.FLYING)
    val SKIPLOOM = add(188, "Skiploom", Type.GRASS, Type.FLYING, from = HOPPIP at 18)
    val JUMPLUFF = add(189, "Jumpluff", Type.GRASS, Type.FLYING, from = SKIPLOOM at 27)
    val AIPOM = add(190, "Aipom", Type.NORMAL)
    val SUNKERN = add(191, "Sunkern", Type.GRASS)
    val SUNFLORA = add(192, "Sunflora", Type.GRASS, from = SUNKERN with Item.SUN_STONE)
    val YANMA = add(193, "Yanma", Type.BUG, Type.FLYING)
    val WOOPER = add(194, "Wooper", Type.WATER, Type.GROUND)
    val QUAGSIRE = add(195, "Quagsire", Type.WATER, Type.GROUND, from = WOOPER at 20)
    val ESPEON = add(196, "Espeon", Type.PSYCHIC, from = EEVEE.byFriendshipByDay)
    val UMBREON = add(197, "Umbreon", Type.DARK, from = EEVEE.byFriendshipAtNight)
    val MURKROW = add(198, "Murkrow", Type.DARK, Type.FLYING)
    val SLOWKING = add(199, "Slowking", Type.WATER, Type.PSYCHIC, from = SLOWPOKE.byTrade)
    val MISDREAVUS = add(200, "Misdreavus", Type.GHOST)
    val UNOWN = add(201, "Unown", Type.PSYCHIC)
    val WOBBUFFET = add(202, "Wobbuffet", Type.PSYCHIC)
    val GIRAFARIG = add(203, "Girafarig", Type.NORMAL, Type.PSYCHIC)
    val PINECO = add(204, "Pineco", Type.BUG)
    val FORRETRESS = add(205, "Forretress", Type.BUG, Type.STEEL, from = PINECO at 31)
    val DUNSPARCE = add(206, "Dunsparce", Type.NORMAL)
    val GLIGAR = add(207, "Gligar", Type.GROUND, Type.FLYING)
    val STEELIX = add(208, "Steelix", Type.STEEL, Type.GROUND, from = ONIX.byTrade)
    val SNUBBULL = add(209, "Snubbull", Type.FAIRY)
    val GRANBULL = add(210, "Granbull", Type.FAIRY, from = SNUBBULL at 23)
    val QWILFISH = add(211, "Qwilfish", Type.WATER, Type.POISON)
    val SCIZOR = add(212, "Scizor", Type.BUG, Type.STEEL, from = SCYTHER.byTrade)
    val SHUCKLE = add(213, "Shuckle", Type.BUG, Type.ROCK)
    val HERACROSS = add(214, "Heracross", Type.BUG, Type.FIGHTING)
    val SNEASEL = add(215, "Sneasel", Type.DARK, Type.ICE)
    val TEDDIURSA = add(216, "Teddiursa", Type.NORMAL)
    val URSARING = add(217, "Ursaring", Type.NORMAL, from = TEDDIURSA at 30)
    val SLUGMA = add(218, "Slugma", Type.FIRE)
    val MAGCARGO = add(219, "Magcargo", Type.FIRE, Type.ROCK, from = SLUGMA at 38)
    val SWINUB = add(220, "Swinub", Type.ICE, Type.GROUND)
    val PILOSWINE = add(221, "Piloswine", Type.ICE, Type.GROUND, from = SWINUB at 33)
    val CORSOLA = add(222, "Corsola", Type.WATER, Type.ROCK)
    val REMORAID = add(223, "Remoraid", Type.WATER)
    val OCTILLERY = add(224, "Octillery", Type.WATER, from = REMORAID at 25)
    val DELIBIRD = add(225, "Delibird", Type.ICE, Type.FLYING)
    val MANTINE = add(226, "Mantine", Type.WATER, Type.FLYING)
    val SKARMORY = add(227, "Skarmory", Type.STEEL, Type.FLYING)
    val HOUNDOUR = add(228, "Houndour", Type.DARK, Type.FIRE)
    val HOUNDOOM = add(229, "Houndoom", Type.DARK, Type.FIRE, from = HOUNDOUR at 24)
    val KINGDRA = add(230, "Kingdra", Type.WATER, Type.DRAGON, from = SEADRA.byTrade)
    val PHANPY = add(231, "Phanpy", Type.GROUND)
    val DONPHAN = add(232, "Donphan", Type.GROUND, from = PHANPY at 25)
    val PORYGON2 = add(233, "Porygon2", Type.NORMAL, from = PORYGON.byTrade)
    val STANTLER = add(234, "Stantler", Type.NORMAL)
    val SMEARGLE = add(235, "Smeargle", Type.NORMAL)
    val TYROGUE = add(236, "Tyrogue", Type.FIGHTING)
    val HITMONTOP = add(237, "Hitmontop", Type.FIGHTING, from = TYROGUE at 20)
    val SMOOCHUM = add(238, "Smoochum", Type.ICE, Type.PSYCHIC)
    val ELEKID = add(239, "Elekid", Type.ELECTRIC)
    val MAGBY = add(240, "Magby", Type.FIRE)
    val MILTANK = add(241, "Miltank", Type.NORMAL)
    val BLISSEY = add(242, "Blissey", Type.NORMAL, from = CHANSEY.byFriendship)
    val RAIKOU = add(243, "Raikou", Type.ELECTRIC)
    val ENTEI = add(244, "Entei", Type.FIRE)
    val SUICUNE = add(245, "Suicune", Type.WATER)
    val LARVITAR = add(246, "Larvitar", Type.ROCK, Type.GROUND)
    val PUPITAR = add(247, "Pupitar", Type.ROCK, Type.GROUND, from = LARVITAR at 30)
    val TYRANITAR = add(248, "Tyranitar", Type.ROCK, Type.DARK, from = PUPITAR at 55)
    val LUGIA = add(249, "Lugia", Type.PSYCHIC, Type.FLYING)
    val HO_OH = add(250, "Ho-Oh", Type.FIRE, Type.FLYING)
    val CELEBI = add(251, "Celebi", Type.PSYCHIC, Type.GRASS)
    val TREECKO = add(252, "Treecko", Type.GRASS)
    val GROVYLE = add(253, "Grovyle", Type.GRASS, from = TREECKO at 16)
    val SCEPTILE = add(254, "Sceptile", Type.GRASS, from = GROVYLE at 36)
    val TORCHIC = add(255, "Torchic", Type.FIRE)
    val COMBUSKEN = add(256, "Combusken", Type.FIRE, Type.FIGHTING, from = TORCHIC at 16)
    val BLAZIKEN = add(257, "Blaziken", Type.FIRE, Type.FIGHTING, from = COMBUSKEN at 36)
    val MUDKIP = add(258, "Mudkip", Type.WATER)
    val MARSHTOMP = add(259, "Marshtomp", Type.WATER, Type.GROUND, from = MUDKIP at 16)
    val SWAMPERT = add(260, "Swampert", Type.WATER, Type.GROUND, from = MARSHTOMP at 36)
    val POOCHYENA = add(261, "Poochyena", Type.DARK)
    val MIGHTYENA = add(262, "Mightyena", Type.DARK, from = POOCHYENA at 18)
    val ZIGZAGOON = add(263, "Zigzagoon", Type.NORMAL)
    val LINOONE = add(264, "Linoone", Type.NORMAL, from = ZIGZAGOON at 20)
    val WURMPLE = add(265, "Wurmple", Type.BUG)
    val SILCOON = add(266, "Silcoon", Type.BUG, from = WURMPLE at 7)
    val BEAUTIFLY = add(267, "Beautifly", Type.BUG, Type.FLYING, from = SILCOON at 10)
    val CASCOON = add(268, "Cascoon", Type.BUG, from = WURMPLE at 7)
    val DUSTOX = add(269, "Dustox", Type.BUG, Type.POISON, from = CASCOON at 10)
    val LOTAD = add(270, "Lotad", Type.WATER, Type.GRASS)
    val LOMBRE = add(271, "Lombre", Type.WATER, Type.GRASS, from = LOTAD at 14)
    val LUDICOLO = add(272, "Ludicolo", Type.WATER, Type.GRASS, from = LOMBRE with Item.WATER_STONE)
    val SEEDOT = add(273, "Seedot", Type.GRASS)
    val NUZLEAF = add(274, "Nuzleaf", Type.GRASS, Type.DARK, from = SEEDOT at 14)
    val SHIFTRY = add(275, "Shiftry", Type.GRASS, Type.DARK, from = NUZLEAF with Item.LEAF_STONE)
    val TAILLOW = add(276, "Taillow", Type.NORMAL, Type.FLYING)
    val SWELLOW = add(277, "Swellow", Type.NORMAL, Type.FLYING, from = TAILLOW at 22)
    val WINGULL = add(278, "Wingull", Type.WATER, Type.FLYING)
    val PELIPPER = add(279, "Pelipper", Type.WATER, Type.FLYING, from = WINGULL at 25)
    val RALTS = add(280, "Ralts", Type.PSYCHIC, Type.FAIRY)
    val KIRLIA = add(281, "Kirlia", Type.PSYCHIC, Type.FAIRY, from = RALTS at 20)
    val GARDEVOIR = add(282, "Gardevoir", Type.PSYCHIC, Type.FAIRY, from = KIRLIA at 30)
    val SURSKIT = add(283, "Surskit", Type.BUG, Type.WATER)
    val MASQUERAIN = add(284, "Masquerain", Type.BUG, Type.FLYING, from = SURSKIT at 22)
    val SHROOMISH = add(285, "Shroomish", Type.GRASS)
    val BRELOOM = add(286, "Breloom", Type.GRASS, Type.FIGHTING, from = SHROOMISH at 23)
    val SLAKOTH = add(287, "Slakoth", Type.NORMAL)
    val VIGOROTH = add(288, "Vigoroth", Type.NORMAL, from = SLAKOTH at 18)
    val SLAKING = add(289, "Slaking", Type.NORMAL, from = VIGOROTH at 36)
    val NINCADA = add(290, "Nincada", Type.BUG, Type.GROUND)
    val NINJASK = add(291, "Ninjask", Type.BUG, Type.FLYING, from = NINCADA at 20)
    val SHEDINJA = add(292, "Shedinja", Type.BUG, Type.GHOST)
    val WHISMUR = add(293, "Whismur", Type.NORMAL)
    val LOUDRED = add(294, "Loudred", Type.NORMAL, from = WHISMUR at 20)
    val EXPLOUD = add(295, "Exploud", Type.NORMAL, from = LOUDRED at 40)
    val MAKUHITA = add(296, "Makuhita", Type.FIGHTING)
    val HARIYAMA = add(297, "Hariyama", Type.FIGHTING, from = MAKUHITA at 24)
    val AZURILL = add(298, "Azurill", Type.NORMAL, Type.FAIRY)
    val NOSEPASS = add(299, "Nosepass", Type.ROCK)
    val SKITTY = add(300, "Skitty", Type.NORMAL)
    val DELCATTY = add(301, "Delcatty", Type.NORMAL, from = SKITTY with Item.MOON_STONE)
    val SABLEYE = add(302, "Sableye", Type.DARK, Type.GHOST)
    val MAWILE = add(303, "Mawile", Type.STEEL, Type.FAIRY)
    val ARON = add(304, "Aron", Type.STEEL, Type.ROCK)
    val LAIRON = add(305, "Lairon", Type.STEEL, Type.ROCK, from = ARON at 32)
    val AGGRON = add(306, "Aggron", Type.STEEL, Type.ROCK, from = LAIRON at 42)
    val MEDITITE = add(307, "Meditite", Type.FIGHTING, Type.PSYCHIC)
    val MEDICHAM = add(308, "Medicham", Type.FIGHTING, Type.PSYCHIC, from = MEDITITE at 37)
    val ELECTRIKE = add(309, "Electrike", Type.ELECTRIC)
    val MANECTRIC = add(310, "Manectric", Type.ELECTRIC, from = ELECTRIKE at 26)
    val PLUSLE = add(311, "Plusle", Type.ELECTRIC)
    val MINUN = add(312, "Minun", Type.ELECTRIC)
    val VOLBEAT = add(313, "Volbeat", Type.BUG)
    val ILLUMISE = add(314, "Illumise", Type.BUG)
    val ROSELIA = add(315, "Roselia", Type.GRASS, Type.POISON)
    val GULPIN = add(316, "Gulpin", Type.POISON)
    val SWALOT = add(317, "Swalot", Type.POISON, from = GULPIN at 26)
    val CARVANHA = add(318, "Carvanha", Type.WATER, Type.DARK)
    val SHARPEDO = add(319, "Sharpedo", Type.WATER, Type.DARK, from = CARVANHA at 30)
    val WAILMER = add(320, "Wailmer", Type.WATER)
    val WAILORD = add(321, "Wailord", Type.WATER, from = WAILMER at 40)
    val NUMEL = add(322, "Numel", Type.FIRE, Type.GROUND)
    val CAMERUPT = add(323, "Camerupt", Type.FIRE, Type.GROUND, from = NUMEL at 33)
    val TORKOAL = add(324, "Torkoal", Type.FIRE)
    val SPOINK = add(325, "Spoink", Type.PSYCHIC)
    val GRUMPIG = add(326, "Grumpig", Type.PSYCHIC, from = SPOINK at 32)
    val SPINDA = add(327, "Spinda", Type.NORMAL)
    val TRAPINCH = add(328, "Trapinch", Type.GROUND)
    val VIBRAVA = add(329, "Vibrava", Type.GROUND, Type.DRAGON, from = TRAPINCH at 35)
    val FLYGON = add(330, "Flygon", Type.GROUND, Type.DRAGON, from = VIBRAVA at 45)
    val CACNEA = add(331, "Cacnea", Type.GRASS)
    val CACTURNE = add(332, "Cacturne", Type.GRASS, Type.DARK, from = CACNEA at 32)
    val SWABLU = add(333, "Swablu", Type.NORMAL, Type.FLYING)
    val ALTARIA = add(334, "Altaria", Type.DRAGON, Type.FLYING, from = SWABLU at 35)
    val ZANGOOSE = add(335, "Zangoose", Type.NORMAL)
    val SEVIPER = add(336, "Seviper", Type.POISON)
    val LUNATONE = add(337, "Lunatone", Type.ROCK, Type.PSYCHIC)
    val SOLROCK = add(338, "Solrock", Type.ROCK, Type.PSYCHIC)
    val BARBOACH = add(339, "Barboach", Type.WATER, Type.GROUND)
    val WHISCASH = add(340, "Whiscash", Type.WATER, Type.GROUND, from = BARBOACH at 30)
    val CORPHISH = add(341, "Corphish", Type.WATER)
    val CRAWDAUNT = add(342, "Crawdaunt", Type.WATER, Type.DARK, from = CORPHISH at 30)
    val BALTOY = add(343, "Baltoy", Type.GROUND, Type.PSYCHIC)
    val CLAYDOL = add(344, "Claydol", Type.GROUND, Type.PSYCHIC, from = BALTOY at 36)
    val LILEEP = add(345, "Lileep", Type.ROCK, Type.GRASS)
    val CRADILY = add(346, "Cradily", Type.ROCK, Type.GRASS, from = LILEEP at 40)
    val ANORITH = add(347, "Anorith", Type.ROCK, Type.BUG)
    val ARMALDO = add(348, "Armaldo", Type.ROCK, Type.BUG, from = ANORITH at 40)
    val FEEBAS = add(349, "Feebas", Type.WATER)
    val MILOTIC = add(350, "Milotic", Type.WATER, from = FEEBAS with Item.PRISM_SCALE)
    val CASTFORM = add(351, "Castform", Type.NORMAL)
    val KECLEON = add(352, "Kecleon", Type.NORMAL)
    val SHUPPET = add(353, "Shuppet", Type.GHOST)
    val BANETTE = add(354, "Banette", Type.GHOST, from = SHUPPET at 37)
    val DUSKULL = add(355, "Duskull", Type.GHOST)
    val DUSCLOPS = add(356, "Dusclops", Type.GHOST, from = DUSKULL at 37)
    val TROPIUS = add(357, "Tropius", Type.GRASS, Type.FLYING)
    val CHIMECHO = add(358, "Chimecho", Type.PSYCHIC)
    val ABSOL = add(359, "Absol", Type.DARK)
    val WYNAUT = add(360, "Wynaut", Type.PSYCHIC)
    val SNORUNT = add(361, "Snorunt", Type.ICE)
    val GLALIE = add(362, "Glalie", Type.ICE, from = SNORUNT at 42)
    val SPHEAL = add(363, "Spheal", Type.ICE, Type.WATER)
    val SEALEO = add(364, "Sealeo", Type.ICE, Type.WATER, from = SPHEAL at 32)
    val WALREIN = add(365, "Walrein", Type.ICE, Type.WATER, from = SEALEO at 44)
    val CLAMPERL = add(366, "Clamperl", Type.WATER)
    val HUNTAIL = add(367, "Huntail", Type.WATER, from = CLAMPERL.byTrade)
    val GOREBYSS = add(368, "Gorebyss", Type.WATER, from = CLAMPERL.byTrade)
    val RELICANTH = add(369, "Relicanth", Type.WATER, Type.ROCK)
    val LUVDISC = add(370, "Luvdisc", Type.WATER)
    val BAGON = add(371, "Bagon", Type.DRAGON)
    val SHELGON = add(372, "Shelgon", Type.DRAGON, from = BAGON at 30)
    val SALAMENCE = add(373, "Salamence", Type.DRAGON, Type.FLYING, from = SHELGON at 50)
    val BELDUM = add(374, "Beldum", Type.STEEL, Type.PSYCHIC)
    val METANG = add(375, "Metang", Type.STEEL, Type.PSYCHIC, from = BELDUM at 20)
    val METAGROSS = add(376, "Metagross", Type.STEEL, Type.PSYCHIC, from = METANG at 45)
    val REGIROCK = add(377, "Regirock", Type.ROCK)
    val REGICE = add(378, "Regice", Type.ICE)
    val REGISTEEL = add(379, "Registeel", Type.STEEL)
    val LATIAS = add(380, "Latias", Type.DRAGON, Type.PSYCHIC)
    val LATIOS = add(381, "Latios", Type.DRAGON, Type.PSYCHIC)
    val KYOGRE = add(382, "Kyogre", Type.WATER)
    val GROUDON = add(383, "Groudon", Type.GROUND)
    val RAYQUAZA = add(384, "Rayquaza", Type.DRAGON, Type.FLYING)
    val JIRACHI = add(385, "Jirachi", Type.STEEL, Type.PSYCHIC)
    val DEOXYS = add(386, "Deoxys", Type.PSYCHIC)
    val TURTWIG = add(387, "Turtwig", Type.GRASS)
    val GROTLE = add(388, "Grotle", Type.GRASS, from = TURTWIG at 18)
    val TORTERRA = add(389, "Torterra", Type.GRASS, Type.GROUND, from = GROTLE at 32)
    val CHIMCHAR = add(390, "Chimchar", Type.FIRE)
    val MONFERNO = add(391, "Monferno", Type.FIRE, Type.FIGHTING, from = CHIMCHAR at 14)
    val INFERNAPE = add(392, "Infernape", Type.FIRE, Type.FIGHTING, from = MONFERNO at 36)
    val PIPLUP = add(393, "Piplup", Type.WATER)
    val PRINPLUP = add(394, "Prinplup", Type.WATER, from = PIPLUP at 16)
    val EMPOLEON = add(395, "Empoleon", Type.WATER, Type.STEEL, from = PRINPLUP at 36)
    val STARLY = add(396, "Starly", Type.NORMAL, Type.FLYING)
    val STARAVIA = add(397, "Staravia", Type.NORMAL, Type.FLYING, from = STARLY at 14)
    val STARAPTOR = add(398, "Staraptor", Type.NORMAL, Type.FLYING, from = STARAVIA at 34)
    val BIDOOF = add(399, "Bidoof", Type.NORMAL)
    val BIBAREL = add(400, "Bibarel", Type.NORMAL, Type.WATER, from = BIDOOF at 15)
    val KRICKETOT = add(401, "Kricketot", Type.BUG)
    val KRICKETUNE = add(402, "Kricketune", Type.BUG, from = KRICKETOT at 10)
    val SHINX = add(403, "Shinx", Type.ELECTRIC)
    val LUXIO = add(404, "Luxio", Type.ELECTRIC, from = SHINX at 15)
    val LUXRAY = add(405, "Luxray", Type.ELECTRIC, from = LUXIO at 30)
    val BUDEW = add(406, "Budew", Type.GRASS, Type.POISON)
    val ROSERADE = add(407, "Roserade", Type.GRASS, Type.POISON, from = ROSELIA with Item.SHINY_STONE)
    val CRANIDOS = add(408, "Cranidos", Type.ROCK)
    val RAMPARDOS = add(409, "Rampardos", Type.ROCK, from = CRANIDOS at 30)
    val SHIELDON = add(410, "Shieldon", Type.ROCK, Type.STEEL)
    val BASTIODON = add(411, "Bastiodon", Type.ROCK, Type.STEEL, from = SHIELDON at 30)
    val BURMY = add(412, "Burmy", Type.BUG)
    val WORMADAM = add(413, "Wormadam", Type.BUG, Type.GRASS, from = BURMY at 20)
    val MOTHIM = add(414, "Mothim", Type.BUG, Type.FLYING, from = BURMY at 20)
    val COMBEE = add(415, "Combee", Type.BUG, Type.FLYING)
    val VESPIQUEN = add(416, "Vespiquen", Type.BUG, Type.FLYING, from = COMBEE at 21)
    val PACHIRISU = add(417, "Pachirisu", Type.ELECTRIC)
    val BUIZEL = add(418, "Buizel", Type.WATER)
    val FLOATZEL = add(419, "Floatzel", Type.WATER, from = BUIZEL at 26)
    val CHERUBI = add(420, "Cherubi", Type.GRASS)
    val CHERRIM = add(421, "Cherrim", Type.GRASS, from = CHERUBI at 25)
    val SHELLOS = add(422, "Shellos", Type.WATER)
    val GASTRODON = add(423, "Gastrodon", Type.WATER, Type.GROUND, from = SHELLOS at 30)
    val AMBIPOM = add(424, "Ambipom", Type.NORMAL, from = AIPOM at 32)
    val DRIFLOON = add(425, "Drifloon", Type.GHOST, Type.FLYING)
    val DRIFBLIM = add(426, "Drifblim", Type.GHOST, Type.FLYING, from = DRIFLOON at 28)
    val BUNEARY = add(427, "Buneary", Type.NORMAL)
    val LOPUNNY = add(428, "Lopunny", Type.NORMAL, from = BUNEARY.byFriendship)
    val MISMAGIUS = add(429, "Mismagius", Type.GHOST, from = MISDREAVUS with Item.DUSK_STONE)
    val HONCHKROW = add(430, "Honchkrow", Type.DARK, Type.FLYING, from = MURKROW with Item.DUSK_STONE)
    val GLAMEOW = add(431, "Glameow", Type.NORMAL)
    val PURUGLY = add(432, "Purugly", Type.NORMAL, from = GLAMEOW at 38)
    val CHINGLING = add(433, "Chingling", Type.PSYCHIC)
    val STUNKY = add(434, "Stunky", Type.POISON, Type.DARK)
    val SKUNTANK = add(435, "Skuntank", Type.POISON, Type.DARK, from = STUNKY at 34)
    val BRONZOR = add(436, "Bronzor", Type.STEEL, Type.PSYCHIC)
    val BRONZONG = add(437, "Bronzong", Type.STEEL, Type.PSYCHIC, from = BRONZOR at 33)
    val BONSLY = add(438, "Bonsly", Type.ROCK)
    val MIME_JR = add(439, "Mime Jr.", Type.PSYCHIC, Type.FAIRY)
    val HAPPINY = add(440, "Happiny", Type.NORMAL)
    val CHATOT = add(441, "Chatot", Type.NORMAL, Type.FLYING)
    val SPIRITOMB = add(442, "Spiritomb", Type.GHOST, Type.DARK)
    val GIBLE = add(443, "Gible", Type.DRAGON, Type.GROUND)
    val GABITE = add(444, "Gabite", Type.DRAGON, Type.GROUND, from = GIBLE at 24)
    val GARCHOMP = add(445, "Garchomp", Type.DRAGON, Type.GROUND, from = GABITE at 48)
    val MUNCHLAX = add(446, "Munchlax", Type.NORMAL)
    val RIOLU = add(447, "Riolu", Type.FIGHTING)
    val LUCARIO = add(448, "Lucario", Type.FIGHTING, Type.STEEL, from = RIOLU.byFriendshipByDay)
    val HIPPOPOTAS = add(449, "Hippopotas", Type.GROUND)
    val HIPPOWDON = add(450, "Hippowdon", Type.GROUND, from = HIPPOPOTAS at 34)
    val SKORUPI = add(451, "Skorupi", Type.POISON, Type.BUG)
    val DRAPION = add(452, "Drapion", Type.POISON, Type.DARK, from = SKORUPI at 40)
    val CROAGUNK = add(453, "Croagunk", Type.POISON, Type.FIGHTING)
    val TOXICROAK = add(454, "Toxicroak", Type.POISON, Type.FIGHTING, from = CROAGUNK at 37)
    val CARNIVINE = add(455, "Carnivine", Type.GRASS)
    val FINNEON = add(456, "Finneon", Type.WATER)
    val LUMINEON = add(457, "Lumineon", Type.WATER, from = FINNEON at 31)
    val MANTYKE = add(458, "Mantyke", Type.WATER, Type.FLYING)
    val SNOVER = add(459, "Snover", Type.GRASS, Type.ICE)
    val ABOMASNOW = add(460, "Abomasnow", Type.GRASS, Type.ICE, from = SNOVER at 40)
    val WEAVILE = add(461, "Weavile", Type.DARK, Type.ICE, from = SNEASEL with Item.DUSK_STONE)
    val MAGNEZONE = add(462, "Magnezone", Type.ELECTRIC, Type.STEEL, from = MAGNETON with Item.THUNDER_STONE)
    val LICKILICKY = add(463, "Lickilicky", Type.NORMAL, from = LICKITUNG at 33)
    val RHYPERIOR = add(464, "Rhyperior", Type.GROUND, Type.ROCK, from = RHYDON.byTrade)
    val TANGROWTH = add(465, "Tangrowth", Type.GRASS, from = TANGELA at 33)
    val ELECTIVIRE = add(466, "Electivire", Type.ELECTRIC, from = ELECTABUZZ.byTrade)
    val MAGMORTAR = add(467, "Magmortar", Type.FIRE, from = MAGMAR.byTrade)
    val TOGEKISS = add(468, "Togekiss", Type.FAIRY, Type.FLYING, from = TOGETIC with Item.SHINY_STONE)
    val YANMEGA = add(469, "Yanmega", Type.BUG, Type.FLYING, from = YANMA at 33)
    val LEAFEON = add(470, "Leafeon", Type.GRASS, from = EEVEE with Item.LEAF_STONE)
    val GLACEON = add(471, "Glaceon", Type.ICE, from = EEVEE with Item.ICE_STONE)
    val GLISCOR = add(472, "Gliscor", Type.GROUND, Type.FLYING, from = GLIGAR with Item.DUSK_STONE)
    val MAMOSWINE = add(473, "Mamoswine", Type.ICE, Type.GROUND, from = PILOSWINE at 34)
    val PORYGON_Z = add(474, "Porygon-Z", Type.NORMAL, from = PORYGON2.byTrade)
    val GALLADE = add(475, "Gallade", Type.PSYCHIC, Type.FIGHTING, from = KIRLIA with Item.DAWN_STONE)
    val PROBOPASS = add(476, "Probopass", Type.ROCK, Type.STEEL, from = NOSEPASS with Item.THUNDER_STONE)
    val DUSKNOIR = add(477, "Dusknoir", Type.GHOST, from = DUSCLOPS.byTrade)
    val FROSLASS = add(478, "Froslass", Type.ICE, Type.GHOST, from = SNORUNT with Item.DAWN_STONE)
    val ROTOM = add(479, "Rotom", Type.ELECTRIC, Type.GHOST)
    val UXIE = add(480, "Uxie", Type.PSYCHIC)
    val MESPRIT = add(481, "Mesprit", Type.PSYCHIC)
    val AZELF = add(482, "Azelf", Type.PSYCHIC)
    val DIALGA = add(483, "Dialga", Type.STEEL, Type.DRAGON)
    val PALKIA = add(484, "Palkia", Type.WATER, Type.DRAGON)
    val HEATRAN = add(485, "Heatran", Type.FIRE, Type.STEEL)
    val REGIGIGAS = add(486, "Regigigas", Type.NORMAL)
    val GIRATINA = add(487, "Giratina", Type.GHOST, Type.DRAGON)
    val CRESSELIA = add(488, "Cresselia", Type.PSYCHIC)
    val PHIONE = add(489, "Phione", Type.WATER)
    val MANAPHY = add(490, "Manaphy", Type.WATER)
    val DARKRAI = add(491, "Darkrai", Type.DARK)
    val SHAYMIN = add(492, "Shaymin", Type.GRASS)
    val ARCEUS = add(493, "Arceus", Type.NORMAL)
    val VICTINI = add(494, "Victini", Type.PSYCHIC, Type.FIRE)
    val SNIVY = add(495, "Snivy", Type.GRASS)
    val SERVINE = add(496, "Servine", Type.GRASS, from = SNIVY at 17)
    val SERPERIOR = add(497, "Serperior", Type.GRASS, from = SERVINE at 36)
    val TEPIG = add(498, "Tepig", Type.FIRE)
    val PIGNITE = add(499, "Pignite", Type.FIRE, Type.FIGHTING, from = TEPIG at 17)
    val EMBOAR = add(500, "Emboar", Type.FIRE, Type.FIGHTING, from = PIGNITE at 36)
    val OSHAWOTT = add(501, "Oshawott", Type.WATER)
    val DEWOTT = add(502, "Dewott", Type.WATER, from = OSHAWOTT at 17)
    val SAMUROTT = add(503, "Samurott", Type.WATER, from = DEWOTT at 36)
    val PATRAT = add(504, "Patrat", Type.NORMAL)
    val WATCHOG = add(505, "Watchog", Type.NORMAL, from = PATRAT at 20)
    val LILLIPUP = add(506, "Lillipup", Type.NORMAL)
    val HERDIER = add(507, "Herdier", Type.NORMAL, from = LILLIPUP at 16)
    val STOUTLAND = add(508, "Stoutland", Type.NORMAL, from = HERDIER at 32)
    val PURRLOIN = add(509, "Purrloin", Type.DARK)
    val LIEPARD = add(510, "Liepard", Type.DARK, from = PURRLOIN at 20)
    val PANSAGE = add(511, "Pansage", Type.GRASS)
    val SIMISAGE = add(512, "Simisage", Type.GRASS, from = PANSAGE with Item.LEAF_STONE)
    val PANSEAR = add(513, "Pansear", Type.FIRE)
    val SIMISEAR = add(514, "Simisear", Type.FIRE, from = PANSEAR with Item.FIRE_STONE)
    val PANPOUR = add(515, "Panpour", Type.WATER)
    val SIMIPOUR = add(516, "Simipour", Type.WATER, from = PANPOUR with Item.WATER_STONE)
    val MUNNA = add(517, "Munna", Type.PSYCHIC)
    val MUSHARNA = add(518, "Musharna", Type.PSYCHIC, from = MUNNA with Item.MOON_STONE)
    val PIDOVE = add(519, "Pidove", Type.NORMAL, Type.FLYING)
    val TRANQUILL = add(520, "Tranquill", Type.NORMAL, Type.FLYING, from = PIDOVE at 21)
    val UNFEZANT = add(521, "Unfezant", Type.NORMAL, Type.FLYING, from = TRANQUILL at 32)
    val BLITZLE = add(522, "Blitzle", Type.ELECTRIC)
    val ZEBSTRIKA = add(523, "Zebstrika", Type.ELECTRIC, from = BLITZLE at 27)
    val ROGGENROLA = add(524, "Roggenrola", Type.ROCK)
    val BOLDORE = add(525, "Boldore", Type.ROCK, from = ROGGENROLA at 25)
    val GIGALITH = add(526, "Gigalith", Type.ROCK, from = BOLDORE.byTrade)
    val WOOBAT = add(527, "Woobat", Type.PSYCHIC, Type.FLYING)
    val SWOOBAT = add(528, "Swoobat", Type.PSYCHIC, Type.FLYING, from = WOOBAT.byFriendship)
    val DRILBUR = add(529, "Drilbur", Type.GROUND)
    val EXCADRILL = add(530, "Excadrill", Type.GROUND, Type.STEEL, from = DRILBUR at 31)
    val AUDINO = add(531, "Audino", Type.NORMAL)
    val TIMBURR = add(532, "Timburr", Type.FIGHTING)
    val GURDURR = add(533, "Gurdurr", Type.FIGHTING, from = TIMBURR at 25)
    val CONKELDURR = add(534, "Conkeldurr", Type.FIGHTING, from = GURDURR.byTrade)
    val TYMPOLE = add(535, "Tympole", Type.WATER)
    val PALPITOAD = add(536, "Palpitoad", Type.WATER, Type.GROUND, from = TYMPOLE at 25)
    val SEISMITOAD = add(537, "Seismitoad", Type.WATER, Type.GROUND, from = PALPITOAD at 36)
    val THROH = add(538, "Throh", Type.FIGHTING)
    val SAWK = add(539, "Sawk", Type.FIGHTING)
    val SEWADDLE = add(540, "Sewaddle", Type.BUG, Type.GRASS)
    val SWADLOON = add(541, "Swadloon", Type.BUG, Type.GRASS, from = SEWADDLE at 20)
    val LEAVANNY = add(542, "Leavanny", Type.BUG, Type.GRASS, from = SWADLOON.byFriendship)
    val VENIPEDE = add(543, "Venipede", Type.BUG, Type.POISON)
    val WHIRLIPEDE = add(544, "Whirlipede", Type.BUG, Type.POISON, from = VENIPEDE at 22)
    val SCOLIPEDE = add(545, "Scolipede", Type.BUG, Type.POISON, from = WHIRLIPEDE at 30)
    val COTTONEE = add(546, "Cottonee", Type.GRASS, Type.FAIRY)
    val WHIMSICOTT = add(547, "Whimsicott", Type.GRASS, Type.FAIRY, from = COTTONEE with Item.SUN_STONE)
    val PETILIL = add(548, "Petilil", Type.GRASS)
    val LILLIGANT = add(549, "Lilligant", Type.GRASS, from = PETILIL with Item.SUN_STONE)
    val BASCULIN = add(550, "Basculin", Type.WATER)
    val SANDILE = add(551, "Sandile", Type.GROUND, Type.DARK)
    val KROKOROK = add(552, "Krokorok", Type.GROUND, Type.DARK, from = SANDILE at 29)
    val KROOKODILE = add(553, "Krookodile", Type.GROUND, Type.DARK, from = KROKOROK at 40)
    val DARUMAKA = add(554, "Darumaka", Type.FIRE)
    val DARMANITAN = add(555, "Darmanitan", Type.FIRE, from = DARUMAKA at 35)
    val MARACTUS = add(556, "Maractus", Type.GRASS)
    val DWEBBLE = add(557, "Dwebble", Type.BUG, Type.ROCK)
    val CRUSTLE = add(558, "Crustle", Type.BUG, Type.ROCK, from = DWEBBLE at 34)
    val SCRAGGY = add(559, "Scraggy", Type.DARK, Type.FIGHTING)
    val SCRAFTY = add(560, "Scrafty", Type.DARK, Type.FIGHTING, from = SCRAGGY at 39)
    val SIGILYPH = add(561, "Sigilyph", Type.PSYCHIC, Type.FLYING)
    val YAMASK = add(562, "Yamask", Type.GHOST)
    val COFAGRIGUS = add(563, "Cofagrigus", Type.GHOST, from = YAMASK at 34)
    val TIRTOUGA = add(564, "Tirtouga", Type.WATER, Type.ROCK)
    val CARRACOSTA = add(565, "Carracosta", Type.WATER, Type.ROCK, from = TIRTOUGA at 37)
    val ARCHEN = add(566, "Archen", Type.ROCK, Type.FLYING)
    val ARCHEOPS = add(567, "Archeops", Type.ROCK, Type.FLYING, from = ARCHEN at 37)
    val TRUBBISH = add(568, "Trubbish", Type.POISON)
    val GARBODOR = add(569, "Garbodor", Type.POISON, from = TRUBBISH at 36)
    val ZORUA = add(570, "Zorua", Type.DARK)
    val ZOROARK = add(571, "Zoroark", Type.DARK, from = ZORUA at 30)
    val MINCCINO = add(572, "Minccino", Type.NORMAL)
    val CINCCINO = add(573, "Cinccino", Type.NORMAL, from = MINCCINO with Item.SHINY_STONE)
    val GOTHITA = add(574, "Gothita", Type.PSYCHIC)
    val GOTHORITA = add(575, "Gothorita", Type.PSYCHIC, from = GOTHITA at 32)
    val GOTHITELLE = add(576, "Gothitelle", Type.PSYCHIC, from = GOTHORITA at 41)
    val SOLOSIS = add(577, "Solosis", Type.PSYCHIC)
    val DUOSION = add(578, "Duosion", Type.PSYCHIC, from = SOLOSIS at 32)
    val REUNICLUS = add(579, "Reuniclus", Type.PSYCHIC, from = DUOSION at 41)
    val DUCKLETT = add(580, "Ducklett", Type.WATER, Type.FLYING)
    val SWANNA = add(581, "Swanna", Type.WATER, Type.FLYING, from = DUCKLETT at 35)
    val VANILLITE = add(582, "Vanillite", Type.ICE)
    val VANILLISH = add(583, "Vanillish", Type.ICE, from = VANILLITE at 35)
    val VANILLUXE = add(584, "Vanilluxe", Type.ICE, from = VANILLISH at 47)
    val DEERLING = add(585, "Deerling", Type.NORMAL, Type.GRASS)
    val SAWSBUCK = add(586, "Sawsbuck", Type.NORMAL, Type.GRASS, from = DEERLING at 34)
    val EMOLGA = add(587, "Emolga", Type.ELECTRIC, Type.FLYING)
    val KARRABLAST = add(588, "Karrablast", Type.BUG)
    val ESCAVALIER = add(589, "Escavalier", Type.BUG, Type.STEEL, from = KARRABLAST.byTrade)
    val FOONGUS = add(590, "Foongus", Type.GRASS, Type.POISON)
    val AMOONGUSS = add(591, "Amoonguss", Type.GRASS, Type.POISON, from = FOONGUS at 39)
    val FRILLISH = add(592, "Frillish", Type.WATER, Type.GHOST)
    val JELLICENT = add(593, "Jellicent", Type.WATER, Type.GHOST, from = FRILLISH at 40)
    val ALOMOMOLA = add(594, "Alomomola", Type.WATER)
    val JOLTIK = add(595, "Joltik", Type.BUG, Type.ELECTRIC)
    val GALVANTULA = add(596, "Galvantula", Type.BUG, Type.ELECTRIC, from = JOLTIK at 36)
    val FERROSEED = add(597, "Ferroseed", Type.GRASS, Type.STEEL)
    val FERROTHORN = add(598, "Ferrothorn", Type.GRASS, Type.STEEL, from = FERROSEED at 40)
    val KLINK = add(599, "Klink", Type.STEEL)
    val KLANG = add(600, "Klang", Type.STEEL, from = KLINK at 38)
    val KLINKLANG = add(601, "Klinklang", Type.STEEL, from = KLANG at 49)
    val TYNAMO = add(602, "Tynamo", Type.ELECTRIC)
    val EELEKTRIK = add(603, "Eelektrik", Type.ELECTRIC, from = TYNAMO at 39)
    val EELEKTROSS = add(604, "Eelektross", Type.ELECTRIC, from = EELEKTRIK with Item.THUNDER_STONE)
    val ELGYEM = add(605, "Elgyem", Type.PSYCHIC)
    val BEHEEYEM = add(606, "Beheeyem", Type.PSYCHIC, from = ELGYEM at 42)
    val LITWICK = add(607, "Litwick", Type.GHOST, Type.FIRE)
    val LAMPENT = add(608, "Lampent", Type.GHOST, Type.FIRE, from = LITWICK at 41)
    val CHANDELURE = add(609, "Chandelure", Type.GHOST, Type.FIRE, from = LAMPENT with Item.DUSK_STONE)
    val AXEW = add(610, "Axew", Type.DRAGON)
    val FRAXURE = add(611, "Fraxure", Type.DRAGON, from = AXEW at 38)
    val HAXORUS = add(612, "Haxorus", Type.DRAGON, from = FRAXURE at 48)
    val CUBCHOO = add(613, "Cubchoo", Type.ICE)
    val BEARTIC = add(614, "Beartic", Type.ICE, from = CUBCHOO at 37)
    val CRYOGONAL = add(615, "Cryogonal", Type.ICE)
    val SHELMET = add(616, "Shelmet", Type.BUG)
    val ACCELGOR = add(617, "Accelgor", Type.BUG, from = SHELMET.byTrade)
    val STUNFISK = add(618, "Stunfisk", Type.GROUND, Type.ELECTRIC)
    val MIENFOO = add(619, "Mienfoo", Type.FIGHTING)
    val MIENSHAO = add(620, "Mienshao", Type.FIGHTING, from = MIENFOO at 50)
    val DRUDDIGON = add(621, "Druddigon", Type.DRAGON)
    val GOLETT = add(622, "Golett", Type.GROUND, Type.GHOST)
    val GOLURK = add(623, "Golurk", Type.GROUND, Type.GHOST, from = GOLETT at 43)
    val PAWNIARD = add(624, "Pawniard", Type.DARK, Type.STEEL)
    val BISHARP = add(625, "Bisharp", Type.DARK, Type.STEEL, from = PAWNIARD at 52)
    val BOUFFALANT = add(626, "Bouffalant", Type.NORMAL)
    val RUFFLET = add(627, "Rufflet", Type.NORMAL, Type.FLYING)
    val BRAVIARY = add(628, "Braviary", Type.NORMAL, Type.FLYING, from = RUFFLET at 54)
    val VULLABY = add(629, "Vullaby", Type.DARK, Type.FLYING)
    val MANDIBUZZ = add(630, "Mandibuzz", Type.DARK, Type.FLYING, from = VULLABY at 54)
    val HEATMOR = add(631, "Heatmor", Type.FIRE)
    val DURANT = add(632, "Durant", Type.BUG, Type.STEEL)
    val DEINO = add(633, "Deino", Type.DARK, Type.DRAGON)
    val ZWEILOUS = add(634, "Zweilous", Type.DARK, Type.DRAGON, from = DEINO at 50)
    val HYDREIGON = add(635, "Hydreigon", Type.DARK, Type.DRAGON, from = ZWEILOUS at 64)
    val LARVESTA = add(636, "Larvesta", Type.BUG, Type.FIRE)
    val VOLCARONA = add(637, "Volcarona", Type.BUG, Type.FIRE, from = LARVESTA at 59)
    val COBALION = add(638, "Cobalion", Type.STEEL, Type.FIGHTING)
    val TERRAKION = add(639, "Terrakion", Type.ROCK, Type.FIGHTING)
    val VIRIZION = add(640, "Virizion", Type.GRASS, Type.FIGHTING)
    val TORNADUS = add(641, "Tornadus", Type.FLYING)
    val THUNDURUS = add(642, "Thundurus", Type.ELECTRIC, Type.FLYING)
    val RESHIRAM = add(643, "Reshiram", Type.DRAGON, Type.FIRE)
    val ZEKROM = add(644, "Zekrom", Type.DRAGON, Type.ELECTRIC)
    val LANDORUS = add(645, "Landorus", Type.GROUND, Type.FLYING)
    val KYUREM = add(646, "Kyurem", Type.DRAGON, Type.ICE)
    val KELDEO = add(647, "Keldeo", Type.WATER, Type.FIGHTING)
    val MELOETTA = add(648, "Meloetta", Type.NORMAL, Type.PSYCHIC)
    val GENESECT = add(649, "Genesect", Type.BUG, Type.STEEL)

    init {
        evolve(MARILL, AZURILL.byFriendship)
        evolve(SUDOWOODO, BONSLY at 17)
        evolve(WOBBUFFET, WYNAUT at 15)
        evolve(MANTINE, MANTYKE at 25)
        evolve(ROSELIA, BUDEW.byFriendshipByDay)
        evolve(CHIMECHO, CHINGLING.byFriendshipAtNight)
        evolve(PIKACHU, PICHU.byFriendship)
        evolve(CLEFAIRY, CLEFFA.byFriendship)
        evolve(JIGGLYPUFF, IGGLYBUFF.byFriendship)
        evolve(CHANSEY, HAPPINY at 15)
        evolve(MR_MIME, MIME_JR at 18)
        evolve(JYNX, SMOOCHUM at 30)
        evolve(ELECTABUZZ, ELEKID at 30)
        evolve(MAGMAR, MAGBY at 30)
        evolve(SNORLAX, MUNCHLAX.byFriendship)
        // Hitmontop is linked where Tyrogue is defined; the other two came first
        evolve(HITMONLEE, TYROGUE at 20)
        evolve(HITMONCHAN, TYROGUE at 20)
    }

    const val POKEDEX_SIZE = 649

    operator fun get(id: Int): PokemonSpecies? = entries[id]
    val all: Map<Int, PokemonSpecies> get() = entries.toMap()
}
