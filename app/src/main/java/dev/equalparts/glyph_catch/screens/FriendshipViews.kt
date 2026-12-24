package dev.equalparts.glyph_catch.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.equalparts.glyph_catch.data.DayTime
import dev.equalparts.glyph_catch.data.FriendshipRules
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
