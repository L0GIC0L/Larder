package com.l0gic0l.larder.domain

import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** What a photographed package tells about itself. */
data class PackageLabel(val name: String, val brand: String, val category: Category, val expiry: LocalDate?)

/** Makes sense of the words on a package. The date is only ever read by rules: a model that guesses one would make food look safe. */
object PackageLabels {
    const val SYSTEM = "You read product packages. You answer with JSON only, no commentary."

    /** The form of the answer, for a Tritomite that can hold the model to it. */
    val FORM: String = """{"type":"object","properties":{"name":{"type":"string"},"brand":{"type":"string"},"category":{"type":"string","enum":[${Category.entries.joinToString(",") { "\"${it.name}\"" }}]}},"required":["name","brand","category"]}"""

    fun prompt(text: String, picture: Boolean): String = buildString {
        appendLine(if (picture) "The photo shows a product. A text reader found these words on it, some of them wrong:" else "A text reader found these words on a product, some of them wrong:")
        appendLine(text.trim().ifEmpty { "(none)" }.take(MOST))
        appendLine()
        appendLine("What is the product? Give its plain name in Title Case with the size if it is printed, without the brand and without advertising,")
        appendLine("the brand (empty string if none), and one category of: ${Category.entries.filter { it != Category.FEE }.joinToString(", ") { it.name }}.")
        append("""Reply with ONLY: {"name":"...","brand":"...","category":"..."}""")
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Puts together what the model [reply] says and the words themselves. [lines] are those on the package, the largest first. A name
     * that shares no word with a package full of them is made up, and then the largest words are the better guess.
     */
    fun read(text: String, lines: List<String>, reply: String?): PackageLabel? {
        val expiry = ReceiptParser.findExpiryDate(text)
        val o = reply?.let { r -> runCatching { json.parseToJsonElement(r.substring(r.indexOf('{'), r.lastIndexOf('}') + 1)) as JsonObject }.getOrNull() }
        fun field(key: String) = (o?.get(key) as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val there = words(text)
        val said = field("name").takeIf { n -> n.isNotEmpty() && (there.size < 4 || words("$n ${field("brand")}").any { it in there }) }
        val name = said ?: largest(lines)
        if (name == null && expiry == null) return null
        val category = said?.let { Category.fromKey(field("category").uppercase()) }?.takeIf { it != Category.FEE } ?: name?.let { CategoryRules.categorize(it) } ?: Category.OTHER
        return PackageLabel(name.orEmpty().take(60), if (said != null) field("brand").take(40) else "", category, expiry)
    }

    private fun words(s: String) = Regex("\\p{L}{3,}").findAll(s.lowercase()).map { it.value }.toSet()

    private fun largest(lines: List<String>): String? = lines.firstOrNull { l ->
        l.count(Char::isLetter) >= 3 && ReceiptParser.findExpiryDate(l) == null && !Regex("(?i)\\b(net\\s*wt|best|use by|exp|lot|keep|ingredients|nutrition)\\b").containsMatchIn(l)
    }?.trim()?.lowercase()?.split(Regex("\\s+"))?.joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

    private const val MOST = 900
}
