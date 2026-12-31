package com.l0gic0l.larder.domain

import java.time.LocalDate
import kotlin.math.abs

/** One purchase of something, as far as prices go. */
data class Purchase(
    val id: Long,
    val name: String,
    val brand: String,
    val store: String,
    val date: LocalDate,
    /** Line total paid. */
    val price: Double,
    val quantity: Double,
    val category: Category,
) {
    /** Bought by weight (2.32 lb) rather than by count: unit prices are then per pound. */
    val weighed: Boolean get() = quantity % 1.0 != 0.0
    val unitPrice: Double get() = price / quantity.coerceAtLeast(0.001)
}

/** The same thing at the same store, now dearer or cheaper than last time. */
data class PriceChange(val before: Purchase, val after: Purchase) {
    val change: Double get() = (after.unitPrice - before.unitPrice) / before.unitPrice
}

/** Something bought at more than one store lately, and where it cost least. */
data class StoreComparison(val cheapest: Purchase, val dearest: Purchase, val stores: Int, val purchases: Int) {
    val saving: Double get() = 1 - cheapest.unitPrice / dearest.unitPrice
}

data class PriceInsights(
    val changes: List<PriceChange> = emptyList(),
    val comparisons: List<StoreComparison> = emptyList(),
) {
    /** Where a shopping-list entry was cheapest lately: same product name, or failing that the same kind ("milk"). */
    fun cheapestFor(listName: String): StoreComparison? {
        val k = Prices.key(listName)
        if (k.isBlank()) return null
        return comparisons.firstOrNull { Prices.key(it.cheapest.name) == k }
            ?: comparisons.filter { Prices.key(it.cheapest.name).split(' ').last() == k }.maxByOrNull { it.purchases }
    }
}

object Prices {
    private val sizeWords = setOf(
        "oz", "lb", "lbs", "ct", "pk", "gal", "gallon", "fl", "ml", "l", "g", "kg", "count", "pack", "each", "ea", "qt", "pt",
    )
    private val newestFirst = compareByDescending<Purchase> { it.date }.thenByDescending { it.id }

    /** What makes two purchases "the same thing": the name without sizes, punctuation or plurals. */
    fun key(name: String): String = name.lowercase().replace(Regex("[^a-z0-9 ]"), " ").split(' ')
        .filter { w -> w.isNotBlank() && w !in sizeWords && w.none(Char::isDigit) }
        .map(::single)
        .joinToString(" ")

    /** One of them: eggs, berries, tomatoes and radishes, but not cookies or shoes, which end like some of these. */
    private fun single(w: String): String = when {
        w.length <= 3 || !w.endsWith("s") || w.endsWith("ss") -> w
        w.length > 5 && w.endsWith("ies") && w !in setOf("cookies", "brownies", "smoothies", "veggies", "movies", "townies") -> w.dropLast(3) + "y"
        w.length > 5 && (w.endsWith("oes") || w.endsWith("shes") || w.endsWith("ches") || w.endsWith("xes")) -> w.dropLast(2)
        else -> w.dropLast(1)
    }

    private fun counts(p: Purchase) = p.price > 0.0 && p.quantity > 0.0 && p.category != Category.FEE && key(p.name).isNotBlank()

    /** Every purchase of the same thing, newest first. */
    fun history(all: List<Purchase>, name: String): List<Purchase> {
        val k = key(name)
        // Food used one by one is in several rows by now, but it was bought in one go.
        return all.filter { counts(it) && key(it.name) == k }
            .groupBy { listOf(it.date, it.store.lowercase(), it.brand, Math.round(it.unitPrice * 100)) }.values
            .map { same -> same.maxBy { it.id }.copy(price = same.sumOf { it.price }, quantity = same.sumOf { it.quantity }) }
            .sortedWith(newestFirst)
    }

    fun insights(all: List<Purchase>, today: LocalDate): PriceInsights {
        val groups = all.filter(::counts).groupBy { key(it.name) }.values

        // Last purchase in the past two months against the one before it at the same store.
        val changes = groups.mapNotNull { list ->
            val latest = list.minWithOrNull(newestFirst) ?: return@mapNotNull null
            if (latest.date.isBefore(today.minusDays(60))) return@mapNotNull null
            val before = list.filter {
                it.date.isBefore(latest.date) && it.store.equals(latest.store, ignoreCase = true) && it.weighed == latest.weighed
            }.minWithOrNull(newestFirst) ?: return@mapNotNull null
            PriceChange(before, latest).takeIf { abs(it.change) >= 0.05 && abs(latest.unitPrice - before.unitPrice) >= 0.10 }
        }.sortedByDescending { abs(it.change) }.take(8)

        // Latest price at each store over six months, compared like for like (by weight or by count).
        val comparisons = groups.mapNotNull { list ->
            val recent = list.filter { !it.date.isBefore(today.minusDays(180)) && it.store.isNotBlank() }
            val weighed = recent.count { it.weighed } * 2 > recent.size
            val perStore = recent.filter { it.weighed == weighed }.groupBy { it.store.lowercase() }
                .mapValues { (_, v) -> v.minWith(newestFirst) }.values
            if (perStore.size < 2) return@mapNotNull null
            StoreComparison(perStore.minBy { it.unitPrice }, perStore.maxBy { it.unitPrice }, perStore.size, recent.size)
                .takeIf { it.saving >= 0.03 }
        }.sortedWith(compareByDescending<StoreComparison> { it.purchases }.thenByDescending { it.saving }).take(8)

        return PriceInsights(changes, comparisons)
    }
}
