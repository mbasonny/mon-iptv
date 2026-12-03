package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.data.Subscription
import io.github.mbasonny.moniptv.domain.SubscriptionIntents
import io.github.mbasonny.moniptv.domain.Target
import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionIntentsTest {
    private val canal = Subscription("CANAL+ Afrique", url = "https://www.canalplus-afrique.com/", appName = "CANAL+", appPackage = "com.canal.android.canal")
    private val noPkg = Subscription("Offre X", url = "https://x.example/", appName = "X TV")

    @Test fun launches_installed_app() {
        assertEquals(Target.LaunchApp("com.canal.android.canal"), SubscriptionIntents.watch(canal, { it == "com.canal.android.canal" }, true))
    }

    @Test fun opens_store_when_missing() {
        assertEquals(Target.Store("market://details?id=com.canal.android.canal"), SubscriptionIntents.watch(canal, { false }, true))
    }

    @Test fun searches_store_without_package() {
        assertEquals(Target.Store("market://search?q=X%20TV"), SubscriptionIntents.watch(noPkg, { false }, true))
    }

    @Test fun falls_back_to_web() {
        assertEquals(Target.Web("https://www.canalplus-afrique.com/"), SubscriptionIntents.watch(canal, { false }, false))
    }

    @Test fun subscribe_opens_official_page() {
        assertEquals(Target.Web("https://www.canalplus-afrique.com/"), SubscriptionIntents.subscribe(canal))
    }
}
