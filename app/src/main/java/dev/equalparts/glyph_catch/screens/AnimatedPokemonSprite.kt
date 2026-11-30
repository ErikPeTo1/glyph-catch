package dev.equalparts.glyph_catch.screens

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.equalparts.glyph_catch.LocalColorSprites
import dev.equalparts.glyph_catch.data.Forms
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.debug.DebugCaptureManager
import dev.equalparts.glyph_catch.debug.DebugSnapshot
import dev.equalparts.glyph_catch.util.PokemonCries
import dev.equalparts.glyph_catch.util.PokemonSpriteUtils
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The animated sprites from Pokémon Black and White, for a Pokémon's details and the Pokédex.
 * All 649 would double the app's size, so each one is downloaded the first time it's needed and
 * kept on the phone. Until then, or without a connection, the regular sprite stands in.
 */
object AnimatedSprites {
    private const val TAG = "AnimatedSprites"
    private const val BASE_URL =
        "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/versions/generation-v/black-white/animated"
    private const val TIMEOUT_MS = 10_000

    private val mutex = Mutex()

    /**
     * Their shiny animation in the set is a copy of the regular one (checked against all 649, forms
     * and females), so a fixed one ships in assets/shiny: Arceus from Showdown, sunny Castform
     * recolored with the still shiny sprite's palette.
     */
    private val FIXED_SHINY = setOf("493", "351-sunny")

    suspend fun load(
        context: Context,
        speciesId: Int,
        shiny: Boolean,
        form: String?,
        female: Boolean = false
    ): Drawable? = withContext(Dispatchers.IO) {
        val file = file(context, speciesId, shiny, form, female) ?: return@withContext null
        runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) }
            .onFailure {
                Log.w(TAG, "Couldn't decode ${file.name}", it)
                file.delete()
            }
            .getOrNull()
    }

    private suspend fun file(
        context: Context,
        speciesId: Int,
        shiny: Boolean,
        form: String?,
        female: Boolean = false
    ): File? = mutex.withLock {
        val suffix = Forms.spriteSuffix(speciesId, form)
        // Kept in "garden", where earlier versions saved them, so nothing is downloaded twice
        val folder = File(context.filesDir, "garden").apply { mkdirs() }
        val key = suffix?.let { "$speciesId-$it" } ?: "$speciesId"
        if (shiny && key in FIXED_SHINY) {
            // Its own name: the copy downloaded before (the wrong one) stays unused
            val fixed = File(folder, "shiny-fixed-$key.gif")
            if (fixed.length() == 0L) {
                context.assets.open("shiny/$key.gif").use { input -> fixed.outputStream().use { input.copyTo(it) } }
            }
            return@withLock fixed
        }
        // Females with their own look are in a folder of their own, like Pikachu's heart-shaped tail
        val names = listOfNotNull(
            "female/$speciesId".takeIf { female },
            suffix?.let { "$speciesId-$it" },
            "$speciesId"
        )
        for (name in names) {
            val cached = File(folder, "${if (shiny) "shiny-" else ""}${name.replace('/', '-')}.gif")
            if (cached.length() > 0) return@withLock cached
            if (download("$BASE_URL/${if (shiny) "shiny/" else ""}$name.gif", cached)) return@withLock cached
        }
        null
    }

    private fun download(url: String, target: File): Boolean = runCatching {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching false
            val partial = File(target.parentFile, "${target.name}.part")
            connection.inputStream.use { input -> partial.outputStream().use { input.copyTo(it) } }
            partial.renameTo(target)
        } finally {
            connection.disconnect()
        }
    }.onFailure { Log.w(TAG, "Couldn't download $url", it) }.getOrDefault(false)
}

/** Whether the animated sprite was looked for yet, and what was found. */
private class LoadedSprite(val drawable: Drawable?)

/**
 * A Pokémon's animated Black and White sprite, filling [modifier] with sharp pixels. Until it's
 * downloaded, or without a connection, the regular sprite stands in. Greys in black and white.
 */
@Composable
fun AnimatedPokemonSprite(
    speciesId: Int,
    shiny: Boolean,
    form: String?,
    modifier: Modifier = Modifier,
    female: Boolean = false
) {
    val context = LocalContext.current
    val color = LocalColorSprites.current
    val loaded by produceState<LoadedSprite?>(null, speciesId, shiny, form, female) {
        value = LoadedSprite(AnimatedSprites.load(context, speciesId, shiny, form, female))
    }
    val sprite = loaded ?: return Box(modifier)
    val drawable = sprite.drawable
    if (drawable != null) {
        AndroidView(
            factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
            update = { view ->
                drawable.colorFilter = if (color) {
                    null
                } else {
                    ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                }
                if (view.drawable !== drawable) {
                    drawable.isFilterBitmap = false
                    view.setImageDrawable(drawable)
                    (drawable as? AnimatedImageDrawable)?.start()
                }
            },
            modifier = modifier
        )
    } else {
        Image(
            bitmap = ImageBitmap.imageResource(
                PokemonSpriteUtils.getColorResourceId(context, speciesId, shiny, form, female)
            ),
            contentDescription = null,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Fit,
            colorFilter = if (color) {
                null
            } else {
                ColorFilter.colorMatrix(
                    androidx.compose.ui.graphics.ColorMatrix().apply {
                        setToSaturation(0f)
                    }
                )
            },
            modifier = modifier
        )
    }
}

/**
 * Like the summary screen in the games: tapping the Pokémon makes it hop and cry. The cry can be
 * turned off in the settings; if it can't play (no connection) it stays quiet and goes to the debug log.
 */
@Composable
fun Modifier.hopAndCry(speciesId: Int): Modifier {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }
    val height = with(LocalDensity.current) { 16.dp.toPx() }
    return this
        .graphicsLayer { translationY = -hop.value }
        .clickable(interactionSource = null, indication = null) {
            if (hop.isRunning) return@clickable
            scope.launch {
                hop.animateTo(height, tween(110))
                hop.animateTo(0f, tween(140))
            }
            if (!PreferencesManager(context).tapCry) return@clickable
            scope.launch {
                if (!PokemonCries.play(context, speciesId)) {
                    DebugCaptureManager.shared(context).log("cry_failed", DebugSnapshot.EMPTY) {
                        buildJsonObject { put("speciesId", JsonPrimitive(speciesId)) }
                    }
                }
            }
        }
}
