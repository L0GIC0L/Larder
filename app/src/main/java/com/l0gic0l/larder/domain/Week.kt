package com.l0gic0l.larder.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What to cook on [day]. Without an [idea] there is nothing left to cook from. [missing] is only there for a meal of one's own. */
data class DayPlan(val day: LocalDate, val idea: CookIdea? = null, val missing: List<String> = emptyList())

/** A week of meals out of what is in stock, so that the food which goes first is eaten first. No meal comes twice. */
object Week {
    /** Food that keeps for longer than this is taken for a supply, which is enough for several meals. */
    private const val SUPPLY_DAYS = 30L
    private const val OWN = "\uD83C\uDF7D\uFE0F"

    /** [own] are the meals of one's own with what each needs. Meals in [without] are left out. */
    fun plan(food: List<Ingredient>, own: List<Pair<String, List<String>>>, today: LocalDate, without: Set<String> = emptySet(), days: Int = 7): List<DayPlan> {
        val left = food.filter { !Meals.isLeftover(it.name) }.toMutableList()
        val done = without.toMutableSet()
        return List(days) { d ->
            val day = today.plusDays(d.toLong())
            val mine = own.filter { it.first !in done && it.second.isNotEmpty() }.map { (name, needs) -> name to Meals.check(needs, left, day) }
            // Of two that save as much food, the one that somebody wrote down.
            val whole = mine.filter { it.second.missing.isEmpty() }.map { (name, c) -> CookIdea(name, OWN, c.uses) }
            val ideas = CookIdeas.suggest(left, day, limit = Int.MAX_VALUE).filter { it.name !in done }
            val best = (whole + ideas).maxByOrNull { i -> i.uses.sumOf { CookIdeas.weight(it, day) } }
            val plan = if (best != null) DayPlan(day, best)
                else mine.minByOrNull { it.second.missing.size }?.let { (name, c) -> DayPlan(day, CookIdea(name, OWN, c.uses), c.missing) } ?: DayPlan(day)
            plan.idea?.let { i ->
                done += i.name
                left -= i.uses.filter { it.expires != null && ChronoUnit.DAYS.between(day, it.expires) <= SUPPLY_DAYS }.toSet()
            }
            plan
        }
    }
}
