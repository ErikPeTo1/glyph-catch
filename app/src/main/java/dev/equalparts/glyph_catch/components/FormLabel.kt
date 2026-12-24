package dev.equalparts.glyph_catch.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.equalparts.glyph_catch.R

/**
 * Display name of a form: Unown letters as-is, the rest from string resources.
 */
@Composable
fun formLabel(form: String): String = when (form) {
    "exclamation" -> "!"
    "question" -> "?"
    "normal" -> stringResource(R.string.form_normal)
    "sunny" -> stringResource(R.string.form_sunny)
    "rainy" -> stringResource(R.string.form_rainy)
    "snowy" -> stringResource(R.string.form_snowy)
    "spring" -> stringResource(R.string.form_spring)
    "summer" -> stringResource(R.string.form_summer)
    "autumn" -> stringResource(R.string.form_autumn)
    "winter" -> stringResource(R.string.form_winter)
    "plant" -> stringResource(R.string.form_plant)
    "sandy" -> stringResource(R.string.form_sandy)
    "trash" -> stringResource(R.string.form_trash)
    "west" -> stringResource(R.string.form_west)
    "east" -> stringResource(R.string.form_east)
    "white" -> stringResource(R.string.form_white)
    "black" -> stringResource(R.string.form_black)
    "heat" -> stringResource(R.string.form_heat)
    "wash" -> stringResource(R.string.form_wash)
    "frost" -> stringResource(R.string.form_frost)
    "fan" -> stringResource(R.string.form_fan)
    "mow" -> stringResource(R.string.form_mow)
    // Deoxys and Genesect go by the names Ada and the Bag already use
    "attack" -> stringResource(R.string.deoxys_form_attack)
    "defense" -> stringResource(R.string.deoxys_form_defense)
    "speed" -> stringResource(R.string.deoxys_form_speed)
    "douse" -> stringResource(R.string.item_douse_drive_name)
    "shock" -> stringResource(R.string.item_shock_drive_name)
    "burn" -> stringResource(R.string.item_burn_drive_name)
    "chill" -> stringResource(R.string.item_chill_drive_name)
    else -> form.uppercase()
}
