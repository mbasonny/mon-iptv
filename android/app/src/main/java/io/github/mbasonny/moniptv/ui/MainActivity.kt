package io.github.mbasonny.moniptv.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mbasonny.moniptv.Services
import io.github.mbasonny.moniptv.data.PlaylistInfo
import io.github.mbasonny.moniptv.domain.Source

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Accueil", Icons.Rounded.Home),
    TV("TV", Icons.Rounded.LiveTv),
    SETTINGS("Réglages", Icons.Rounded.Settings),
    ABOUT("À propos", Icons.Rounded.Info),
}

/** État partagé entre les onglets : catalogue des listes, source choisie, état du réseau. */
class AppState(val playlists: List<PlaylistInfo>, val source: Source, val net: NetState) {
    fun sourceTitle(): String = when (val s = source) {
        is Source.Playlist -> playlists.firstOrNull { it.file == s.file }?.title ?: "Toutes les chaînes"
        is Source.CustomUrl -> "Ma liste IPTV"
    }
    fun sourceCount(): Int? = (source as? Source.Playlist)?.let { s -> playlists.firstOrNull { it.file == s.file }?.count }
}

enum class NetState { OK, LOADING, NO_INTERNET, SERVER_DOWN }

fun hasInternet(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AutereTheme { AppShell() } }
    }
}

@Composable
fun AppShell() {
    val context = LocalContext.current
    val services = Services.get(context)
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var playlists by remember { mutableStateOf(services.repo.cachedIndex() ?: emptyList()) }
    var net by remember { mutableStateOf(NetState.LOADING) }
    var reload by remember { mutableIntStateOf(0) }
    val source by services.prefs.source.collectAsState(initial = Source.DEFAULT)

    LaunchedEffect(reload) {
        net = NetState.LOADING
        services.repo.refreshIndex()
            .onSuccess { playlists = it; net = NetState.OK }
            .onFailure { net = if (hasInternet(context)) NetState.SERVER_DOWN else NetState.NO_INTERNET }
    }
    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }
    val state = AppState(playlists, source, net)

    Scaffold(
        containerColor = Bg,
        topBar = { HeaderBar(state, onRetry = { reload++ }) },
        bottomBar = {
            Column {
                TabsBar(tab) { tab = it }
                FooterBar()
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.HOME -> HomeTab(state, onWatch = { tab = Tab.TV }, onSettings = { tab = Tab.SETTINGS })
                Tab.TV -> TvTab(state)
                Tab.SETTINGS -> SettingsTab(state)
                Tab.ABOUT -> AboutTab()
            }
        }
    }
}

@Composable
private fun HeaderBar(state: AppState, onRetry: () -> Unit) {
    Column(Modifier.background(Surface1)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AtvLogo(34.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(APP_NAME, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text("Télévision gratuite du monde entier", color = Mute, fontSize = 12.sp)
            }
            NetBadge(state.net, onRetry)
        }
        HorizontalDivider(color = Line)
    }
}

@Composable
private fun NetBadge(net: NetState, onRetry: () -> Unit) {
    val (label, color) = when (net) {
        NetState.OK -> "En ligne" to Ok
        NetState.LOADING -> "Connexion…" to Mute
        NetState.NO_INTERNET -> "Pas d'Internet" to Accent2
        NetState.SERVER_DOWN -> "Serveur injoignable" to Accent
    }
    val clickable = net == NetState.NO_INTERNET || net == NetState.SERVER_DOWN
    Row(
        Modifier.then(if (clickable) Modifier.focusBorder(20) else Modifier)
            .background(Surface2, RoundedCornerShape(20.dp))
            .then(if (clickable) Modifier.clickableNoRipple(onRetry) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(4.dp)))
        Spacer(Modifier.width(8.dp))
        Text(if (clickable) "$label · Réessayer" else label, color = Ink, fontSize = 12.sp)
    }
}

@Composable
private fun TabsBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(Modifier.background(Surface1)) {
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
            Tab.entries.forEach { t ->
                val on = t == selected
                Column(
                    Modifier.weight(1f).padding(horizontal = 4.dp).focusBorder(16)
                        .clickableNoRipple { onSelect(t) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.background(if (on) Accent else Color.Transparent, RoundedCornerShape(16.dp))
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                    ) { Icon(t.icon, contentDescription = t.label, tint = if (on) Color.Black else Mute, modifier = Modifier.size(22.dp)) }
                    Text(t.label, color = if (on) Accent else Mute, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun FooterBar() {
    Row(
        Modifier.fillMaxWidth().background(Bg).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(CREDIT, color = Mute, fontSize = 11.sp)
    }
    Spacer(Modifier.height(0.dp))
}
