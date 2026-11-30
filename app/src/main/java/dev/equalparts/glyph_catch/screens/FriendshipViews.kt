package dev.equalparts.glyph_catch.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.CaughtPokemon
import dev.equalparts.glyph_catch.data.DayTime
import dev.equalparts.glyph_catch.data.EvolutionRequirement
import dev.equalparts.glyph_catch.data.FriendshipRules
import dev.equalparts.glyph_catch.data.Pokemon
import dev.equalparts.glyph_catch.data.PokemonSpecies
import dev.equalparts.glyph_catch.data.displayName
import kotlinx.coroutines.delay

/** Five hearts, filled as friendship grows. */
@Composable
fun FriendshipHearts(friendship: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val filled = FriendshipRules.hearts(friendship)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(5) { index ->
            Icon(
                imageVector = if (index < filled) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = if (index < filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(size)
            )
        }
    }
}

/** The evolutions this Pokémon gets through friendship, with their time of day. */
fun friendshipEvolutions(pokemon: CaughtPokemon): List<Pair<PokemonSpecies, DayTime?>> =
    Pokemon[pokemon.speciesId]?.evolvesTo.orEmpty().mapNotNull { id ->
        val target = Pokemon[id] ?: return@mapNotNull null
        val requirement = target.evolutionRequirement as? EvolutionRequirement.Friendship ?: return@mapNotNull null
        target to requirement.time
    }

/** Day or night right now, kept up to date while on screen. */
@Composable
fun rememberDayTime(): DayTime {
    val dayTime by produceState(DayTime.now()) {
        while (true) {
            value = DayTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    return dayTime
}

/** The friendship evolutions, with the one that would happen right now in bold. */
@Composable
fun FriendshipEvolutionHint(pokemon: CaughtPokemon) {
    val evolutions = friendshipEvolutions(pokemon)
    if (evolutions.isEmpty()) return
    val now = rememberDayTime()
    val names = evolutions.map { (target, time) ->
        val name = when (time) {
            DayTime.DAY -> stringResource(R.string.friendship_by_day, target.displayName)
            DayTime.NIGHT -> stringResource(R.string.friendship_at_night, target.displayName)
            null -> target.displayName
        }
        name to (time == now && evolutions.size > 1)
    }
    val hint = stringResource(R.string.friendship_evolution_hint, "\u0000")
    Text(
        text = buildAnnotatedString {
            append(hint.substringBefore("\u0000"))
            names.forEachIndexed { index, (name, current) ->
                if (index > 0) append(" · ")
                if (current) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(name) } else append(name)
            }
            append(hint.substringAfter("\u0000"))
        },
        style = MaterialTheme.typography.bodyMedium
    )
}
