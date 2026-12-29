package ir.freemovie.tv.remote

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface RemoteUiEvent {
    data class Dpad(val key: String) : RemoteUiEvent
    data class Navigate(val route: String) : RemoteUiEvent
    data class TextInput(val text: String, val submit: Boolean, val keyAction: String? = null) : RemoteUiEvent
    data class Playback(val request: RemotePlaybackRequest) : RemoteUiEvent
    data class Cast(val request: RemoteCastRequest) : RemoteUiEvent
    data class SubtitleUpload(val name: String, val content: String, val slot: String) : RemoteUiEvent
}

data class RemoteServerStatus(
    val running: Boolean = false,
    val ipAddress: String = "",
    val port: Int = RemoteServer.DEFAULT_PORT,
    val pin: String = "",
    val pairedCount: Int = 0,
    val tvName: String = "FreeMovie TV",
)

object RemoteCommandBus {
    private val _events = MutableSharedFlow<RemoteUiEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<RemoteUiEvent> = _events.asSharedFlow()

    private val _currentRoute = MutableStateFlow("home")
    val currentRoute: StateFlow<String> = _currentRoute.asStateFlow()

    private val _nowPlaying = MutableStateFlow(RemoteNowPlaying())
    val nowPlaying: StateFlow<RemoteNowPlaying> = _nowPlaying.asStateFlow()

    private val _queue = MutableStateFlow<List<RemoteQueueItemDto>>(emptyList())
    val queue: StateFlow<List<RemoteQueueItemDto>> = _queue.asStateFlow()

    private val _status = MutableStateFlow(RemoteServerStatus())
    val status: StateFlow<RemoteServerStatus> = _status.asStateFlow()

    fun emit(event: RemoteUiEvent): Boolean = _events.tryEmit(event)

    fun updateRoute(route: String) {
        _currentRoute.value = route
    }

    fun updateNowPlaying(state: RemoteNowPlaying) {
        _nowPlaying.value = state
    }

    fun clearNowPlaying() {
        _nowPlaying.value = RemoteNowPlaying()
    }

    fun updateStatus(status: RemoteServerStatus) {
        _status.value = status
    }

    fun addToQueue(item: RemoteQueueItemDto) {
        val current = _queue.value.filterNot { it.id == item.id }
        _queue.value = current + item
    }

    fun removeFromQueue(id: String) {
        _queue.value = _queue.value.filterNot { it.id == id }
    }

    fun clearQueue() {
        _queue.value = emptyList()
    }

    fun popNextQueueItem(): RemoteQueueItemDto? {
        val list = _queue.value
        if (list.isEmpty()) return null
        val first = list.first()
        _queue.value = list.drop(1)
        return first
    }
}
