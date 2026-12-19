package com.example.data.pdf

import java.net.URLEncoder

/**
 * Verified official manufacturer parts/manuals portals and durable homepage fallbacks
 * for common commercial landscaping equipment brands, plus model-name cleanup.
 */
object ManufacturerPortals {

    private data class BrandEntry(
        val key: String,
        val partsPortalUrl: String,
        val homepageUrl: String,
        val domain: String
    )

    private val brands: List<BrandEntry> = listOf(
        BrandEntry("scag", "https://www.scagparts.com/", "https://www.scag.com/", "scag.com"),
        BrandEntry("exmark", "https://www.exmark.com/", "https://www.exmark.com/", "exmark.com"),
        BrandEntry("toro", "https://www.toro.com/", "https://www.toro.com/", "toro.com"),
        BrandEntry("john deere", "https://partscatalog.deere.com/", "https://www.deere.com/", "deere.com"),
        BrandEntry("deere", "https://partscatalog.deere.com/", "https://www.deere.com/", "deere.com"),
        BrandEntry("stihl", "https://www.stihlusa.com/information/product-manuals/", "https://www.stihlusa.com/", "stihlusa.com"),
        BrandEntry("echo", "https://www.echo-usa.com/parts-lookup", "https://www.echo-usa.com/", "echo-usa.com"),
        BrandEntry("husqvarna", "https://www.husqvarna.com/us/support/", "https://www.husqvarna.com/us/", "husqvarna.com"),
        BrandEntry("bobcat", "https://www.bobcat.com/na/en/parts-service/parts", "https://www.bobcat.com/na/en", "bobcat.com"),
        BrandEntry("kubota", "https://apps.kubotausa.com/illustrated-parts/", "https://www.kubotausa.com/", "kubotausa.com"),
        BrandEntry("ferris", "https://www.ferrismowers.com/na/en_us/support/manuals.html", "https://www.ferrismowers.com/", "ferrismowers.com"),
        BrandEntry("gravely", "https://www.gravely.com/en-us/support/manuals", "https://www.gravely.com/", "gravely.com"),
        BrandEntry("ariens", "https://www.ariens.com/en-us/support/manuals", "https://www.ariens.com/", "ariens.com"),
        BrandEntry("wright", "https://www.wrightmfg.com/", "https://www.wrightmfg.com/", "wrightmfg.com"),
        BrandEntry("bad boy", "https://www.badboymowers.com/", "https://www.badboymowers.com/", "badboymowers.com"),
        BrandEntry("walker", "https://www.walker.com/", "https://www.walker.com/", "walker.com"),
        BrandEntry("hustler", "https://www.hustlerturf.com/", "https://www.hustlerturf.com/", "hustlerturf.com"),
        BrandEntry("dixie chopper", "https://www.dixiechopper.com/", "https://www.dixiechopper.com/", "dixiechopper.com"),
        BrandEntry("grasshopper", "https://www.grasshoppermower.com/", "https://www.grasshoppermower.com/", "grasshoppermower.com"),
        BrandEntry("honda", "https://powerequipment.honda.com/", "https://powerequipment.honda.com/", "honda.com"),
        BrandEntry("kohler", "https://kohlerpower.com/", "https://kohlerpower.com/", "kohlerpower.com"),
        BrandEntry("kawasaki", "https://www.kawasakienginesusa.com/", "https://www.kawasakienginesusa.com/", "kawasakienginesusa.com"),
        BrandEntry("briggs", "https://www.briggsandstratton.com/", "https://www.briggsandstratton.com/", "briggsandstratton.com"),
        BrandEntry("redmax", "https://www.redmax.com/us/support/", "https://www.redmax.com/us/", "redmax.com"),
        BrandEntry("shindaiwa", "https://www.shindaiwa-usa.com/", "https://www.shindaiwa-usa.com/", "shindaiwa-usa.com"),
        BrandEntry("billy goat", "https://www.billygoat.com/", "https://www.billygoat.com/", "billygoat.com"),
        BrandEntry("vermeer", "https://www.vermeer.com/", "https://www.vermeer.com/", "vermeer.com"),
        BrandEntry("ditch witch", "https://www.ditchwitch.com/", "https://www.ditchwitch.com/", "ditchwitch.com"),
        BrandEntry("ford", "https://parts.ford.com/", "https://www.ford.com/", "ford.com"),
        BrandEntry("chevrolet", "https://parts.chevrolet.com/", "https://www.chevrolet.com/", "chevrolet.com"),
        BrandEntry("chevy", "https://parts.chevrolet.com/", "https://www.chevrolet.com/", "chevrolet.com"),
        BrandEntry("gmc", "https://parts.gmc.com/", "https://www.gmc.com/", "gmc.com"),
        BrandEntry("ram", "https://store.mopar.com/", "https://www.ramtrucks.com/", "mopar.com")
    )

    private fun entryFor(brand: String): BrandEntry? {
        val norm = brand.trim().lowercase()
        if (norm.isBlank()) return null
        return brands.firstOrNull { norm.contains(it.key) }
    }

    fun officialPortalFor(brand: String): String =
        entryFor(brand)?.partsPortalUrl.orEmpty()

    fun officialHomepageFor(brand: String): String =
        entryFor(brand)?.homepageUrl.orEmpty()

    fun officialDomainFor(brand: String): String =
        entryFor(brand)?.domain.orEmpty()

    /**
     * Strips verbose attachments/descriptions (e.g. "X590 Lawn Tractor w/ 44\" Snowblower" -> "X590")
     * so web searches and PDF filename matching hit the actual manufacturer manual.
     */
    fun cleanModelForSearch(rawModel: String): String {
        val trimmed = rawModel.trim()
        if (trimmed.isBlank()) return ""
        val beforeAttachment = trimmed
            .split(Regex("""\s+(?:w/|with|featuring|\+|-|—)\s+""", RegexOption.IGNORE_CASE))
            .firstOrNull()
            .orEmpty()
            .replace("\"", "")
            .replace("'", "")
            .trim()
        val wordsToStrip = setOf(
            "mini", "track", "loader", "lawn", "tractor", "zero-turn", "zero", "turn",
            "mower", "backpack", "blower", "hedge", "shears", "trimmer", "chainsaw",
            "snowblower", "pickup", "truck", "series", "commercial", "pro", "crew"
        )
        val tokens = beforeAttachment.split(Regex("\\s+")).filter { it.isNotBlank() }
        val filtered = tokens.filterNot { tok -> tok.lowercase() in wordsToStrip }
        val result = if (filtered.isNotEmpty() && filtered.any { it.any(Char::isDigit) || it.length >= 3 }) {
            filtered.joinToString(" ")
        } else {
            beforeAttachment
        }
        return result.trim().ifBlank { trimmed }
    }

    fun buildDirectPdfSearchUrl(brand: String, model: String, modelYear: Int? = null): String {
        val cleanModel = cleanModelForSearch(model)
        val q = buildString {
            if (modelYear != null) append("$modelYear ")
            append(brand.trim()).append(' ').append(cleanModel)
            append(" parts manual OR IPL filetype:pdf")
        }.trim()
        val encoded = runCatching { URLEncoder.encode(q, "UTF-8") }.getOrDefault("")
        return if (encoded.isNotBlank()) "https://www.google.com/search?q=$encoded" else ""
    }

    /**
     * Never 404s: searches the official manufacturer domain directly when known, or Google broadly.
     */
    fun buildOfficialPartsSearchUrl(brand: String, model: String, modelYear: Int? = null): String {
        val cleanModel = cleanModelForSearch(model)
        val domain = officialDomainFor(brand)
        val q = buildString {
            if (domain.isNotBlank()) append("site:$domain ")
            if (modelYear != null) append("$modelYear ")
            append(brand.trim()).append(' ').append(cleanModel)
            append(" parts manual")
        }.trim()
        val encoded = runCatching { URLEncoder.encode(q, "UTF-8") }.getOrDefault("")
        return if (encoded.isNotBlank()) "https://www.google.com/search?q=$encoded" else ""
    }

    /**
     * Direct exploded parts diagram search on PartsTree using its live ?q= query parameter.
     */
    fun buildPartsTreeSearchUrl(brand: String, model: String): String {
        val cleanModel = cleanModelForSearch(model)
        val query = "${brand.trim()} $cleanModel".trim()
        if (query.isBlank()) return "https://www.partstree.com/"
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault("")
        return if (encoded.isNotBlank()) "https://www.partstree.com/search?q=$encoded" else "https://www.partstree.com/"
    }

    /**
     * Zero-quota, one-click URL straight to real interactive full parts breakdowns / exploded diagrams.
     * Uses direct PartsTree model search for power equipment (Scag, Exmark, Toro, Stihl, Echo, etc.)
     * and official OEM parts catalogs for trucks, John Deere, Kubota, and Bobcat.
     */
    fun buildPrimaryBreakdownUrl(brand: String, model: String, modelYear: Int? = null): String {
        val norm = brand.trim().lowercase()
        return when {
            norm.contains("john deere") || norm.contains("deere") -> "https://partscatalog.deere.com/"
            norm.contains("kubota") -> "https://www.messicks.com/vendor/kubota"
            norm.contains("bobcat") -> "https://www.bobcat.com/na/en/parts-service/parts"
            norm.contains("ford") -> "https://parts.ford.com/"
            norm.contains("chevrolet") || norm.contains("chevy") -> "https://parts.chevrolet.com/"
            norm.contains("gmc") -> "https://parts.gmc.com/"
            norm.contains("ram") -> "https://store.mopar.com/"
            else -> buildPartsTreeSearchUrl(brand, model)
        }
    }

    fun primaryBreakdownLabel(brand: String): String {
        val norm = brand.trim().lowercase()
        return when {
            norm.contains("john deere") || norm.contains("deere") -> "John Deere Parts Catalog"
            norm.contains("kubota") -> "Kubota Illustrated Diagrams"
            norm.contains("bobcat") -> "Bobcat Parts Catalog"
            norm.contains("ford") -> "Ford OEM Parts Catalog"
            norm.contains("chevrolet") || norm.contains("chevy") -> "GM OEM Parts Catalog"
            norm.contains("gmc") -> "GMC OEM Parts Catalog"
            norm.contains("ram") -> "Mopar OEM Parts Catalog"
            else -> "Interactive Parts Diagrams"
        }
    }

    fun modelMatchTokens(brand: String, model: String): List<String> {
        val cleanModel = cleanModelForSearch(model).lowercase()
        val brandNorm = brand.trim().lowercase()
        val rawTokens = cleanModel.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
        val joined = cleanModel.replace(Regex("[^a-z0-9]"), "")
        return buildList {
            if (joined.length >= 3) add(joined)
            addAll(rawTokens)
            if (brandNorm.length >= 3) add(brandNorm.substringBefore(' '))
        }.distinct()
    }
}
