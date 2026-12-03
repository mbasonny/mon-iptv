package io.github.mbasonny.moniptv.domain

import io.github.mbasonny.moniptv.data.Channel

/** Favoris et récents : remplace le lien enregistré par le lien du jour de la même chaîne. */
object ChannelResolver {
    fun refresh(saved: List<Channel>, current: List<Channel>): List<Channel> {
        if (current.isEmpty()) return saved
        val byKey = current.associateBy { it.key }
        return saved.map { s -> byKey[s.key] ?: s }
    }
}
