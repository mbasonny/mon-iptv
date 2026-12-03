package io.github.mbasonny.moniptv

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.data.PlaylistRepository
import io.github.mbasonny.moniptv.data.UserPrefs
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

private val Context.prefsStore by preferencesDataStore("prefs")

/** Objets partagés par les écrans (un seul client HTTP, un seul cache). */
class Services private constructor(context: Context) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(Config.CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        .readTimeout(Config.READ_TIMEOUT_S, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    val repo = PlaylistRepository(http, File(context.filesDir, "playlists"), Config.BASE_URL)
    val prefs = UserPrefs(context.applicationContext.prefsStore)

    companion object {
        @Volatile private var instance: Services? = null
        fun get(context: Context): Services =
            instance ?: synchronized(this) { instance ?: Services(context.applicationContext).also { instance = it } }
    }
}

/** Liste en cours de lecture, partagée entre la grille et le lecteur (trop grosse pour un Intent). */
object PlayQueue {
    var channels: List<Channel> = emptyList()
}
