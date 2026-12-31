package ir.freemovie.tv.core.model

import kotlinx.serialization.Serializable

@Serializable
data class StremioAddon(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val description: String = "",
    val manifestUrl: String,
    val baseUrl: String,
    val resources: List<String> = emptyList(),
    val types: List<String> = emptyList(),
    val enabled: Boolean = true,
)

@Serializable
data class StremioStream(
    val url: String? = null,
    val infoHash: String? = null,
    val externalUrl: String? = null,
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val addonName: String? = null,
) {
    val displayLabel: String
        get() = listOfNotNull(
            name?.takeIf { it.isNotBlank() },
            title?.takeIf { it.isNotBlank() } ?: description?.takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifBlank { addonName ?: "Stream" }

    val isDirectPlayable: Boolean
        get() = !url.isNullOrBlank() && (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))
}

@Serializable
data class StremioSubtitle(
    val id: String = "",
    val url: String,
    val lang: String = "eng",
    val addonName: String? = null,
)

@Serializable
data class StremioLibraryItem(
    val id: String,
    val name: String,
    val type: String,
    val poster: String? = null,
    val year: String? = null,
    val removed: Boolean = false,
    val temp: Boolean = false,
    val ctime: String? = null,
    val mtime: String? = null,
)
