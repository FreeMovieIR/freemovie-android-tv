package ir.freemovie.tv.core.network

import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface AppError {
    data object NotConfigured : AppError
    data object Network : AppError
    data object Timeout : AppError
    data class Http(val code: Int, val message: String? = null) : AppError
    data object ExpiredLink : AppError
    data class Unknown(val message: String? = null) : AppError
}

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

suspend fun <T> withRetry(
    maxAttempts: Int = 3,
    initialDelayMs: Long = 350L,
    block: suspend () -> T,
): AppResult<T> {
    var currentDelay = initialDelayMs
    var lastError: Throwable? = null
    repeat(maxAttempts) { attempt ->
        try {
            return AppResult.Success(block())
        } catch (t: Throwable) {
            lastError = t
            val retryable = t is IOException || t is SocketTimeoutException
            if (!retryable || attempt == maxAttempts - 1) {
                return AppResult.Failure(t.toAppError())
            }
            delay(currentDelay)
            currentDelay *= 2
        }
    }
    return AppResult.Failure((lastError ?: IOException("Unknown error")).toAppError())
}

private fun Throwable.toAppError(): AppError = when (this) {
    is SocketTimeoutException -> AppError.Timeout
    is HttpException -> {
        if (code() == 403 || code() == 410) AppError.ExpiredLink
        else AppError.Http(code(), message())
    }
    is IOException -> AppError.Network
    else -> AppError.Unknown(message)
}
