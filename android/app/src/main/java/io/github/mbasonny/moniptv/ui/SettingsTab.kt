package io.github.mbasonny.moniptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import io.github.mbasonny.moniptv.Services
import io.github.mbasonny.moniptv.domain.Source
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTab(state: AppState) {
    val context = LocalContext.current
    val prefs = Services.get(context).prefs
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Réglages", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Text("Tes choix sont gardés sur l'appareil jusqu'à ce que tu réinitialises.", color = Mute, fontSize = 14.sp)

        Header("Ma catégorie de chaînes", "Ce que l'onglet TV affiche.")
        if (state.playlists.isEmpty()) Text("Chargement des catégories… (connexion requise la première fois)", color = Mute)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.playlists.forEachIndexed { i, p ->
                val selected = state.source == Source.Playlist(p.file)
                Column(
                    (if (i == 0) Modifier.focusRequester(first) else Modifier)
                        .width(200.dp).focusBorder(14)
                        .background(if (selected) Accent.copy(alpha = 0.14f) else Surface1, RoundedCornerShape(14.dp))
                        .then(if (selected) Modifier.border(1.5.dp, Accent, RoundedCornerShape(14.dp)) else Modifier)
                        .clickable { scope.launch { prefs.setSource(Source.Playlist(p.file)) } }
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 2)
                        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Accent)
                    }
                    Text("${p.count} chaînes", color = Mute, fontSize = 12.sp)
                }
            }
        }

        Header("Ma propre liste IPTV", "Tu as déjà un lien M3U (fournisseur IPTV, liste personnelle) ? Colle-le ici.")
        CustomUrlEditor(state.source as? Source.CustomUrl) { url -> scope.launch { prefs.setSource(url) } }

        Header("Abonnements officiels (chaînes payantes)", "Paiement directement chez le fournisseur, puis visionnage dans son application officielle.")
        SubscriptionsSection()

        Header("Réinitialiser", "Revenir à « Toutes les chaînes » et effacer ta liste personnelle. Les favoris sont conservés.")
        OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.focusBorder(24)) {
            Icon(Icons.Rounded.RestartAlt, null, tint = Accent2); Spacer(Modifier.width(8.dp)); Text("Réinitialiser les réglages", color = Ink)
        }
        Spacer(Modifier.padding(12.dp))
    }

    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Réinitialiser ?") },
        text = { Text("L'onglet TV reviendra à « Toutes les chaînes ».") },
        confirmButton = {
            TextButton(onClick = {
                confirmReset = false
                scope.launch { prefs.resetSettings() }
                Toast.makeText(context, "Réglages réinitialisés", Toast.LENGTH_SHORT).show()
            }) { Text("Réinitialiser", color = Accent2) }
        },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Annuler") } },
        containerColor = Surface2,
    )
}

@Composable
private fun Header(title: String, subtitle: String) {
    Column(Modifier.padding(top = 18.dp, bottom = 4.dp)) {
        Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Mute, fontSize = 13.sp)
    }
}

@Composable
private fun CustomUrlEditor(current: Source.CustomUrl?, onUse: (Source.CustomUrl) -> Unit) {
    // Sur télé, le clavier ne s'ouvre que sur demande (sinon il bloque la télécommande).
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(current?.url ?: "") }
    var error by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (current != null) Row(
            Modifier.fillMaxWidth().background(Accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Accent); Spacer(Modifier.width(8.dp))
            Text("Utilisée : ${current.url}", color = Ink, fontSize = 13.sp, maxLines = 2)
        }
        if (editing) {
            OutlinedTextField(
                value = text, onValueChange = { text = it; error = false }, singleLine = true,
                placeholder = { Text("http://exemple.com/ma-liste.m3u") },
                leadingIcon = { Icon(Icons.Rounded.Link, null) },
                isError = error,
                supportingText = { if (error) Text("Adresse invalide : elle doit commencer par http:// ou https://") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val src = Source.parseUserUrl(text)
                        if (src == null) error = true else { onUse(src); editing = false }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                    modifier = Modifier.focusBorder(24),
                ) { Text("Utiliser cette liste", fontWeight = FontWeight.Bold) }
                TextButton(onClick = { editing = false }) { Text("Annuler") }
            }
        } else {
            OutlinedButton(onClick = { editing = true }, modifier = Modifier.focusBorder(24)) {
                Icon(Icons.Rounded.Link, null, tint = Ink); Spacer(Modifier.width(8.dp))
                Text(if (current == null) "Ajouter mon lien IPTV" else "Changer mon lien IPTV", color = Ink)
            }
        }
    }
}
