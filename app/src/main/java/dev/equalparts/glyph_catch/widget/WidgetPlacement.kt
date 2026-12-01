package dev.equalparts.glyph_catch.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.annotation.StringRes
import dev.equalparts.glyph_catch.R

/** The widgets the player can add, the ones that catch first. */
internal enum class GameWidget(
    val receiver: Class<*>,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int
) {
    POKE_BALL(PokeBallWidgetReceiver::class.java, R.string.widget_pokeball_name, R.string.widget_pokeball_description),
    QUEUE(QueueWidgetReceiver::class.java, R.string.widget_queue_name, R.string.widget_queue_description),
    TEAM(TeamWidgetReceiver::class.java, R.string.widget_team_name, R.string.widget_team_description)
}

/** How many of this widget are on the home screen. */
internal fun placedWidgets(context: Context, receiver: Class<*>): Int =
    AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, receiver)).size

/**
 * Asks the launcher to add the widget, showing its own confirmation. Returns false when the
 * launcher can't, so the player has to add it by hand.
 */
internal fun requestWidget(context: Context, widget: GameWidget): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return false
    return manager.requestPinAppWidget(ComponentName(context, widget.receiver), null, null)
}
