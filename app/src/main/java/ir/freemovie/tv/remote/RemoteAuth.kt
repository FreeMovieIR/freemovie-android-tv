package ir.freemovie.tv.remote

import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

class RemoteAuth(
    initialPin: String? = null,
    private val random: SecureRandom = SecureRandom(),
) {
    @Volatile
    var pin: String = initialPin?.takeIf { isValidPinFormat(it) } ?: generatePin()
        private set

    private val issuedTokens = ConcurrentHashMap<String, String>()

    val pairedCount: Int
        get() = issuedTokens.size

    fun regeneratePinAndRevokeAll(): String {
        val next = generatePin()
        pin = next
        issuedTokens.clear()
        return next
    }

    fun pair(candidatePin: String, deviceName: String): String? {
        val normalized = candidatePin.trim()
        if (!constantTimeEquals(pin, normalized)) return null
        val token = generateToken()
        issuedTokens[token] = deviceName.trim().ifBlank { "Remote" }.take(64)
        return token
    }

    fun isAuthorized(token: String?): Boolean {
        val candidate = token?.trim().orEmpty()
        if (candidate.length < 16) return false
        for (existing in issuedTokens.keys) {
            if (constantTimeEquals(existing, candidate)) return true
        }
        return false
    }

    fun revokeToken(token: String) {
        issuedTokens.remove(token.trim())
    }

    private fun generatePin(): String {
        val code = random.nextInt(900_000) + 100_000
        return code.toString()
    }

    private fun generateToken(): String {
        val bytes = ByteArray(24)
        random.nextBytes(bytes)
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append("0123456789abcdef"[v ushr 4])
            sb.append("0123456789abcdef"[v and 0x0F])
        }
        return sb.toString()
    }

    companion object {
        fun isValidPinFormat(value: String): Boolean =
            value.length == 6 && value.all { it in '0'..'9' }

        fun constantTimeEquals(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            var diff = 0
            for (i in a.indices) {
                diff = diff or (a[i].code xor b[i].code)
            }
            return diff == 0
        }
    }
}
