package dev.equalparts.glyph_catch.screens.settings

import androidx.annotation.StringRes
import dev.equalparts.glyph_catch.R

/** A Settings screen; Back goes to its [parent], or to the list of sections. */
enum class SettingsDestination(@field:StringRes val titleRes: Int, val parent: SettingsDestination? = null) {
    SectionList(R.string.settings_title),
    Game(R.string.settings_game_title),
    Weather(R.string.settings_weather_title, parent = Game),
    Sleep(R.string.settings_sleep_title, parent = Game),
    Matrix(R.string.settings_graphics_title),
    Appearance(R.string.settings_appearance_title),
    Widgets(R.string.settings_widgets_title),
    Tutorials(R.string.settings_tutorials_title),
    Backup(R.string.settings_backup_title),
    Debug(R.string.settings_debug_title, parent = Backup),
    Community(R.string.settings_community_title),
    Hidden(R.string.hidden_settings_title)
}
