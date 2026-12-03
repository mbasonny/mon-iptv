package io.github.mbasonny.moniptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mbasonny.moniptv.Services

@Composable
fun HomeScreen(open: (Screen) -> Unit) {
    val services = Services.get(LocalContext.current)
    var playlists by remember { mutableStateOf(services.repo.cachedIndex() ?: emptyList()) }
    var offline by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(playlists.isEmpty()) }
    val favorites by services.prefs.favorites.collectAsState(initial = emptyList())
    val recents by services.prefs.recents.collectAsState(initial = emptyList())
    val first = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        services.repo.refreshIndex()
            .onSuccess { playlists = it; offline = false }
            .onFailure { offline = true }
        loading = false
    }
    LaunchedEffect(playlists.isNotEmpty()) { if (playlists.isNotEmpty()) runCatching { first.requestFocus() } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(190.dp),
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row {
                    Text("Mon ", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("IPTV", color = Accent, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    when {
                        offline && playlists.isNotEmpty() -> "Hors ligne : dernière liste enregistrée"
                        offline -> "Pas de connexion. Vérifie le Wi-Fi puis rouvre l'appli."
                        loading -> "Chargement…"
                        else -> "Chaînes gratuites, vérifiées chaque jour"
                    },
                    color = if (offline) Accent else Mute, fontSize = 14.sp,
                )
            }
        }
        if (favorites.isNotEmpty() || recents.isNotEmpty()) {
            if (favorites.isNotEmpty()) item {
                Tile("★ Favoris", "${favorites.size} chaîne(s)", Brand) { open(Screen.Channels(null, Special.FAVORITES)) }
            }
            if (recents.isNotEmpty()) item {
                Tile("Récents", "${recents.size} chaîne(s)", Brand) { open(Screen.Channels(null, Special.RECENTS)) }
            }
        }
        items(playlists, key = { it.file }) { p ->
            val mod = if (p == playlists.first()) Modifier.focusRequester(first) else Modifier
            Tile(p.title, "${p.count} chaînes", Panel, mod) { open(Screen.Channels(p)) }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Text("Plus", color = Mute, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp)) }
        item {
            Tile("Abonnements officiels", "Canal+ Afrique, beIN, DStv…", Color(0xFF3A2A06)) { open(Screen.Subscriptions) }
        }
        item {
            Tile("À propos", "Gratuit, open source, sans pub", Panel) { open(Screen.About) }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(CREDIT, color = Mute, fontSize = 13.sp, modifier = Modifier.padding(top = 18.dp))
        }
    }
}

@Composable
private fun Tile(title: String, subtitle: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .focusBorder()
            .fillMaxWidth()
            .height(104.dp)
            .background(color, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = Mute, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
