package com.l0gic0l.larder.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** Something bought again and again, about [every] so many days, and [last] so long ago that it is about due. */
data class Due(val name: String, val category: Category, val every: Int, val last: LocalDate)

/** What the shopping list would cost. [known] of [of] things have been bought before; the others are not in [total]. */
data class Trip(val total: Double, val known: Int, val of: Int, val cheapest: String? = null, val cheapestTotal: Double = 0.0)

object Habits {
    /** What runs out about now, going by how often it is bought. The most overdue comes first. */
    fun due(all: List<Purchase>, today: LocalDate): List<Due> = all
        .filter { (it.category.kind == Kind.FOOD || it.category.kind == Kind.CONSUMABLE) && it.quantity > 0 && !Meals.isLeftover(it.name) && !it.date.isAfter(today) && Prices.key(it.name).isNotBlank() }
        .groupBy { Prices.key(it.name) }.values.mapNotNull { same ->
            // A habit of a year ago says little about today.
            val amounts = same.filter { it.date.isAfter(today.minusDays(365)) }.groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.quantity } }.toSortedMap()
            if (amounts.size < 3) return@mapNotNull null
            val gaps = amounts.keys.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toDouble() }
            val usual = median(gaps)
            if (usual !in 3.0..120.0 || median(gaps.map { abs(it - usual) }) > usual * 0.4) return@mapNotNull null
            // Twice as much as usual lasts twice as long.
            val lasts = usual * (amounts.getValue(amounts.lastKey()) / median(amounts.values.toList())).coerceIn(1.0, 3.0)
            val since = ChronoUnit.DAYS.between(amounts.lastKey(), today) / lasts
            // Long past its time means that somebody stopped buying it.
            if (since !in 0.85..2.5) return@mapNotNull null
            val newest = same.maxWith(compareBy<Purchase> { it.date }.thenBy { it.id })
            since to Due(newest.name, newest.category, usual.roundToInt(), newest.date)
        }.sortedByDescending { it.first }.map { it.second }

    /** What the things on the list cost when they were last bought, and the store where all of it would be cheapest. */
    fun trip(all: List<Purchase>, list: List<String>, today: LocalDate): Trip? {
        val recent = all.filter { it.date.isAfter(today.minusDays(365)) && it.price > 0 }
        val names = recent.groupBy { Prices.key(it.name) }
        // Each thing's purchases, newest first: the same name, or else what is bought most of all that fits.
        val things = list.mapNotNull { wanted ->
            val name = if (Prices.key(wanted) in names) wanted
                else names.values.filter { l -> ListMatch.fits(wanted, l.first().name) }.maxByOrNull { it.size }?.first()?.name
            name?.let { Prices.history(recent, it) }?.takeIf { it.isNotEmpty() }
        }
        if (things.isEmpty()) return null
        val total = things.sumOf { it.first().price }
        val perStore = things.flatMap { l -> l.map { it.store }.filter { it.isNotBlank() } }.groupBy { it.lowercase() }.mapNotNull { (id, spellings) ->
            // The same amount of each thing at this store. What it never sold counts at the price paid elsewhere.
            val here = things.map { l -> l.firstOrNull { it.store.equals(id, true) && it.weighed == l.first().weighed }?.let { it.unitPrice * l.first().quantity } }
            val sells = here.count { it != null }
            if (sells < 2 || sells < things.size * 0.6) null else spellings.first() to here.zip(things) { h, l -> h ?: l.first().price }.sum()
        }
        val best = perStore.minByOrNull { it.second }?.takeIf { b -> perStore.maxOf { it.second } - b.second >= 0.50 }
        return Trip(total, things.size, list.size, best?.first, best?.second ?: 0.0)
    }

    private fun median(l: List<Double>): Double = l.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
}
