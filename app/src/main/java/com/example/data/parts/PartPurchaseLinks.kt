package com.example.data.parts

import java.net.URLEncoder

/**
 * Everything needed to build a purchase search for a part.
 * Brand/model are optional context to narrow results to the right machine.
 */
data class BuyPartTarget(
    val partName: String,
    val oemNumber: String = "",
    val altNumber: String = "",
    val brand: String = "",
    val model: String = "",
    val supplier: String = ""
)

data class PartBuyLink(
    val label: String,
    val subtitle: String,
    val url: String
)

/**
 * Builds retailer search URLs from a part number. No API keys and no hard-coded
 * product links are needed; each URL runs a live search at the destination.
 */
object PartPurchaseLinks {

    private fun encode(value: String): String =
        runCatching { URLEncoder.encode(value, "UTF-8") }.getOrDefault("")

    private fun isUsableNumber(number: String): Boolean {
        val trimmed = number.trim()
        return trimmed.isNotBlank() &&
            !trimmed.startsWith("verify", ignoreCase = true) &&
            !trimmed.equals("n/a", ignoreCase = true)
    }

    fun searchQuery(target: BuyPartTarget): String {
        val number = when {
            isUsableNumber(target.oemNumber) -> target.oemNumber.trim()
            isUsableNumber(target.altNumber) -> target.altNumber.trim()
            else -> ""
        }
        return buildList {
            if (target.brand.isNotBlank()) add(target.brand.trim())
            if (number.isNotBlank()) add(number)
            if (target.partName.isNotBlank()) add(target.partName.trim())
        }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
    }

    fun googleShoppingUrl(target: BuyPartTarget): String {
        val q = encode(searchQuery(target))
        return "https://www.google.com/search?tbm=shop&q=$q"
    }

    fun ebayUrl(target: BuyPartTarget): String {
        val q = encode(searchQuery(target))
        return "https://www.ebay.com/sch/i.html?_nkw=$q"
    }

    fun amazonUrl(target: BuyPartTarget): String {
        val q = encode(searchQuery(target))
        return "https://www.amazon.com/s?k=$q"
    }

    fun googleSearchUrl(target: BuyPartTarget): String {
        val q = encode("${searchQuery(target)} buy online".trim())
        return "https://www.google.com/search?q=$q"
    }

    fun links(target: BuyPartTarget): List<PartBuyLink> = listOf(
        PartBuyLink(
            label = "Google Shopping",
            subtitle = "Compare prices across online retailers",
            url = googleShoppingUrl(target)
        ),
        PartBuyLink(
            label = "eBay",
            subtitle = "New and used listings from sellers",
            url = ebayUrl(target)
        ),
        PartBuyLink(
            label = "Amazon",
            subtitle = "Search Amazon listings",
            url = amazonUrl(target)
        ),
        PartBuyLink(
            label = "Google Search",
            subtitle = "Find dealer and specialty parts shops",
            url = googleSearchUrl(target)
        )
    )
}
