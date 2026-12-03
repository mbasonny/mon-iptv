package io.github.mbasonny.moniptv.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import io.github.mbasonny.moniptv.data.PlaylistInfo

/** Écrans de l'appli. Navigation simple par pile : Retour dépile. */
sealed interface Screen {
    data object Home : Screen
    data class Channels(val playlist: PlaylistInfo?, val special: Special? = null) : Screen
    data object Subscriptions : Screen
    data object About : Screen
}

enum class Special(val title: String) { FAVORITES("Favoris"), RECENTS("Récents") }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Panel)) {
                val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
                val current by remember { androidx.compose.runtime.derivedStateOf { stack.last() } }
                BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }
                val open: (Screen) -> Unit = { stack.add(it) }
                when (val s = current) {
                    Screen.Home -> HomeScreen(open)
                    is Screen.Channels -> ChannelsScreen(s.playlist, s.special)
                    Screen.Subscriptions -> SubscriptionsScreen()
                    Screen.About -> AboutScreen()
                }
            }
        }
    }
}
