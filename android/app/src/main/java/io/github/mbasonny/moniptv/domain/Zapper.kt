package io.github.mbasonny.moniptv.domain

/** Position dans la liste de chaînes (bouclage aux extrémités) et nouveaux essais limités en cas d'erreur. */
class Zapper(private val size: Int, start: Int) {
    var index: Int = if (start in 0 until size) start else 0
        private set
    private var retries = 0

    fun next(): Int = move(1)
    fun previous(): Int = move(-1)

    /** true = réessayer la même chaîne ; false = abandonner (afficher « indisponible »). */
    fun onError(): Boolean = if (retries < MAX_RETRIES) { retries++; true } else false

    fun onPlaying() { retries = 0 }

    private fun move(step: Int): Int {
        if (size > 0) index = ((index + step) % size + size) % size
        retries = 0
        return index
    }

    companion object { const val MAX_RETRIES = 1 }
}
