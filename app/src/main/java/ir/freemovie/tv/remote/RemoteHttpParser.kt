package ir.freemovie.tv.remote

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.URLDecoder

data class ParsedHttpRequest(
    val method: String,
    val path: String,
    val queryParams: Map<String, String>,
    val headers: Map<String, String>,
    val body: String,
) {
    fun header(name: String): String? = headers[name.lowercase()]
}

data class HttpResponse(
    val statusCode: Int,
    val statusText: String,
    val contentType: String,
    val body: ByteArray,
    val extraHeaders: Map<String, String> = emptyMap(),
) {
    fun toByteArray(): ByteArray {
        val headerBuilder = StringBuilder()
        headerBuilder.append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
        headerBuilder.append("Content-Type: ").append(contentType).append("\r\n")
        headerBuilder.append("Content-Length: ").append(body.size).append("\r\n")
        headerBuilder.append("Connection: close\r\n")
        headerBuilder.append("Access-Control-Allow-Origin: *\r\n")
        headerBuilder.append("Access-Control-Allow-Headers: Content-Type, X-FM-Token\r\n")
        headerBuilder.append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
        headerBuilder.append("Cache-Control: no-store\r\n")
        for ((k, v) in extraHeaders) {
            headerBuilder.append(k).append(": ").append(v).append("\r\n")
        }
        headerBuilder.append("\r\n")
        val headerBytes = headerBuilder.toString().toByteArray(Charsets.UTF_8)
        val out = ByteArray(headerBytes.size + body.size)
        System.arraycopy(headerBytes, 0, out, 0, headerBytes.size)
        System.arraycopy(body, 0, out, headerBytes.size, body.size)
        return out
    }

    companion object {
        fun json(statusCode: Int, jsonBody: String): HttpResponse = HttpResponse(
            statusCode = statusCode,
            statusText = reasonPhrase(statusCode),
            contentType = "application/json; charset=utf-8",
            body = jsonBody.toByteArray(Charsets.UTF_8),
        )

        fun html(htmlBody: String): HttpResponse = HttpResponse(
            statusCode = 200,
            statusText = "OK",
            contentType = "text/html; charset=utf-8",
            body = htmlBody.toByteArray(Charsets.UTF_8),
        )

        fun binary(
            contentType: String,
            bytes: ByteArray,
            extraHeaders: Map<String, String> = emptyMap(),
        ): HttpResponse = HttpResponse(
            statusCode = 200,
            statusText = "OK",
            contentType = contentType,
            body = bytes,
            extraHeaders = extraHeaders,
        )

        fun noContent(): HttpResponse = HttpResponse(
            statusCode = 204,
            statusText = "No Content",
            contentType = "text/plain; charset=utf-8",
            body = ByteArray(0),
        )

        private fun reasonPhrase(code: Int): String = when (code) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            413 -> "Payload Too Large"
            429 -> "Too Many Requests"
            500 -> "Internal Server Error"
            else -> "Status"
        }
    }
}

object RemoteHttpParser {
    const val MAX_HEADER_BYTES = 16 * 1024
    const val MAX_BODY_BYTES = 2 * 1024 * 1024 // 2 MB to support SRT/VTT subtitle upload

    fun readRequest(input: BufferedInputStream): ParsedHttpRequest? {
        val headerBuf = ByteArrayOutputStream()
        var matched = 0
        while (headerBuf.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) return null
            headerBuf.write(b)
            matched = when {
                matched == 0 && b == '\r'.code -> 1
                matched == 1 && b == '\n'.code -> 2
                matched == 2 && b == '\r'.code -> 3
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) break
        }
        if (matched != 4) return null

        val headerText = headerBuf.toString("UTF-8")
        val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val requestLine = lines[0].split(' ')
        if (requestLine.size < 2) return null
        val method = requestLine[0].uppercase()
        val rawTarget = requestLine[1]

        val qIdx = rawTarget.indexOf('?')
        val path = if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget
        val queryString = if (qIdx >= 0) rawTarget.substring(qIdx + 1) else ""
        val queryParams = parseQueryString(queryString)

        val headers = HashMap<String, String>()
        for (i in 1 until lines.size) {
            val colon = lines[i].indexOf(':')
            if (colon > 0) {
                val name = lines[i].substring(0, colon).trim().lowercase()
                val value = lines[i].substring(colon + 1).trim()
                headers[name] = value
            }
        }

        val rawContentLength = headers["content-length"]
        val contentLength = if (rawContentLength == null) {
            0
        } else {
            val parsed = rawContentLength.toLongOrNull()
            if (parsed == null || parsed < 0L) {
                throw IllegalArgumentException("invalid_content_length")
            }
            if (parsed > MAX_BODY_BYTES) {
                throw IllegalArgumentException("payload_too_large")
            }
            parsed.toInt()
        }

        val bodyBytes = ByteArray(contentLength)
        var readTotal = 0
        while (readTotal < contentLength) {
            val n = input.read(bodyBytes, readTotal, contentLength - readTotal)
            if (n == -1) {
                return null
            }
            readTotal += n
        }
        val body = String(bodyBytes, 0, readTotal, Charsets.UTF_8)

        return ParsedHttpRequest(
            method = method,
            path = path,
            queryParams = queryParams,
            headers = headers,
            body = body,
        )
    }

    fun parseQueryString(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in raw.split('&')) {
            if (pair.isBlank()) continue
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) pair.substring(0, eq) else pair
            val value = if (eq >= 0) pair.substring(eq + 1) else ""
            val decKey = runCatching { URLDecoder.decode(key, "UTF-8") }.getOrDefault(key)
            val decVal = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
            if (decKey.isNotEmpty()) {
                out[decKey] = decVal
            }
        }
        return out
    }
}
