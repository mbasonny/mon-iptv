package io.github.mbasonny.moniptv.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Channel(
    val name: String,
    val url: String,
    val logo: String? = null,
    val group: String = "Autres",
    val tvgId: String? = null,
    val country: String? = null,
    val userAgent: String? = null,
    val referrer: String? = null,
) {
    val id: String get() = url

    /** Identité stable de la chaîne (le lien du flux peut changer d'un jour à l'autre). */
    val key: String get() = tvgId ?: name.substringBefore(" (").trim().lowercase()
}

@Serializable
data class PlaylistInfo(
    val file: String,
    val title: String,
    val description: String = "",
    val count: Int = 0,
    val url: String,
)

@Serializable
data class PlaylistIndex(val updated: String = "", val playlists: List<PlaylistInfo> = emptyList())

@Serializable
data class Subscription(
    val name: String,
    val includes: String = "",
    val where: String = "",
    val how: String = "",
    val url: String,
    @SerialName("app_name") val appName: String? = null,
    @SerialName("app_package") val appPackage: String? = null,
)
