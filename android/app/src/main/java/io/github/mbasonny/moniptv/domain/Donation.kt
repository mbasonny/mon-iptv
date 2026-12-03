package io.github.mbasonny.moniptv.domain

import java.net.URLEncoder

/** Dons : montants proposés et lien PayPal (Interac : virement manuel vers l'adresse courriel). */
object Donation {
    val AMOUNTS: List<Int> = listOf(5, 10, 20, 50)

    fun paypalUrl(email: String, amount: Int?, currency: String = "CAD"): String {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        val parts = buildList {
            add("business=" + enc(email))
            if (amount != null) add("amount=$amount")
            add("currency_code=$currency")
            add("item_name=" + enc("Soutien AutereTv"))
        }
        return "https://www.paypal.com/donate/?" + parts.joinToString("&")
    }
}
