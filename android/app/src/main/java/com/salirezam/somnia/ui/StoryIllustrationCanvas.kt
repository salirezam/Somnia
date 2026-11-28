package com.salirezam.somnia.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.salirezam.somnia.model.IllustrationMotif
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal object CoverBitmapCache {
    // Byte-sized LRU cache capped to 1/8th of available JVM heap (clamped to 16–32 MB) in KB
    private val maxCacheKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .toInt()
        .coerceIn(16 * 1024, 32 * 1024)

    private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    fun get(path: String, maxDimPx: Int): ImageBitmap? = cache.get("$path@$maxDimPx")

    fun getBestCached(path: String, maxDimPx: Int): ImageBitmap? {
        cache.get("$path@$maxDimPx")?.let { return it }
        val prefix = "$path@"
        val snapshot = cache.snapshot()
        return snapshot.entries
            .filter { it.key.startsWith(prefix) }
            .maxByOrNull { it.key.removePrefix(prefix).toIntOrNull() ?: 0 }
            ?.value
    }

    suspend fun loadOrGet(path: String, maxDimPx: Int): ImageBitmap? {
        val key = "$path@$maxDimPx"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val file = File(path)
            if (!file.exists() || file.length() <= 16L) return@withContext null
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                var inSampleSize = 1
                val maxSrc = maxOf(bounds.outWidth, bounds.outHeight)
                if (maxSrc > maxDimPx && maxDimPx > 0) {
                    while ((maxSrc / (inSampleSize * 2)) >= maxDimPx) {
                        inSampleSize *= 2
                    }
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    this.inSampleSize = inSampleSize
                }
                val bmp = BitmapFactory.decodeFile(path, decodeOpts)?.asImageBitmap()
                if (bmp != null) {
                    cache.put(key, bmp)
                }
                bmp
            } catch (_: Exception) {
                null
            }
        }
    }
}

@Composable
fun StoryIllustrationArtwork(
    motif: IllustrationMotif,
    size: Dp,
    cornerRadius: Dp = 24.dp,
    localImagePath: String? = null,
    modifier: Modifier = Modifier
) {
    val targetPx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(96) }
    val cachedImmediate = if (localImagePath != null) CoverBitmapCache.getBestCached(localImagePath, targetPx) else null
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cachedImmediate,
        key1 = localImagePath,
        key2 = targetPx
    ) {
        value = if (localImagePath != null) {
            CoverBitmapCache.loadOrGet(localImagePath, targetPx)
        } else {
            null
        }
    }

    if (bitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        ) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val skyTop = when (motif) {
        IllustrationMotif.SLEEPING_FOX -> Color(0xFF232838)
        IllustrationMotif.MOON_BEAR -> Color(0xFF1F2736)
        IllustrationMotif.SILVER_BUNNY -> Color(0xFF252438)
        IllustrationMotif.STARLIGHT_OWL -> Color(0xFF1E2933)
    }
    val skyBottom = Color(0xFF3A3532)
    val moonGlow = Color(0xFFF3D999)
    val hillColor = Color(0xFF564B3F)
    val creatureMain = when (motif) {
        IllustrationMotif.SLEEPING_FOX -> Color(0xFFA8744F)
        IllustrationMotif.MOON_BEAR -> Color(0xFF7B6352)
        IllustrationMotif.SILVER_BUNNY -> Color(0xFFD5CFC4)
        IllustrationMotif.STARLIGHT_OWL -> Color(0xFF8C735B)
    }
    val creatureLight = Color(0xFFE5D5BE)

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.verticalGradient(listOf(skyTop, skyBottom))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height

            // Soft moon glow
            val moonCenter = Offset(w * 0.34f, h * 0.28f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(moonGlow.copy(alpha = 0.35f), Color.Transparent),
                    center = moonCenter,
                    radius = w * 0.38f
                ),
                radius = w * 0.38f,
                center = moonCenter
            )
            // Crescent moon
            drawCircle(color = moonGlow, radius = w * 0.11f, center = moonCenter)
            drawCircle(
                color = skyTop,
                radius = w * 0.095f,
                center = Offset(moonCenter.x + w * 0.045f, moonCenter.y - h * 0.02f)
            )

            // Quiet stars
            val stars = listOf(
                Offset(w * 0.65f, h * 0.22f) to 2.5f,
                Offset(w * 0.76f, h * 0.35f) to 2.0f,
                Offset(w * 0.54f, h * 0.36f) to 1.8f,
                Offset(w * 0.22f, h * 0.45f) to 1.8f
            )
            for ((pos, r) in stars) {
                drawCircle(color = moonGlow.copy(alpha = 0.85f), radius = r * (w / 140f), center = pos)
            }

            // Soft mossy cushion / hill at bottom
            drawOval(
                color = hillColor,
                topLeft = Offset(w * 0.12f, h * 0.64f),
                size = Size(w * 0.76f, h * 0.26f)
            )

            // Curled sleeping animal body
            drawOval(
                color = creatureMain,
                topLeft = Offset(w * 0.26f, h * 0.50f),
                size = Size(w * 0.48f, h * 0.27f)
            )

            // Fluffy tail curled in front
            drawOval(
                color = creatureMain.copy(alpha = 0.92f),
                topLeft = Offset(w * 0.46f, h * 0.58f),
                size = Size(w * 0.30f, h * 0.16f)
            )
            drawOval(
                color = creatureLight,
                topLeft = Offset(w * 0.62f, h * 0.60f),
                size = Size(w * 0.12f, h * 0.11f)
            )

            // Head & ears
            val headCenter = Offset(w * 0.36f, h * 0.57f)
            val earPath = Path().apply {
                moveTo(headCenter.x - w * 0.08f, headCenter.y - h * 0.05f)
                lineTo(headCenter.x - w * 0.04f, headCenter.y - h * 0.19f)
                lineTo(headCenter.x + w * 0.01f, headCenter.y - h * 0.06f)
                close()
                moveTo(headCenter.x + w * 0.01f, headCenter.y - h * 0.06f)
                lineTo(headCenter.x + w * 0.07f, headCenter.y - h * 0.18f)
                lineTo(headCenter.x + w * 0.09f, headCenter.y - h * 0.04f)
                close()
            }
            drawPath(earPath, color = creatureMain)

            drawCircle(
                color = creatureMain,
                radius = w * 0.11f,
                center = headCenter
            )
            drawOval(
                color = creatureLight,
                topLeft = Offset(headCenter.x - w * 0.08f, headCenter.y),
                size = Size(w * 0.14f, h * 0.08f)
            )
        }
    }
}
