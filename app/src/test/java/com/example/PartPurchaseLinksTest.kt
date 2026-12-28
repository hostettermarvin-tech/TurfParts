package com.example

import com.example.data.parts.BuyPartTarget
import com.example.data.parts.PartPurchaseLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartPurchaseLinksTest {

    @Test
    fun searchQueryUsesOemNumberAndName() {
        val target = BuyPartTarget(
            partName = "Deck Drive Belt",
            oemNumber = "483241",
            brand = "Scag"
        )
        assertEquals("Scag 483241 Deck Drive Belt", PartPurchaseLinks.searchQuery(target))
    }

    @Test
    fun searchQuerySkipsUncertainOemAndUsesAltNumber() {
        val target = BuyPartTarget(
            partName = "Engine Oil Filter",
            oemNumber = "Verify OEM #",
            altNumber = "WIX 51372",
            brand = "Scag"
        )
        assertEquals("Scag WIX 51372 Engine Oil Filter", PartPurchaseLinks.searchQuery(target))
    }

    @Test
    fun searchQueryFallsBackToPartNameWhenNoNumbersExist() {
        val target = BuyPartTarget(
            partName = "Spark Plug",
            oemNumber = "Verify OEM #",
            brand = "Echo"
        )
        assertEquals("Echo Spark Plug", PartPurchaseLinks.searchQuery(target))
    }

    @Test
    fun retailerUrlsContainEncodedQueryAndExpectedHosts() {
        val target = BuyPartTarget(
            partName = "21\" Mower Blade",
            oemNumber = "482879",
            brand = "Scag"
        )
        val shopping = PartPurchaseLinks.googleShoppingUrl(target)
        val ebay = PartPurchaseLinks.ebayUrl(target)
        val amazon = PartPurchaseLinks.amazonUrl(target)
        val google = PartPurchaseLinks.googleSearchUrl(target)

        assertTrue(shopping.startsWith("https://www.google.com/search?tbm=shop&q="))
        assertTrue(ebay.startsWith("https://www.ebay.com/sch/i.html?_nkw="))
        assertTrue(amazon.startsWith("https://www.amazon.com/s?k="))
        assertTrue(google.startsWith("https://www.google.com/search?q="))

        listOf(shopping, ebay, amazon, google).forEach { url ->
            assertTrue(url.contains("482879"))
            assertTrue(url.contains("Scag"))
            assertFalse(url.contains(" "))
            assertFalse(url.contains("\""))
        }
    }

    @Test
    fun linksIncludeFourRetailerOptions() {
        val links = PartPurchaseLinks.links(BuyPartTarget(partName = "Oil Filter", oemNumber = "481207"))
        assertEquals(listOf("Google Shopping", "eBay", "Amazon", "Google Search"), links.map { it.label })
        assertTrue(links.all { it.url.startsWith("https://") })
    }
}
