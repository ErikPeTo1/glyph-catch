package dev.equalparts.glyph_catch.screens.settings

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.equalparts.glyph_catch.AppSizes
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.Npc
import dev.equalparts.glyph_catch.data.NpcEvent
import dev.equalparts.glyph_catch.data.NpcEvents
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Professor
import dev.equalparts.glyph_catch.data.ProfessorEvent
import dev.equalparts.glyph_catch.data.nameRes
import dev.equalparts.glyph_catch.screens.professor.CharacterDialog
import dev.equalparts.glyph_catch.screens.professor.DialoguePage
import dev.equalparts.glyph_catch.screens.professor.NpcScripts
import dev.equalparts.glyph_catch.screens.professor.ProfessorScripts
import dev.equalparts.glyph_catch.util.GlyphDevice

/** A conversation already had, to see again: who said it and what they said. */
private class Tutorial(
    val title: String,
    @DrawableRes val sprite: Int,
    val who: String,
    val pages: (Context) -> List<DialoguePage>
)

/**
 * Settings → Tutorials: the explanations the player has already heard, to hear them again.
 * Replays give nothing and ask nothing: no gifts are handed over, and questions and choices are left out.
 */
@Composable
fun TutorialsSettingsScreen(modifier: Modifier) {
    val context = LocalContext.current
    val preferences = remember { PreferencesManager(context) }
    val db = remember { PokemonDatabase.getInstance(context) }
    val pokedexCount by remember(db) { db.pokemonDao().watchPokedexProgress() }.collectAsStateWithLifecycle(0)
    val inventory by remember(db) { db.inventoryDao().watchAllItems() }.collectAsStateWithLifecycle(emptyList())
    val inBag = remember(inventory) { inventory.mapNotNull { Item.entries.getOrNull(it.itemId) }.toSet() }
    var playing by remember { mutableStateOf<Tutorial?>(null) }

    fun oak(title: String, pages: (Context) -> List<DialoguePage>) =
        Tutorial(title, Professor.OAK.sprite, context.getString(Professor.OAK.nameRes), pages)
    fun npc(title: String, event: NpcEvent) = NpcEvents.npcFor(event, preferences).let { npc: Npc ->
        Tutorial(title, npc.sprite, context.getString(npc.nameRes)) { NpcScripts.event(it, event, pokedexCount) }
    }
    fun professor(event: ProfessorEvent): (Context) -> List<DialoguePage> =
        { ProfessorScripts.event(it, event, pokedexCount) }

    val pokeBallMode = GlyphDevice.pokeBallMode(preferences)
    val tutorials = buildList {
        if (preferences.professorIntroSeen) {
            add(oak(context.getString(R.string.home_onboarding_title), professor(ProfessorEvent.Intro)))
        }
        if (pokeBallMode && preferences.pokeBallTipSeen) {
            add(oak(context.getString(R.string.widget_pokeball_name)) { ProfessorScripts.pokeBallTip(it) })
        }
        if (!pokeBallMode && preferences.compassTipSeen) {
            add(oak(context.getString(R.string.settings_compass_title), professor(ProfessorEvent.CompassTip)))
        }
        if (preferences.rumorTipSeen) {
            add(oak(context.getString(R.string.rumors_title), professor(ProfessorEvent.RumorTip)))
        }
        if (preferences.friendshipTipSeen) {
            add(oak(context.getString(R.string.friendship_title), professor(ProfessorEvent.FriendshipTip)))
        }
        listOf(
            Item.REPEL to NpcEvent.Repel,
            Item.SUPER_REPEL to NpcEvent.SuperRepel,
            Item.MAX_REPEL to NpcEvent.MaxRepel
        )
            .filter { (item, _) -> item in inBag }
            .forEach { (item, event) -> add(npc(context.getString(item.nameRes()), event)) }
        if (preferences.breederMet) add(npc(context.getString(R.string.collector_menu_eggs), NpcEvent.Breeder))
        if (preferences.collectorMet) add(npc(context.getString(R.string.npc_collector), NpcEvent.Collector))
        if (preferences.minerMet) add(npc(context.getString(R.string.mine_title), NpcEvent.Miner))
        if (preferences.spheresExplained) add(npc(context.getString(R.string.item_sphere_name), NpcEvent.Spheres))
        if (preferences.scientistMet) add(npc(context.getString(R.string.scientist_menu_fossils), NpcEvent.Scientist))
        if (preferences.ruinManiacMet) add(npc(context.getString(R.string.item_incense_name), NpcEvent.RuinManiac))
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(vertical = AppSizes.spacingLarge),
        verticalArrangement = Arrangement.spacedBy(AppSizes.spacingLarge)
    ) {
        tutorials.forEach { tutorial ->
            SettingsSectionCard(icon = null, title = tutorial.title, description = tutorial.who) { playing = tutorial }
        }
    }

    playing?.let { tutorial ->
        val pages = remember(tutorial) { replayable(tutorial.pages(context)) }
        CharacterDialog(
            sprite = tutorial.sprite,
            name = tutorial.who,
            pages = pages,
            onFinish = { playing = null },
            onDismiss = { playing = null }
        )
    }
}

/** What's left of a conversation to see again: no name to type and no choices that would change anything. */
internal fun replayable(pages: List<DialoguePage>): List<DialoguePage> =
    pages.filter { it.ask == null }.map { it.copy(choices = emptyList()) }
