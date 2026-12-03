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

/** Liste des abonnements officiels (section de Réglages). */
@Composable
fun SubscriptionsSection() {
    val context = LocalContext.current
    val services = Services.get(context)
    var subs by remember { mutableStateOf(services.repo.cachedSubscriptions() ?: emptyList()) }
    LaunchedEffect(Unit) { services.repo.refreshSubscriptions().onSuccess { subs = it } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (subs.isEmpty()) Text("Chargement…", color = Mute)
        subs.forEach { s -> SubscriptionCard(s, Modifier) { open(context, it) } }
    }
}

@Composable
private fun SubscriptionCard(s: Subscription, firstButton: Modifier, open: (Target) -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(16.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(s.name, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (s.includes.isNotBlank()) Text(s.includes, color = Mute, fontSize = 14.sp)
        if (s.where.isNotBlank()) Text("Où : ${s.where}", color = Mute, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(
                onClick = { open(SubscriptionIntents.subscribe(s)) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
                modifier = firstButton.focusBorder(24),
            ) { Text("S'abonner (site officiel)", fontWeight = FontWeight.Bold) }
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
