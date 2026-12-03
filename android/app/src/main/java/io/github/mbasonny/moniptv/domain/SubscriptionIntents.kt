package io.github.mbasonny.moniptv.domain

import io.github.mbasonny.moniptv.data.Subscription
import java.net.URLEncoder

sealed interface Target {
    data class LaunchApp(val pkg: String) : Target
    data class Store(val uri: String) : Target
    data class Web(val url: String) : Target
}

/**
 * Chaînes payantes : l'appli ne vend rien. « S'abonner » ouvre la page officielle du fournisseur
 * (paiement chez lui), « Regarder » ouvre son appli officielle, ou le Play Store pour l'installer.
 */
object SubscriptionIntents {
    fun watch(s: Subscription, isInstalled: (String) -> Boolean, hasStore: Boolean): Target {
        val pkg = s.appPackage
        return when {
            pkg != null && isInstalled(pkg) -> Target.LaunchApp(pkg)
            hasStore && pkg != null -> Target.Store("market://details?id=$pkg")
            hasStore && s.appName != null -> Target.Store("market://search?q=" + URLEncoder.encode(s.appName, "UTF-8").replace("+", "%20"))
            else -> Target.Web(s.url)
        }
    }

    fun subscribe(s: Subscription): Target.Web = Target.Web(s.url)
}
