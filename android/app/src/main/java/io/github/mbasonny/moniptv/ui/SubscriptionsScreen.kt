package io.github.mbasonny.moniptv.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mbasonny.moniptv.Services
import io.github.mbasonny.moniptv.data.Subscription
import io.github.mbasonny.moniptv.domain.SubscriptionIntents
import io.github.mbasonny.moniptv.domain.Target

@Composable
fun SubscriptionsScreen() {
    val context = LocalContext.current
    val services = Services.get(context)
    var subs by remember { mutableStateOf(services.repo.cachedSubscriptions() ?: emptyList()) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { services.repo.refreshSubscriptions().onSuccess { subs = it } }
    LaunchedEffect(subs.isNotEmpty()) { if (subs.isNotEmpty()) runCatching { first.requestFocus() } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(340.dp),
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text("Chaînes payantes", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Abonne-toi directement chez le fournisseur (paiement sur sa plateforme, Mobile Money quand il le propose), " +
                        "puis regarde dans son application officielle.",
                    color = Mute, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp),
                )
                if (subs.isEmpty()) Text("Chargement…", color = Mute, modifier = Modifier.padding(top = 16.dp))
            }
        }
        items(subs, key = { it.name }) { s ->
            SubscriptionCard(s, if (s == subs.first()) Modifier.focusRequester(first) else Modifier) { open(context, it) }
        }
    }
}

@Composable
private fun SubscriptionCard(s: Subscription, firstButton: Modifier, open: (Target) -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(s.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        if (s.includes.isNotBlank()) Text(s.includes, color = Mute, fontSize = 14.sp)
        if (s.where.isNotBlank()) Text("Où : ${s.where}", color = Mute, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(
                onClick = { open(SubscriptionIntents.subscribe(s)) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                modifier = firstButton.focusBorder(24),
            ) { Text("S'abonner") }
            OutlinedButton(
                onClick = { open(SubscriptionIntents.watch(s, { isInstalled(context, it) }, hasStore(context))) },
                modifier = Modifier.focusBorder(24),
            ) { Text(if (s.appPackage != null && isInstalled(context, s.appPackage)) "Regarder" else "Installer ${s.appName ?: "l'appli"}") }
        }
    }
}

private fun isInstalled(context: Context, pkg: String): Boolean =
    context.packageManager.getLaunchIntentForPackage(pkg) != null ||
        context.packageManager.getLeanbackLaunchIntentForPackage(pkg) != null

private fun hasStore(context: Context): Boolean =
    runCatching { context.packageManager.getPackageInfo("com.android.vending", 0); true }.getOrDefault(false)

private fun open(context: Context, target: Target) {
    val intent = when (target) {
        is Target.LaunchApp -> context.packageManager.getLeanbackLaunchIntentForPackage(target.pkg)
            ?: context.packageManager.getLaunchIntentForPackage(target.pkg)
        is Target.Store -> Intent(Intent.ACTION_VIEW, Uri.parse(target.uri))
        is Target.Web -> Intent(Intent.ACTION_VIEW, Uri.parse(target.url))
    }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        if (intent != null) context.startActivity(intent) else throw ActivityNotFoundException()
    } catch (e: ActivityNotFoundException) {
        val url = (target as? Target.Web)?.url
        Toast.makeText(context, if (url != null) "Aucun navigateur. Adresse : $url" else "Impossible d'ouvrir l'application", Toast.LENGTH_LONG).show()
    }
}
