package com.l0gic0l.larder.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitsTest {
    private val today = LocalDate.of(2026, 12, 15)
    private var id = 0L
    private fun p(name: String, daysAgo: Long, price: Double = 3.0, qty: Double = 1.0, store: String = "Aldi", cat: Category = Category.DAIRY) =
        Purchase(++id, name, "", store, today.minusDays(daysAgo), price, qty, cat)
    private fun names(vararg p: List<Purchase>) = Habits.due(p.toList().flatten(), today).map { it.name }

    @Test fun whatIsBoughtEveryWeekIsDueAfterAWeek() {
        val milk = listOf(p("Milk 1 gal", 28), p("Milk", 21), p("Milk", 14), p("Whole Milk", 3), p("Milk", 7))
        val d = Habits.due(milk, today).single()
        assertEquals("Milk", d.name); assertEquals(7, d.every); assertEquals(today.minusDays(7), d.last)
    }

    @Test fun notYetDueOrLongGivenUp() {
        assertTrue(names(listOf(p("Eggs", 30), p("Eggs", 16), p("Eggs", 2))).isEmpty())
        assertTrue(names(listOf(p("Yogurt", 90), p("Yogurt", 83), p("Yogurt", 76))).isEmpty())
    }

    @Test fun twoPurchasesOrNoRhythmAreNoHabit() {
        assertTrue(names(listOf(p("Butter", 40), p("Butter", 20))).isEmpty())
        assertTrue(names(listOf(p("Honey", 200), p("Honey", 197), p("Honey", 90), p("Honey", 80), p("Honey", 30))).isEmpty())
        assertTrue("things that last are never due", names(listOf(p("Lamp", 21, cat = Category.entries.first { it.kind == Kind.DURABLE }), p("Lamp", 14, cat = Category.entries.first { it.kind == Kind.DURABLE }), p("Lamp", 7, cat = Category.entries.first { it.kind == Kind.DURABLE }))).isEmpty())
    }

    @Test fun twiceAsMuchLastsTwiceAsLong() {
        assertTrue(names(listOf(p("Rice", 30), p("Rice", 20), p("Rice", 10, qty = 2.0))).isEmpty())
        // The same two, split into rows because one of them is used up.
        assertTrue(names(listOf(p("Rice", 30), p("Rice", 20), p("Rice", 10), p("Rice", 10))).isEmpty())
    }

    @Test fun theTripAddsUpWhatWasPaidLast() {
        val all = listOf(p("Whole Milk", 30, 2.50), p("Whole Milk", 5, 3.00), p("Eggs", 5, 2.00), p("Chocolate Milk", 2, 9.00))
        val t = Habits.trip(all, listOf("Milk", "Eggs", "Saffron"), today)!!
        assertEquals(5.00, t.total, 0.001); assertEquals(2, t.known); assertEquals(3, t.of); assertNull(t.cheapest)
        assertNull(Habits.trip(all, listOf("Saffron"), today))
    }

    @Test fun theCheapestStoreForAllOfIt() {
        val all = listOf(
            p("Milk", 20, 3.00, store = "Kroger"), p("Eggs", 20, 4.00, store = "Kroger"), p("Bread", 20, 2.00, store = "Kroger"),
            p("Milk", 5, 5.00, 2.0), p("Eggs", 5, 2.00), // $2.50 each at Aldi, which never sold the bread
            p("Bread", 3, 9.00, store = "Bakery"),
        )
        val t = Habits.trip(all, listOf("Milk", "Eggs", "Bread"), today)!!
        assertEquals(16.00, t.total, 0.001)
        // Kroger: two milks for 6, eggs 4, bread 2. Aldi: 5 + 2, and the bread for 9.
        assertEquals("Kroger", t.cheapest); assertEquals(12.00, t.cheapestTotal, 0.001)
    }
}
