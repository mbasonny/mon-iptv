package io.github.mbasonny.moniptv.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import io.github.mbasonny.moniptv.domain.Source

/** Favoris et chaînes récentes, gardés sur l'appareil. */
class UserPrefs(private val store: DataStore<Preferences>) {
    private val json = Json { ignoreUnknownKeys = true }
    private val ser = ListSerializer(Channel.serializer())
    private val favKey = stringPreferencesKey("favorites")
    private val recKey = stringPreferencesKey("recents")

    val favorites: Flow<List<Channel>> = store.data.map { decode(it[favKey]) }
    val recents: Flow<List<Channel>> = store.data.map { decode(it[recKey]) }

    suspend fun toggleFavorite(c: Channel) = update(favKey) { list ->
        if (list.any { it.key == c.key }) list.filterNot { it.key == c.key } else list + c
    }

    suspend fun addRecent(c: Channel) = update(recKey) { list ->
        (listOf(c) + list.filterNot { it.key == c.key }).take(MAX_RECENTS)
    }

    private suspend fun update(key: Preferences.Key<String>, f: (List<Channel>) -> List<Channel>) {
        store.edit { it[key] = json.encodeToString(ser, f(decode(it[key]))) }
    }

    private fun decode(s: String?): List<Channel> =
        s?.let { runCatching { json.decodeFromString(ser, it) }.getOrNull() } ?: emptyList()

    private val sourceKey = stringPreferencesKey("source")

    /** Source choisie dans Réglages ; gardée jusqu'à « Réinitialiser ». */
    val source: Flow<Source> = store.data.map { Source.decode(it[sourceKey]) }
    suspend fun setSource(s: Source) { store.edit { it[sourceKey] = Source.encode(s) } }
    suspend fun resetSettings() { store.edit { it.remove(sourceKey) } }

    companion object { const val MAX_RECENTS = 20 }
}
