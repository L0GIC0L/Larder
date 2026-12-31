package com.l0gic0l.larder.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MealsTest {
    private val today = LocalDate.of(2026, 12, 31)
    private var id = 0L
    private fun food(name: String, days: Long?, cat: Category = Category.DAIRY) = Ingredient(++id, name, cat, days?.let(today::plusDays))

    @Test fun tellsWhatIsThereAndWhatIsMissing() {
        val c = Meals.check(listOf("Eggs", "Milk", "Bacon"), listOf(food("Whole Milk 1 gal", 9), food("Whole Milk", 2), food("Eggs 12ct", null), food("Coconut Milk", 1)), today)
        assertEquals(listOf("Bacon"), c.missing)
        assertEquals("the milk that goes first", listOf("Eggs 12ct", "Whole Milk"), c.uses.map { it.name })
    }

    @Test fun foodPastItsDateAndLeftoversDoNotCount() {
        assertEquals(listOf("Milk", "Chili"), Meals.check(listOf("Milk", "Chili"), listOf(food("Milk", -1), food("Leftover Chili", 3)), today).missing)
    }

    @Test fun readsWhatWasTyped() = assertEquals(listOf("Pasta", "Eggs", "Bacon"), Meals.things("pasta, eggs,, Bacon\n pasta"))

    @Test fun leftoversAreNoHabit() {
        val l = listOf(21L, 14L, 7L).map { Purchase(++id, Meals.leftoverName("Chili"), "", "", today.minusDays(it), 0.0, 1.0, Category.DELI) }
        assertTrue(Habits.due(l, today).isEmpty())
    }
}
