package io.github.mbasonny.moniptv.ui

import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.mbasonny.moniptv.PlayQueue
import io.github.mbasonny.moniptv.Services
import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.data.PlaylistInfo
import io.github.mbasonny.moniptv.domain.ChannelFilter
import io.github.mbasonny.moniptv.domain.ChannelResolver
import androidx.compose.runtime.produceState
import io.github.mbasonny.moniptv.player.PlayerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelsScreen(playlist: PlaylistInfo?, special: Special?) {
    val context = LocalContext.current
    val services = Services.get(context)
    val scope = rememberCoroutineScope()
    val favorites by services.prefs.favorites.collectAsState(initial = emptyList())
    val recents by services.prefs.recents.collectAsState(initial = emptyList())
    var loaded by remember { mutableStateOf<List<Channel>?>(null) }
    var error by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val firstCard = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    BackHandler(enabled = searching) { searching = false; keyboard?.hide() }

    if (playlist != null) LaunchedEffect(playlist.file) {
        loaded = withContext(Dispatchers.Default) { services.repo.cachedChannels(playlist.file) }
        services.repo.refreshChannels(playlist.file).onSuccess { loaded = it }.onFailure { error = loaded == null }
    }
    // Favoris et récents : on reprend le lien du jour dans la liste complète (le lien d'un flux change parfois).
    var today by remember { mutableStateOf<List<Channel>>(emptyList()) }
    if (special != null) LaunchedEffect(Unit) {
        today = withContext(Dispatchers.Default) { services.repo.cachedChannels("tout.m3u") } ?: emptyList()
    }
    val all = when (special) {
        Special.FAVORITES -> remember(favorites, today) { ChannelResolver.refresh(favorites, today) }
        Special.RECENTS -> remember(recents, today) { ChannelResolver.refresh(recents, today) }
        null -> loaded ?: emptyList()
    }
    val index by produceState<ChannelFilter.Index?>(null, all) { value = withContext(Dispatchers.Default) { ChannelFilter.Index(all) } }
    val groups by produceState(emptyList<String>(), all) { value = withContext(Dispatchers.Default) { ChannelFilter.groups(all) } }
    val shown by produceState(emptyList<Channel>(), index, query, group) {
        value = index?.let { idx -> withContext(Dispatchers.Default) { idx.search(query, group) } } ?: emptyList()
    }
    val favKeys = remember(favorites) { favorites.map { it.key }.toSet() }
    val title = playlist?.title ?: special?.title ?: ""
    var focusedOnce by remember { mutableStateOf(false) }
    LaunchedEffect(shown.isNotEmpty()) {
        if (shown.isNotEmpty() && !focusedOnce) { focusedOnce = true; runCatching { firstCard.requestFocus() } }
    }

    Column(Modifier.fillMaxSize().background(Bg).padding(horizontal = 28.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${shown.size} chaînes", color = Mute, fontSize = 14.sp)
        }
        // Sur télé, un champ de texte qui prend le focus ouvre le clavier et bloque la télécommande :
        // la recherche ne s'ouvre que sur demande.
        if (searching) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Nom de la chaîne") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); focus.moveFocus(FocusDirection.Down) }),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).focusRequester(searchFocus).focusBorder(6),
            )
            LaunchedEffect(Unit) { runCatching { searchFocus.requestFocus() } }
        } else {
            Text(
                if (query.isBlank()) "🔍  Rechercher une chaîne" else "🔍  « $query »",
                color = Mute, fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).focusBorder(8)
                    .background(Panel, RoundedCornerShape(8.dp)).clickable { searching = true }.padding(14.dp),
            )
        }
        if (groups.size > 1) LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 10.dp),
        ) {
            item { FilterChip(selected = group == null, onClick = { group = null }, label = { Text("Tout") }, modifier = Modifier.focusBorder(8)) }
            items(groups) { g ->
                FilterChip(selected = group == g, onClick = { group = if (group == g) null else g }, label = { Text(g) }, modifier = Modifier.focusBorder(8))
            }
        }
        when {
            playlist != null && loaded == null && !error -> Text("Chargement des chaînes…", color = Mute)
            error -> Text("Impossible de charger la liste. Vérifie la connexion.", color = Accent)
            shown.isEmpty() -> Text(
                if (special == Special.FAVORITES) "Aucun favori. Appui long (ou touche Menu) sur une chaîne pour l'ajouter."
                else "Aucune chaîne.", color = Mute,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(170.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 6.dp),
        ) {
            itemsIndexed(shown, key = { _, c -> c.id }) { i, c ->
                val toggle = { scope.launch { services.prefs.toggleFavorite(c) }; Unit }
                ChannelCard(
                    c, c.key in favKeys, if (i == 0) Modifier.focusRequester(firstCard) else Modifier,
                    onClick = { PlayQueue.channels = shown; PlayerActivity.start(context, i) },
                    onLongClick = toggle,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelCard(c: Channel, favorite: Boolean, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(
        modifier
            .focusBorder()
            .onPreviewKeyEvent {
                val k = it.nativeKeyEvent
                if (k.action == KeyEvent.ACTION_UP && k.keyCode == KeyEvent.KEYCODE_MENU) { onLongClick(); true } else false
            }
            .background(Panel, RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(70.dp).background(Color(0xFF1A2540), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            if (c.logo != null) AsyncImage(model = c.logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(width = 120.dp, height = 60.dp))
            else Text(c.name.take(2).uppercase(), color = Mute, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (favorite) Text("★", color = Accent, fontSize = 18.sp, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
        }
        Text(c.name, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(c.group, color = Mute, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
