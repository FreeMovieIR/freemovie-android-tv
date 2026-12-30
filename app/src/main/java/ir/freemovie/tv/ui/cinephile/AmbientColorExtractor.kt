package ir.freemovie.tv.ui.cinephile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import ir.freemovie.tv.core.designsystem.theme.FmColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, dependency-free ambient color extractor for subtle cinema backlight halos.
 * Samples a downscaled bitmap on Dispatchers.Default and caches the result in memory.
 */
object AmbientColorExtractor {
    private val cache = LruCache<String, Int>(64)

    fun extractFromBitmap(bitmap: Bitmap): Int {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return AndroidColor.rgb(245, 158, 11)

        val stepX = (width / 16).coerceAtLeast(1)
        val stepY = (height / 16).coerceAtLeast(1)

        var bestColor = AndroidColor.rgb(30, 41, 59)
        var bestScore = -1f
        val hsv = FloatArray(3)

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                if (AndroidColor.alpha(pixel) >= 200) {
                    AndroidColor.colorToHSV(pixel, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    // Prefer rich, moody cinematic hues that sit comfortably on slate-950.
                    if (value in 0.18f..0.90f && sat >= 0.15f) {
                        val score = sat * (1f - kotlin.math.abs(value - 0.55f))
                        if (score > bestScore) {
                            bestScore = score
                            bestColor = pixel
                        }
                    }
                }
                x += stepX
            }
            y += stepY
        }

        // Clamp luminance so the halo remains atmospheric and never washes out text.
        AndroidColor.colorToHSV(bestColor, hsv)
        hsv[1] = hsv[1].coerceIn(0.28f, 0.72f)
        hsv[2] = hsv[2].coerceIn(0.32f, 0.62f)
        return AndroidColor.HSVToColor(hsv)
    }

    suspend fun loadAmbientColor(context: Context, imageUrl: String?): Color {
        if (imageUrl.isNullOrBlank()) return FmColors.Accent
        cache.get(imageUrl)?.let { return Color(it) }

        return withContext(Dispatchers.IO) {
            try {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(64, 64)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                val bitmap = result.image?.toBitmap() ?: return@withContext FmColors.Accent
                val extracted = withContext(Dispatchers.Default) { extractFromBitmap(bitmap) }
                cache.put(imageUrl, extracted)
                Color(extracted)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                FmColors.Accent
            }
        }
    }
}

@Composable
fun rememberAmbientColor(imageUrl: String?): Color {
    val context = LocalContext.current
    var ambient by remember { mutableStateOf(FmColors.Accent) }
    LaunchedEffect(imageUrl) {
        ambient = AmbientColorExtractor.loadAmbientColor(context, imageUrl)
    }
    return ambient
}
