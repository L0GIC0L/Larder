package com.l0gic0l.larder.domain

import java.time.LocalDate

/** A meal of one's own against what is in stock: the food it would use, and what is not there. */
data class MealCheck(val uses: List<Ingredient>, val missing: List<String>)

object Meals {
    /** How long a cooked meal keeps in the fridge, by the advice of the USDA: three to four days. */
    const val LEFTOVER_DAYS = 4L
    private const val LEFTOVER = "Leftover "

    fun leftoverName(meal: String) = LEFTOVER + meal
    fun isLeftover(name: String) = name.startsWith(LEFTOVER, ignoreCase = true)

    /** What was typed, with commas or in lines, as single things. */
    fun things(typed: String): List<String> = typed.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        .map { it.replaceFirstChar(Char::uppercase) }.distinctBy { it.lowercase() }

    /** Food past its date does not count, and of two like things the one that expires first is used. */
    fun check(needs: List<String>, food: List<Ingredient>, today: LocalDate): MealCheck {
        val usable = food.filter { !isLeftover(it.name) && (it.expires == null || !it.expires.isBefore(today)) }.sortedWith(compareBy(nullsLast()) { it.expires })
        val uses = LinkedHashSet<Ingredient>()
        val missing = needs.filter { need -> usable.firstOrNull { it.name.equals(need, ignoreCase = true) || ListMatch.fits(need, it.name) }?.let(uses::add) == null }
        return MealCheck(uses.toList(), missing)
    }
}
