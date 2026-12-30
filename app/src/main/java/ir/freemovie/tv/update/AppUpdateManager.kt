package ir.freemovie.tv.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import ir.freemovie.tv.BuildConfig
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

enum class UpdateCheckStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    FAILED,
}

data class AppUpdateUiState(
    val checking: Boolean = false,
    val status: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val latestUpdate: AppUpdateInfo? = null,
    val showBanner: Boolean = false,
)

class AppUpdateManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val prefsRepository: UserPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(AppUpdateUiState())
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    fun checkInBackground(force: Boolean = false) {
        scope.launch { checkIfDue(force = force) }
    }

    suspend fun checkIfDue(force: Boolean = false) {
        val prefs = prefsRepository.preferences.first()
        val nowMs = System.currentTimeMillis()
        val currentVersion = BuildConfig.VERSION_NAME

        val cached = if (prefs.cachedUpdateTag.isNotBlank() && prefs.cachedUpdateUrl.isNotBlank()) {
            AppUpdateInfo(
                tagName = prefs.cachedUpdateTag,
                downloadUrl = prefs.cachedUpdateUrl,
                notes = prefs.cachedUpdateNotes,
            ).takeIf { AppUpdateChecker.isNewerVersion(currentVersion, it.tagName) }
        } else {
            null
        }

        if (!AppUpdateChecker.shouldCheckNow(prefs.lastUpdateCheckAtMs, nowMs, force)) {
            val shouldShow = cached != null && AppUpdateChecker.shouldShowPrompt(
                currentVersion = currentVersion,
                latestTag = cached.tagName,
                dismissedAtMs = prefs.lastUpdateDismissedAtMs,
                nowMs = nowMs,
            )
            _state.value = AppUpdateUiState(
                checking = false,
                status = if (cached != null) UpdateCheckStatus.UPDATE_AVAILABLE else UpdateCheckStatus.UP_TO_DATE,
                latestUpdate = cached,
                showBanner = shouldShow,
            )
            return
        }

        _state.value = _state.value.copy(
            checking = true,
            status = UpdateCheckStatus.CHECKING,
        )

        val fetchedBody = fetchLatestReleaseJson()
        if (fetchedBody == null) {
            val shouldShow = cached != null && AppUpdateChecker.shouldShowPrompt(
                currentVersion = currentVersion,
                latestTag = cached.tagName,
                dismissedAtMs = prefs.lastUpdateDismissedAtMs,
                nowMs = nowMs,
            )
            _state.value = AppUpdateUiState(
                checking = false,
                status = if (force) UpdateCheckStatus.FAILED else UpdateCheckStatus.IDLE,
                latestUpdate = cached,
                showBanner = shouldShow,
            )
            return
        }

        val parsed = AppUpdateChecker.parseReleaseJson(fetchedBody, currentVersion)
        if (parsed != null) {
            prefsRepository.saveUpdateCheckResult(
                checkedAtMs = nowMs,
                tag = parsed.tagName,
                url = parsed.downloadUrl,
                notes = parsed.notes,
            )
            val shouldShow = force || AppUpdateChecker.shouldShowPrompt(
                currentVersion = currentVersion,
                latestTag = parsed.tagName,
                dismissedAtMs = prefs.lastUpdateDismissedAtMs,
                nowMs = nowMs,
            )
            _state.value = AppUpdateUiState(
                checking = false,
                status = UpdateCheckStatus.UPDATE_AVAILABLE,
                latestUpdate = parsed,
                showBanner = shouldShow,
            )
        } else {
            prefsRepository.saveUpdateCheckResult(
                checkedAtMs = nowMs,
                tag = "",
                url = "",
                notes = "",
            )
            _state.value = AppUpdateUiState(
                checking = false,
                status = UpdateCheckStatus.UP_TO_DATE,
                latestUpdate = null,
                showBanner = false,
            )
        }
    }

    fun dismissForWeek() {
        val nowMs = System.currentTimeMillis()
        _state.value = _state.value.copy(showBanner = false)
        scope.launch {
            prefsRepository.snoozeUpdatePrompt(nowMs)
        }
    }

    fun openDownload(url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private suspend fun fetchLatestReleaseJson(): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(AppUpdateChecker.LATEST_RELEASE_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "${if (BuildConfig.IS_MOBILE) "FreeMovie" else "FreeMovieTV"}/${BuildConfig.VERSION_NAME}")
            .build()
        runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.string()
            }
        }.getOrNull()
    }
}
