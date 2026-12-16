package dev.equalparts.glyph_catch.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.equalparts.glyph_catch.CatchColors
import dev.equalparts.glyph_catch.PokemonSpriteCircle
import dev.equalparts.glyph_catch.R
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.data.Wrapped
import dev.equalparts.glyph_catch.data.WrappedCard
import dev.equalparts.glyph_catch.data.WrappedCardKind
import dev.equalparts.glyph_catch.ndotFontFamily
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The year in full-screen cards, like stories: tap right to go on, left to go back. Each card
 * can be saved as a 1080×1920 PNG for Instagram stories.
 */
@Composable
fun WrappedDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val context = LocalContext.current
        val year = remember { Wrapped.currentYear() }
        val cards by produceState<List<WrappedCard>?>(null) {
            value = withContext(Dispatchers.IO) {
                Wrapped.cards(
                    context,
                    PokemonDatabase.getInstance(context),
                    PreferencesManager(context),
                    year,
                    Random(System.nanoTime())
                )
            }
        }
        Box(Modifier.fillMaxSize().background(CatchColors.Black)) {
            val list = cards
            when {
                list == null -> Unit
                list.isEmpty() -> Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Text(
                        stringResource(R.string.wrapped_empty),
                        color = CatchColors.White,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.wrapped_close), color = CatchColors.LightGray)
                    }
                }
                else -> WrappedStories(list + summaryCard(context, list, year), year, onDismiss)
            }
        }
    }
}

private fun summaryCard(context: Context, cards: List<WrappedCard>, year: Int) = WrappedCard(
    label = context.getString(R.string.wrapped_summary_title, year),
    value = "",
    phrase = cards.mapNotNull { it.summary }.joinToString("\n") { (k, v) -> "$k  ·  $v" },
    sprites = cards.firstOrNull { it.kind == WrappedCardKind.COMPANION }?.sprites
        ?: cards.firstOrNull { it.kind == WrappedCardKind.OBSESSION }?.sprites.orEmpty(),
    kind = WrappedCardKind.SUMMARY
)

@Composable
private fun WrappedStories(cards: List<WrappedCard>, year: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var index by remember { mutableIntStateOf(0) }
    val layer = rememberGraphicsLayer()

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            cards.indices.forEach { i ->
                Box(
                    Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (i <= index) CatchColors.White else CatchColors.MediumGray)
                )
            }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().pointerInput(cards.size) {
                detectTapGestures { offset ->
                    index = if (offset.x < size.width / 3) {
                        (index - 1).coerceAtLeast(0)
                    } else {
                        (index + 1).coerceAtMost(cards.lastIndex)
                    }
                }
            },
            contentAlignment = Alignment.Center
        ) {
            // Only this 9:16 box goes into the image: no bars, no buttons
            Box(
                Modifier.aspectRatio(9f / 16f).drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
            ) {
                CardContent(cards[index], year)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.wrapped_close), color = CatchColors.LightGray)
            }
            Button(
                onClick = {
                    scope.launch {
                        val bitmap = layer.toImageBitmap().asAndroidBitmap()
                        val saved = withContext(Dispatchers.IO) {
                            savePng(context, bitmap, "glyph-catch-wrapped-$year-${index + 1}")
                        }
                        Toast.makeText(
                            context,
                            context.getString(if (saved) R.string.wrapped_saved else R.string.wrapped_save_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CatchColors.Red, contentColor = CatchColors.White)
            ) { Text(stringResource(R.string.wrapped_save)) }
        }
    }
}

@Composable
private fun CardContent(card: WrappedCard, year: Int) {
    Column(
        Modifier.fillMaxSize().background(CatchColors.Black).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            card.label,
            color = CatchColors.Red,
            fontFamily = ndotFontFamily,
            fontSize = 26.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.weight(1f))
        CardSprites(card)
        if (card.value.isNotEmpty()) {
            Text(
                card.value,
                color = CatchColors.White,
                fontFamily = ndotFontFamily,
                fontSize = if (card.value.length > 8) 40.sp else 64.sp,
                lineHeight = 70.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
        card.subject?.let {
            Text(
                it,
                color = CatchColors.LightGray,
                fontFamily = geist,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
        }
        Text(
            card.phrase,
            color = CatchColors.White,
            fontFamily = geist,
            fontSize = if (card.value.isEmpty()) 20.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 30.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp)
        )
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(CatchColors.Red))
            Text(
                stringResource(R.string.wrapped_footer, year),
                color = CatchColors.White,
                fontFamily = ndotFontFamily,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun CardSprites(card: WrappedCard) {
    val sprites = card.sprites
    if (sprites.isEmpty()) return
    val size = if (sprites.size == 1) 180.dp else 88.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        sprites.chunked(3).forEach { row ->
            Row {
                row.forEach { buddy ->
                    PokemonSpriteCircle(
                        pokemonId = buddy.species,
                        pokemonName = "",
                        shiny = buddy.shiny,
                        form = buddy.form,
                        size = size
                    )
                }
            }
        }
    }
}

// Geist (SIL OFL 1.1, the license travels inside the font file); one variable file for every weight
@OptIn(ExperimentalTextApi::class)
private val geist = FontFamily(
    listOf(400, 600).map { w ->
        Font(R.font.geist, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** Saves to Pictures/GlyphCatch at exactly 1080×1920. Only when the player taps the button. */
private fun savePng(context: Context, source: Bitmap, name: String): Boolean = runCatching {
    val software = source.copy(Bitmap.Config.ARGB_8888, false)
    val image = Bitmap.createScaledBitmap(software, 1080, 1920, true)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GlyphCatch")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    resolver.openOutputStream(uri)?.use { image.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return false
    true
}.getOrDefault(false)
