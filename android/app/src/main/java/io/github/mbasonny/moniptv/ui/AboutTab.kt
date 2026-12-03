package io.github.mbasonny.moniptv.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mbasonny.moniptv.BuildConfig
import io.github.mbasonny.moniptv.domain.Donation

const val AUTHOR = "Sonny Mba"
const val AUTHOR_EMAIL = "mbasonny@gmail.com"
const val SOURCE_URL = "https://github.com/mbasonny/mon-iptv"
const val CREDIT = "© $APP_NAME · Développé par $AUTHOR · $AUTHOR_EMAIL"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutTab() {
    val context = LocalContext.current
    var amount by remember { mutableStateOf<Int?>(10) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AtvLogo(56.dp); Spacer(Modifier.width(14.dp))
            Column {
                Text(APP_NAME, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text("Version ${BuildConfig.VERSION_NAME} · gratuite · open source · sans publicité", color = Mute, fontSize = 13.sp)
            }
        }
        Text(
            "$APP_NAME rassemble les chaînes de télévision diffusées gratuitement et publiquement dans le monde entier, " +
                "vérifiées automatiquement chaque jour. Aucune vidéo n'est hébergée par l'application : elle lit les flux " +
                "que les chaînes diffusent elles-mêmes. Les chaînes payantes ne sont pas incluses ; Réglages renvoie vers les offres officielles.",
            color = Ink.copy(alpha = 0.85f), fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.widthIn(max = 820.dp),
        )

        // Développeur et contact
        Card {
            Text("Développé par", color = Mute, fontSize = 12.sp)
            Text(AUTHOR, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(AUTHOR_EMAIL, color = Accent, fontSize = 15.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$AUTHOR_EMAIL"))
                                .putExtra(Intent.EXTRA_SUBJECT, APP_NAME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (e: ActivityNotFoundException) { copyText(context, "email", AUTHOR_EMAIL) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                    modifier = Modifier.focusRequester(first).focusBorder(24),
                ) { Icon(Icons.Rounded.Email, null); Spacer(Modifier.width(8.dp)); Text("Contacter", fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = { openUrl(context, SOURCE_URL) }, modifier = Modifier.focusBorder(24)) {
                    Icon(Icons.Rounded.Code, null, tint = Ink); Spacer(Modifier.width(8.dp)); Text("Code source (licence MIT)", color = Ink)
                }
            }
        }

        // Dons
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(BrandGradient, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Favorite, null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Soutenir $APP_NAME", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("L'appli restera gratuite et sans pub. Un don aide à la maintenir.", color = Mute, fontSize = 13.sp)
                }
            }
            Text("Montant (CAD)", color = Mute, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Donation.AMOUNTS.forEach { a -> AmountChip("$a $", amount == a) { amount = a } }
                AmountChip("Autre", amount == null) { amount = null }
            }
            Text("Interac (virement par courriel)", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp))
            Text(
                "Depuis l'application de ta banque : Virement Interac → nouveau destinataire → courriel $AUTHOR_EMAIL" +
                    (amount?.let { " → montant $it $" } ?: "") + ". Aucune question de sécurité nécessaire si le dépôt automatique est actif.",
                color = Mute, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.widthIn(max = 760.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                OutlinedButton(onClick = { copyText(context, "Interac", AUTHOR_EMAIL) }, modifier = Modifier.focusBorder(24)) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = Ink); Spacer(Modifier.width(8.dp)); Text("Copier l'adresse Interac", color = Ink)
                }
                Button(
                    onClick = { openUrl(context, Donation.paypalUrl(AUTHOR_EMAIL, amount)) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0070BA), contentColor = Color.White),
                    modifier = Modifier.focusBorder(24),
                ) { Text(amount?.let { "Donner $it $ avec PayPal" } ?: "Donner avec PayPal", fontWeight = FontWeight.Bold) }
            }
            Text("Merci pour ton soutien !", color = Accent, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.padding(8.dp))
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().widthIn(max = 900.dp).background(Surface1, RoundedCornerShape(18.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

@Composable
private fun AmountChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label, color = if (selected) Color.Black else Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp,
        modifier = Modifier.focusBorder(22)
            .background(if (selected) Accent else Surface2, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

