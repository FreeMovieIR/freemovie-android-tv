package ir.freemovie.tv.remote

import android.content.Context
import android.os.Build
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.TitleDao
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.remote.RemoteSyncMerger.toEntity
import ir.freemovie.tv.remote.RemoteSyncMerger.toSyncDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PairedTvInfo(
    val host: String,
    val port: Int,
    val token: String,
    val tvName: String,
)

data class TvSyncSummary(
    val progressCount: Int = 0,
    val myListCount: Int = 0,
    val syncedAtMs: Long = 0L,
)

data class TvConnectionState(
    val pairedTv: PairedTvInfo? = null,
    val isConnected: Boolean = false,
    val isPairing: Boolean = false,
    val isSyncing: Boolean = false,
    val lastError: String? = null,
    val noticeMessage: String? = null,
    val tvState: RemoteStateResponse = RemoteStateResponse(),
    val lastSync: TvSyncSummary? = null,
)

class TvConnectManager(
    context: Context,
    private val watchProgressDao: WatchProgressDao,
    private val myListDao: MyListDao,
    private val titleDao: TitleDao,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val client = TvConnectClient()
    private val discoverer = TvNsdDiscoverer(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    val discoveredDevices: StateFlow<List<DiscoveredTv>> = discoverer.devices
    val isScanning: StateFlow<Boolean> = discoverer.isScanning

    private val _state = MutableStateFlow(TvConnectionState(pairedTv = loadSavedTv()))
    val state: StateFlow<TvConnectionState> = _state.asStateFlow()

    init {
        if (_state.value.pairedTv != null) {
            startPolling()
        }
    }

    fun startDiscovery() {
        discoverer.start()
    }

    fun stopDiscovery() {
        discoverer.stop()
    }

    fun clearMessages() {
        _state.value = _state.value.copy(lastError = null, noticeMessage = null)
    }

    fun pair(hostInput: String, portInput: Int, pin: String, onResult: (Boolean, String?) -> Unit = { _, _ -> }) {
        val parsed = TvConnectClient.parseHostAndPort(hostInput, portInput)
        if (parsed == null) {
            val msg = "آدرس IP تلویزیون معتبر نیست."
            _state.value = _state.value.copy(lastError = msg)
            onResult(false, msg)
            return
        }
        val cleanPin = pin.trim().filter { it.isDigit() }
        if (cleanPin.length != 6) {
            val msg = "کد اتصال باید ۶ رقم باشد."
            _state.value = _state.value.copy(lastError = msg)
            onResult(false, msg)
            return
        }
        val (host, port) = parsed
        _state.value = _state.value.copy(isPairing = true, lastError = null, noticeMessage = null)
        scope.launch {
            val deviceName = Build.MODEL?.trim().takeIf { !it.isNullOrBlank() } ?: "FreeMovie Mobile"
            val res = client.pair(host, port, cleanPin, deviceName)
            if (res.ok && res.data?.ok == true && res.data.token.isNotBlank()) {
                val info = PairedTvInfo(
                    host = host,
                    port = port,
                    token = res.data.token,
                    tvName = res.data.tvName.ifBlank { "FreeMovie TV" },
                )
                saveTv(info)
                _state.value = _state.value.copy(
                    pairedTv = info,
                    isConnected = true,
                    isPairing = false,
                    lastError = null,
                    noticeMessage = "با موفقیت به ${info.tvName} متصل شدید.",
                )
                refreshStateOnce()
                startPolling()
                // Run initial silent sync after pairing so both devices match immediately
                syncNow(silent = true)
                withContext(Dispatchers.Main) { onResult(true, null) }
            } else {
                val msg = when (res.error) {
                    "invalid_pin" -> "کد ۶ رقمی اشتباه است."
                    "too_many_attempts" -> "تلاش ناموفق زیاد بود. چند لحظه صبر کنید."
                    "network_error" -> "ارتباط با تلویزیون برقرار نشد. یکسان بودن وای‌فای را بررسی کنید."
                    else -> "اتصال انجام نشد."
                }
                _state.value = _state.value.copy(isPairing = false, lastError = msg)
                withContext(Dispatchers.Main) { onResult(false, msg) }
            }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        prefs.edit().clear().apply()
        _state.value = TvConnectionState()
    }

    fun reconnectNow() {
        if (_state.value.pairedTv == null) return
        scope.launch {
            refreshStateOnce()
        }
        startPolling()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive && _state.value.pairedTv != null) {
                refreshStateOnce()
                val interval = if (_state.value.tvState.nowPlaying.active) 1_500L else 4_500L
                delay(interval)
            }
        }
    }

    private fun refreshStateOnce() {
        val tv = _state.value.pairedTv ?: return
        val res = client.fetchState(tv.host, tv.port, tv.token)
        if (res.ok && res.data != null) {
            _state.value = _state.value.copy(
                isConnected = true,
                tvState = res.data,
            )
        } else if (res.statusCode == 401) {
            _state.value = _state.value.copy(
                isConnected = false,
                lastError = "اتصال منقضی شده است. دوباره با کد جدید متصل شوید.",
            )
            pollJob?.cancel()
        } else {
            _state.value = _state.value.copy(isConnected = false)
        }
    }

    fun sendDpad(key: String) = runWithTv { tv ->
        client.sendDpad(tv.host, tv.port, tv.token, key)
    }

    fun navigateTv(route: String) = runWithTv { tv ->
        client.navigate(tv.host, tv.port, tv.token, route)
        refreshStateOnce()
    }

    fun sendText(text: String, submit: Boolean = false, keyAction: String? = null) = runWithTv { tv ->
        client.sendText(tv.host, tv.port, tv.token, text, submit, keyAction)
    }

    fun sendPlayback(request: RemotePlaybackRequest) = runWithTv { tv ->
        client.sendPlayback(tv.host, tv.port, tv.token, request)
        delay(250)
        refreshStateOnce()
    }

    fun castToTv(
        type: String,
        tmdbId: Int,
        title: String,
        url: String,
        season: Int? = null,
        episode: Int? = null,
        startPositionMs: Long = 0L,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val tv = _state.value.pairedTv ?: run {
            onComplete(false)
            return
        }
        scope.launch {
            val res = client.cast(
                tv.host,
                tv.port,
                tv.token,
                RemoteCastRequest(
                    type = type,
                    tmdbId = tmdbId,
                    title = title,
                    url = url,
                    season = season,
                    episode = episode,
                    startPositionMs = startPositionMs.coerceAtLeast(0L),
                ),
            )
            if (res.ok) {
                _state.value = _state.value.copy(
                    noticeMessage = "در حال پخش روی ${tv.tvName}…",
                    lastError = null,
                )
                delay(400)
                refreshStateOnce()
            } else {
                _state.value = _state.value.copy(lastError = "ارسال به تلویزیون انجام نشد.")
            }
            withContext(Dispatchers.Main) { onComplete(res.ok) }
        }
    }

    fun addToQueue(item: RemoteQueueItemDto, onComplete: (Boolean) -> Unit = {}) {
        val tv = _state.value.pairedTv ?: run {
            onComplete(false)
            return
        }
        scope.launch {
            val res = client.modifyQueue(
                tv.host,
                tv.port,
                tv.token,
                RemoteQueueModifyRequest(action = "add", item = item),
            )
            if (res.ok && res.data != null) {
                _state.value = _state.value.copy(
                    tvState = _state.value.tvState.copy(queue = res.data.items),
                    noticeMessage = "«${item.title}» به صف پخش تلویزیون اضافه شد.",
                )
            }
            withContext(Dispatchers.Main) { onComplete(res.ok) }
        }
    }

    fun modifyQueue(action: String, id: String = "") = runWithTv { tv ->
        val res = client.modifyQueue(
            tv.host,
            tv.port,
            tv.token,
            RemoteQueueModifyRequest(action = action, id = id),
        )
        if (res.ok && res.data != null) {
            _state.value = _state.value.copy(
                tvState = _state.value.tvState.copy(queue = res.data.items),
            )
        }
    }

    fun pullNowPlayingToPhone(onReady: (titleId: String, title: String, url: String, season: Int?, episode: Int?, positionMs: Long) -> Unit) {
        val np = _state.value.tvState.nowPlaying
        if (!np.active || np.url.isBlank()) return
        scope.launch {
            _state.value.pairedTv?.let { tv ->
                client.sendPlayback(tv.host, tv.port, tv.token, RemotePlaybackRequest(action = "pause"))
            }
            withContext(Dispatchers.Main) {
                onReady(
                    np.titleId.ifBlank { "remote:${np.url.hashCode()}" },
                    np.title.ifBlank { "فیری مووی" },
                    np.url,
                    np.season,
                    np.episode,
                    np.positionMs.coerceAtLeast(0L),
                )
            }
        }
    }

    fun syncNow(silent: Boolean = false) {
        val tv = _state.value.pairedTv ?: return
        if (_state.value.isSyncing) return
        scope.launch {
            _state.value = _state.value.copy(isSyncing = true, lastError = if (silent) _state.value.lastError else null)
            val result = runCatching {
                val localProgress = watchProgressDao.observeAll().first().map { it.toSyncDto() }
                val localMyList = myListDao.observeAll().first().map { it.toSyncDto() }
                val localTitleIds = (localProgress.map { it.titleId } + localMyList.map { it.titleId })
                    .mapNotNull { it.split(":").getOrNull(1)?.toIntOrNull() }
                    .distinct()
                val localTitles = localTitleIds.mapNotNull { titleDao.getById(it)?.toSyncDto() }

                val res = client.syncMerge(
                    tv.host,
                    tv.port,
                    tv.token,
                    RemoteSyncMergeRequest(
                        progress = localProgress,
                        myList = localMyList,
                        titles = localTitles,
                    ),
                )
                if (res.ok && res.data?.ok == true) {
                    val snapshot = res.data
                    val safeTitles = snapshot.titles.filter { it.tmdbId > 0 && it.title.isNotBlank() }
                    if (safeTitles.isNotEmpty()) {
                        titleDao.upsertAll(safeTitles.map { it.toEntity() })
                    }
                    for (p in snapshot.progress) {
                        watchProgressDao.upsert(p.toEntity())
                    }
                    for (m in snapshot.myList) {
                        myListDao.add(m.toEntity())
                    }
                    val summary = TvSyncSummary(
                        progressCount = snapshot.progress.size,
                        myListCount = snapshot.myList.size,
                        syncedAtMs = System.currentTimeMillis(),
                    )
                    _state.value = _state.value.copy(
                        isSyncing = false,
                        isConnected = true,
                        lastSync = summary,
                        noticeMessage = if (silent) _state.value.noticeMessage else "همگام‌سازی انجام شد (${summary.progressCount} ادامه تماشا، ${summary.myListCount} لیست من).",
                    )
                } else {
                    _state.value = _state.value.copy(
                        isSyncing = false,
                        lastError = if (silent) _state.value.lastError else "همگام‌سازی با تلویزیون انجام نشد.",
                    )
                }
            }
            if (result.isFailure) {
                _state.value = _state.value.copy(
                    isSyncing = false,
                    lastError = if (silent) _state.value.lastError else "خطا در همگام‌سازی.",
                )
            }
        }
    }

    private fun runWithTv(block: suspend (PairedTvInfo) -> Unit) {
        val tv = _state.value.pairedTv ?: return
        scope.launch { block(tv) }
    }

    private fun saveTv(info: PairedTvInfo) {
        prefs.edit()
            .putString(KEY_HOST, info.host)
            .putInt(KEY_PORT, info.port)
            .putString(KEY_TOKEN, info.token)
            .putString(KEY_NAME, info.tvName)
            .apply()
    }

    private fun loadSavedTv(): PairedTvInfo? {
        val host = prefs.getString(KEY_HOST, null)?.takeIf { it.isNotBlank() } ?: return null
        val token = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val port = prefs.getInt(KEY_PORT, RemoteServer.DEFAULT_PORT)
        val name = prefs.getString(KEY_NAME, "FreeMovie TV").orEmpty().ifBlank { "FreeMovie TV" }
        return PairedTvInfo(host = host, port = port, token = token, tvName = name)
    }

    companion object {
        private const val PREFS_NAME = "freemovie_tv_connect"
        private const val KEY_HOST = "host"
        private const val KEY_PORT = "port"
        private const val KEY_TOKEN = "token"
        private const val KEY_NAME = "tv_name"
    }
}
