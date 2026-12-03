package io.github.mbasonny.moniptv.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mbasonny.moniptv.BuildConfig

const val AUTHOR = "Sonny Mba"
const val AUTHOR_EMAIL = "mbasonny@gmail.com"
const val SOURCE_URL = "https://github.com/mbasonny/mon-iptv"
const val CREDIT = "Développé par $AUTHOR · $AUTHOR_EMAIL"

@Composable
fun AboutScreen() {
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(horizontal = 40.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("À propos", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Mon IPTV ${BuildConfig.VERSION_NAME}", color = Accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Application gratuite, open source et sans publicité, pour regarder les chaînes de télévision " +
                "diffusées gratuitement et publiquement dans le monde entier : Afrique, Cameroun, Europe, Amériques, " +
                "novelas, sport, info… Les listes sont vérifiées automatiquement chaque jour.",
            color = Color.White, fontSize = 16.sp, modifier = Modifier.widthIn(max = 820.dp),
        )
        Text(
            "Aucune vidéo n'est hébergée par l'application : elle lit les flux que les chaînes diffusent elles-mêmes. " +
                "Les chaînes payantes ne sont pas incluses ; la section « Chaînes payantes » renvoie vers les offres officielles.",
            color = Mute, fontSize = 14.sp, modifier = Modifier.widthIn(max = 820.dp),
        )
        Text("Développé par $AUTHOR", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        Text(AUTHOR_EMAIL, color = Mute, fontSize = 16.sp)
        Text("Licence MIT · code source : $SOURCE_URL", color = Mute, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(
                onClick = { open(context, Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)), SOURCE_URL) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                modifier = Modifier.focusRequester(first).focusBorder(24),
            ) { Text("Code source") }
            OutlinedButton(
                onClick = {
                    open(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$AUTHOR_EMAIL")).putExtra(Intent.EXTRA_SUBJECT, "Mon IPTV"), AUTHOR_EMAIL)
                },
                modifier = Modifier.focusBorder(24),
            ) { Text("Contacter") }
        }
    }
}

private fun open(context: Context, intent: Intent, fallback: String) {
    try { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: ActivityNotFoundException) { Toast.makeText(context, fallback, Toast.LENGTH_LONG).show() }
}
