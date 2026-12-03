package io.github.mbasonny.moniptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mbasonny.moniptv.PlayQueue
import kotlinx.coroutines.delay
import io.github.mbasonny.moniptv.Services
import io.github.mbasonny.moniptv.player.PlayerActivity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeTab(state: AppState, onWatch: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val recents by Services.get(context).prefs.recents.collectAsState(initial = emptyList())
    val watch = remember { FocusRequester() }
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) { runCatching { watch.requestFocus() }; delay(50); scroll.scrollTo(0) }

    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        // Bandeau d'accueil
        Box(Modifier.fillMaxWidth().background(HeroGradient).padding(horizontal = 24.dp, vertical = 18.dp)) {
            Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AtvLogo(52.dp)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Bienvenue sur", color = Mute, fontSize = 15.sp)
                        Text(APP_NAME, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    }
                }
                Text(
                    "Des milliers de chaînes de télévision gratuites, d'Afrique, du Cameroun, d'Europe, des Amériques " +
                        "et d'ailleurs : info, sport, novelas, films, musique, jeunesse. Vérifiées chaque jour, sans abonnement et sans publicité.",
                    color = Ink.copy(alpha = 0.85f), fontSize = 16.sp, lineHeight = 23.sp,
                )
                // Source actuelle
                Row(
                    Modifier.background(Surface2.copy(alpha = 0.8f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f, fill = false)) {
                        Text("Ma liste", color = Mute, fontSize = 12.sp)
                        Text(state.sourceTitle(), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    state.sourceCount()?.let {
                        Spacer(Modifier.width(18.dp))
                        Text("${"%,d".format(it).replace(',', ' ')} chaînes", color = Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onWatch,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                        modifier = Modifier.focusRequester(watch).focusBorder(28),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp))
                        Text("Regarder la TV", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    OutlinedButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), modifier = Modifier.focusBorder(28)) {
                        Icon(Icons.Rounded.Tune, null, tint = Ink); Spacer(Modifier.width(6.dp))
                        Text("Choisir ma catégorie", color = Ink)
                    }
                }
            }
        }

        if (recents.isNotEmpty()) {
            SectionTitle("Reprendre")
            LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(recents, key = { it.key }) { c ->
                    ChannelCard(c, favorite = false, modifier = Modifier.width(170.dp),
                        onClick = { PlayQueue.channels = recents; PlayerActivity.start(context, recents.indexOf(c)) }, onLongClick = {})
                }
            }
        }

        SectionTitle("Pourquoi $APP_NAME")
        FlowRow(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Feature(Icons.Rounded.CheckCircle, "Vérifiées chaque jour", "Les chaînes qui ne marchent plus sont retirées automatiquement.")
            Feature(Icons.Rounded.MoneyOff, "100 % gratuit", "Aucun abonnement, aucune publicité, code source ouvert.")
            Feature(Icons.Rounded.Devices, "Télé et téléphone", "Pensé pour la télécommande comme pour le doigt.")
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp, top = 22.dp, bottom = 12.dp))
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) {
    Column(
        Modifier.width(250.dp).background(Surface1, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(38.dp).background(BrandGradient, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White)
        }
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(text, color = Mute, fontSize = 13.sp, lineHeight = 18.sp)
    }
    Spacer(Modifier.height(0.dp))
}
