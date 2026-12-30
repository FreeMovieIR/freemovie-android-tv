package ir.freemovie.tv.remote

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

data class ParsedQrPair(
    val host: String,
    val port: Int,
    val pin: String,
    val tvName: String = "FreeMovie TV",
)

object RemoteQrHelper {
    fun buildPairUri(host: String, port: Int, pin: String, tvName: String): String {
        return Uri.Builder()
            .scheme("freemovie")
            .authority("pair")
            .appendQueryParameter("host", host)
            .appendQueryParameter("port", port.toString())
            .appendQueryParameter("pin", pin)
            .appendQueryParameter("name", tvName)
            .build()
            .toString()
    }

    fun parsePairUri(raw: String): ParsedQrPair? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("freemovie://pair", ignoreCase = true)) return null
        val qIdx = trimmed.indexOf('?')
        if (qIdx < 0) return null
        val params = RemoteHttpParser.parseQueryString(trimmed.substring(qIdx + 1))
        val host = params["host"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: RemoteServer.DEFAULT_PORT
        val pin = params["pin"]?.trim()?.filter(Char::isDigit)?.takeIf { it.length == 6 } ?: return null
        val tvName = params["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: "FreeMovie TV"
        return ParsedQrPair(host = host, port = port, pin = pin, tvName = tvName)
    }

    fun generateBitmap(content: String, sizePx: Int = 360): Bitmap? {
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }
}
