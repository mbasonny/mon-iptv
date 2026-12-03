package io.github.mbasonny.moniptv

import io.github.mbasonny.moniptv.domain.Donation
import org.junit.Assert.assertEquals
import org.junit.Test

class DonationTest {
    @Test fun suggested_amounts() = assertEquals(listOf(5, 10, 20, 50), Donation.AMOUNTS)

    @Test fun paypal_link_with_amount() {
        assertEquals(
            "https://www.paypal.com/donate/?business=mbasonny%40gmail.com&amount=10&currency_code=CAD&item_name=Soutien%20AutereTv",
            Donation.paypalUrl("mbasonny@gmail.com", 10),
        )
    }

    @Test fun paypal_link_free_amount() {
        assertEquals(
            "https://www.paypal.com/donate/?business=mbasonny%40gmail.com&currency_code=CAD&item_name=Soutien%20AutereTv",
            Donation.paypalUrl("mbasonny@gmail.com", null),
        )
    }
}
