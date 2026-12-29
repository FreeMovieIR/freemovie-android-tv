package ir.freemovie.tv.ui.cinephile

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.res.ResourcesCompat
import ir.freemovie.tv.core.designsystem.R as DesignR
import java.io.File
import java.io.FileOutputStream

/**
 * Generates a 1080x1350 PNG cinema passport summary card using native Android Canvas.
 * Zero extra dependencies, zero network/tracking.
 */
object PassportPosterExporter {
    fun exportPng(context: Context, stats: CinephileStats): String? {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#020617"), Color.parseColor("#0F172A"), Color.parseColor("#1E293B")),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle amber corner glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 600f, 500f,
                Color.argb(65, 245, 158, 11),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 600f, glowPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.argb(140, 245, 158, 11)
        }
        canvas.drawRoundRect(RectF(56f, 56f, width - 56f, height - 56f), 40f, 40f, borderPaint)

        val fontBold = runCatching {
            ResourcesCompat.getFont(context, DesignR.font.vazirmatn_bold)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val fontRegular = runCatching {
            ResourcesCompat.getFont(context, DesignR.font.vazirmatn_regular)
        }.getOrNull() ?: Typeface.DEFAULT

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 42f
            color = Color.parseColor("#F59E0B")
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("سینماپاس فیری مووی", width / 2f, 180f, brandPaint)

        val archetypePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 74f
            color = Color.parseColor("#F1F5F9")
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(stats.archetypeTitle, width / 2f, 340f, archetypePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontRegular
            textSize = 36f
            color = Color.parseColor("#94A3B8")
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(stats.archetypeSubtitle, width / 2f, 415f, subPaint)

        // Stat boxes
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
        }
        val statItems = listOf(
            "ساعت تماشا" to stats.totalHoursWatched.toString(),
            "کامل‌شده" to stats.completedCount.toString(),
            "در لیست من" to stats.myListCount.toString(),
        )
        val boxW = 280f
        val gap = 32f
        val startX = (width - (boxW * 3 + gap * 2)) / 2f
        statItems.forEachIndexed { idx, (label, value) ->
            val left = startX + idx * (boxW + gap)
            val rect = RectF(left, 540f, left + boxW, 740f)
            canvas.drawRoundRect(rect, 28f, 28f, boxPaint)
            canvas.drawRoundRect(rect, 28f, 28f, borderPaint.apply { strokeWidth = 2f })

            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fontBold
                textSize = 68f
                color = Color.parseColor("#FBBF24")
                textAlign = Paint.Align.CENTER
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fontRegular
                textSize = 30f
                color = Color.parseColor("#94A3B8")
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(value, rect.centerX(), 645f, valuePaint)
            canvas.drawText(label, rect.centerX(), 700f, labelPaint)
        }

        val genreHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 38f
            color = Color.parseColor("#F1F5F9")
            textAlign = Paint.Align.CENTER
        }
        val genreText = stats.topGenres.take(3).joinToString("  •  ") { it.label }
            .ifEmpty { "آماده برای کشف ژانرهای جدید" }
        canvas.drawText("ژانرهای محبوب", width / 2f, 890f, genreHeader)
        canvas.drawText(genreText, width / 2f, 960f, subPaint.apply { color = Color.parseColor("#FBBF24") })

        val decadeText = stats.topDecades.take(3).joinToString("  •  ") { it.label }
            .ifEmpty { "—" }
        canvas.drawText("دهه‌های برتر", width / 2f, 1080f, genreHeader)
        canvas.drawText(decadeText, width / 2f, 1145f, subPaint.apply { color = Color.parseColor("#F1F5F9") })

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontRegular
            textSize = 28f
            color = Color.parseColor("#64748B")
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("FreeMovie TV — 100% Local & Private", width / 2f, 1255f, footerPaint)

        return saveBitmap(context, bitmap)
    }

    private fun saveBitmap(context: Context, bitmap: Bitmap): String? {
        val fileName = "freemovie_passport_${System.currentTimeMillis()}.png"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/FreeMovieTV")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                "Pictures/FreeMovieTV/$fileName"
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "FreeMovieTV")
                dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                file.absolutePath
            }
        } catch (_: Exception) {
            null
        }
    }
}
