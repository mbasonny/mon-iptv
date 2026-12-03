package io.github.mbasonny.moniptv.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.mbasonny.moniptv.PlayQueue
import io.github.mbasonny.moniptv.Services
import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.domain.ChannelFilter
import io.github.mbasonny.moniptv.domain.ChannelResolver
import io.github.mbasonny.moniptv.domain.Source
import io.github.mbasonny.moniptv.player.PlayerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val FAV = "★ Favoris"
private const val RECENT = "Récents"
private const val ALL = "Toutes"

@Composable
fun TvTab(state: AppState) {
    val context = LocalContext.current
    val services = Services.get(context)
    val scope = rememberCoroutineScope()
    val favorites by services.prefs.favorites.collectAsState(initial = emptyList())
    val recents by services.prefs.recents.collectAsState(initial = emptyList())

    // Chargement de la source choisie dans Réglages : copie locale d'abord, puis mise à jour.
    var channels by remember(state.source) { mutableStateOf<List<Channel>?>(null) }
    var failed by remember(state.source) { mutableStateOf(false) }
    LaunchedEffect(state.source) {
        val src = state.source
        channels = withContext(Dispatchers.Default) {
            when (src) { is Source.Playlist -> services.repo.cachedChannels(src.file); is Source.CustomUrl -> services.repo.cachedUrl(src.url) }
        }
        val fresh = when (src) { is Source.Playlist -> services.repo.refreshChannels(src.file); is Source.CustomUrl -> services.repo.refreshUrl(src.url) }
        fresh.onSuccess { channels = it }.onFailure { failed = channels == null }
    }

    val all = channels ?: emptyList()
    val favs = remember(favorites, all) { ChannelResolver.refresh(favorites, all) }
    val recs = remember(recents, all) { ChannelResolver.refresh(recents, all) }
    val groups by produceState(emptyList<Pair<String, Int>>(), all) {
        value = withContext(Dispatchers.Default) { ChannelFilter.grouped(all).map { it.first to it.second.size } }
    }
    var category by remember(state.source) { mutableStateOf(ALL) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val base = when (category) { FAV -> favs; RECENT -> recs; else -> all }
    val index by produceState<ChannelFilter.Index?>(null, base) { value = withContext(Dispatchers.Default) { ChannelFilter.Index(base) } }
    val shown by produceState(emptyList<Channel>(), index, query, category) {
        val g = category.takeIf { it != ALL && it != FAV && it != RECENT }
        value = index?.let { idx -> withContext(Dispatchers.Default) { idx.search(query, g) } } ?: emptyList()
    }
    val favKeys = remember(favorites) { favorites.map { it.key }.toSet() }
    val cats = buildList {
        add(ALL to all.size)
        if (favorites.isNotEmpty()) add(FAV to favorites.size)
        if (recents.isNotEmpty()) add(RECENT to recents.size)
        addAll(groups)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        Row(Modifier.fillMaxSize()) {
            if (wide) {
                LazyColumn(
                    Modifier.width(250.dp).fillMaxHeight().background(Surface1),
                    contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item { Text("Catégories", color = Mute, fontSize = 12.sp, modifier = Modifier.padding(8.dp)) }
                    items(cats, key = { it.first }) { (name, n) -> CategoryItem(name, n, name == category) { category = name } }
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 18.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(state.sourceTitle(), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (category == ALL) "${shown.size} chaînes" else "$category · ${shown.size} chaînes", color = Mute, fontSize = 13.sp)
                    }
                    SearchBox(query, searching, onOpen = { searching = true }, onClose = { searching = false; query = "" }) { query = it }
                }
                if (!wide) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 10.dp)) {
                    items(cats, key = { it.first }) { (name, _) -> Chip(name, name == category) { category = name } }
                }
                when {
                    channels == null && !failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
                    failed -> Message(
                        if (state.source is Source.CustomUrl) "Impossible de charger ta liste IPTV. Vérifie l'adresse dans Réglages."
                        else "Impossible de charger les chaînes. Vérifie ta connexion puis touche « Réessayer » en haut.",
                    )
                    shown.isEmpty() -> Message(if (category == FAV) "Aucun favori. Appui long (ou touche Menu) sur une chaîne pour l'ajouter." else "Aucune chaîne.")
                    else -> ChannelGrid(shown, favKeys) { c -> scope.launch { services.prefs.toggleFavorite(c) } }
                }
            }
        }
    }
}

@Composable
private fun ChannelGrid(list: List<Channel>, favKeys: Set<String>, onToggleFav: (Channel) -> Unit) {
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(list.firstOrNull()?.id) { if (list.isNotEmpty()) runCatching { first.requestFocus() } }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        itemsIndexed(list, key = { i, c -> "$i|${c.id}" }) { i, c ->
            ChannelCard(
                c, c.key in favKeys, if (i == 0) Modifier.focusRequester(first) else Modifier,
                onClick = { PlayQueue.channels = list; PlayerActivity.start(context, i) },
                onLongClick = { onToggleFav(c) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelCard(c: Channel, favorite: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(
        modifier
            .focusBorder()
            .onPreviewKeyEvent {
                val k = it.nativeKeyEvent
                if (k.action == KeyEvent.ACTION_UP && k.keyCode == KeyEvent.KEYCODE_MENU) { onLongClick(); true } else false
            }
            .background(Surface1, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Surface2, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (c.logo != null) AsyncImage(model = c.logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(10.dp))
            else Text(c.name.take(2).uppercase(), color = Mute, fontSize = 22.sp, fontWeight = FontWeight.Black)
            if (favorite) Icon(Icons.Rounded.Star, null, tint = Accent, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp))
        }
        Text(c.name.substringBefore(" ("), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text(c.group + (Regex("\\((\\d{3,4}p)\\)").find(c.name)?.let { " · " + it.groupValues[1] } ?: ""), color = Mute, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CategoryItem(name: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().focusBorder(10)
            .background(if (selected) Accent.copy(alpha = 0.16f) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = if (selected) Accent else Ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("$count", color = Mute, fontSize = 12.sp)
    }
}

@Composable
private fun Chip(name: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        name, color = if (selected) Color.Black else Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.focusBorder(20)
            .background(if (selected) Accent else Surface2, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun SearchBox(query: String, open: Boolean, onOpen: () -> Unit, onClose: () -> Unit, onChange: (String) -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    BackHandler(enabled = open) { onClose(); keyboard?.hide() }
    if (open) {
        OutlinedTextField(
            value = query, onValueChange = onChange, singleLine = true,
            placeholder = { Text("Rechercher") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { Icon(Icons.Rounded.Close, "Fermer", modifier = Modifier.clickable { onClose(); keyboard?.hide() }) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier = Modifier.width(280.dp).focusRequester(focus),
        )
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    } else {
        Box(
            Modifier.focusBorder(24).background(Surface2, RoundedCornerShape(24.dp)).clickable(onClick = onOpen).padding(10.dp),
        ) { Icon(Icons.Rounded.Search, "Rechercher", tint = Ink) }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Mute, fontSize = 15.sp)
    }
    Spacer(Modifier.size(0.dp))
}
