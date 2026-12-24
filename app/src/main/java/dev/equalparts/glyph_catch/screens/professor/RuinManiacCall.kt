package dev.equalparts.glyph_catch.screens.professor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.Incenses
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.Npc
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.gameplay.CatchRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A call to Howard, the Ruin Maniac: an Incense and five Gems of a type become that type's incense.
 */
@Composable
fun RuinManiacCall(db: PokemonDatabase, onClose: () -> Unit) {
    val context = LocalContext.current
    // Read once, so the call doesn't change under the player's finger after the trade
    val stock by produceState<Map<Item, Int>?>(null) {
        value = withContext(Dispatchers.IO) {
            db.inventoryDao().getAllItems()
                .mapNotNull { row -> Item.entries.getOrNull(row.itemId)?.let { it to row.quantity } }
                .toMap()
        }
    }
    val bag = stock ?: return
    var made by remember { mutableStateOf<Item?>(null) }
    val name = stringResource(Npc.RUIN_MANIAC.nameRes)

    made?.let { incense ->
        val pages = remember(incense) {
            listOf(
                DialoguePage(
                    context.getString(R.string.ruin_maniac_done, context.getString(incense.nameRes())),
                    gift = incense
                ),
                DialoguePage(context.getString(R.string.ruin_maniac_bye))
            )
        }
        CharacterDialog(sprite = Npc.RUIN_MANIAC.sprite, name = name, pages = pages, onFinish = onClose)
        return
    }

    val pages = remember {
        val types = Incenses.makeable(bag)
        if (types.isEmpty()) {
            listOf(DialoguePage(context.getString(R.string.ruin_maniac_nothing, Incenses.GEMS_PER_INCENSE)))
        } else {
            listOf(
                DialoguePage(
                    context.getString(R.string.ruin_maniac_which, Incenses.GEMS_PER_INCENSE),
                    choices = types.map { type ->
                        val incense = Incenses.INCENSE_OF.getValue(type)
                        // With the type when the name doesn't say it, like Odd Incense
                        val incenseName = context.getString(incense.nameRes())
                        val typeName = context.getString(type.nameRes())
                        val label = if (incenseName.contains(typeName, ignoreCase = true)) {
                            incenseName
                        } else {
                            "$incenseName ($typeName)"
                        }
                        DialogueChoice(label) {
                            made = incense
                            // Outside the call, so closing it right away can't lose the trade
                            CatchRecorder.scope.launch { Incenses.infuse(db, type) }
                        }
                    } + DialogueChoice(context.getString(R.string.ruin_maniac_not_now)) {}
                ),
                DialoguePage(context.getString(R.string.ruin_maniac_bye))
            )
        }
    }
    CharacterDialog(
        sprite = Npc.RUIN_MANIAC.sprite,
        name = name,
        pages = pages,
        onFinish = { if (made == null) onClose() },
        onDismiss = onClose
    )
}
