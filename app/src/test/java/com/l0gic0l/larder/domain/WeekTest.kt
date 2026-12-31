package com.l0gic0l.larder.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeekTest {
    private val today = LocalDate.of(2026, 12, 31)
    private var id = 0L
    private fun food(name: String, cat: Category, days: Long?) = Ingredient(++id, name, cat, days?.let(today::plusDays))
    private val pantry = listOf(
        food("Boneless Chicken Breast", Category.POULTRY, 2), food("Broccoli", Category.PRODUCE, 4), food("Large Eggs", Category.EGGS, 20),
        food("Cheddar", Category.CHEESE, 25), food("Sandwich Bread", Category.BAKERY, 5), food("Basmati Rice", Category.GRAINS, 500),
        food("Spaghetti", Category.GRAINS, 400), food("Marinara Pasta Sauce", Category.CANNED, 300), food("Whole Milk", Category.DAIRY, 6),
    )

    @Test fun usesWhatGoesFirstAndNothingTwice() {
        val week = Week.plan(pantry, emptyList(), today)
        assertEquals(7, week.size); assertEquals(today.plusDays(6), week.last().day)
        assertTrue("the chicken is for today", week[0].idea!!.uses.any { it.name == "Boneless Chicken Breast" })
        val meals = week.mapNotNull { it.idea }
        assertEquals("no meal twice", meals.size, meals.map { it.name }.toSet().size)
        val fresh = meals.flatMap { it.uses }.filter { it.expires!!.isBefore(today.plusDays(26)) }
        assertEquals("fresh food is eaten once", fresh.size, fresh.toSet().size)
        for (d in week) d.idea?.uses?.forEach { assertTrue("${it.name} is still good on ${d.day}", !it.expires!!.isBefore(d.day)) }
    }

    @Test fun aMealOfOnesOwnFillsAnEmptyDay() {
        val week = Week.plan(emptyList(), listOf("Carbonara" to listOf("Pasta", "Bacon")), today)
        assertEquals("Carbonara", week[0].idea!!.name); assertEquals(listOf("Pasta", "Bacon"), week[0].missing)
        assertNull(week[1].idea)
        assertEquals("Give me a quick carbonara recipe. Keep it short.", CookIdeas.recipePrompt(week[0].idea!!))
    }

    @Test fun somethingElseInstead() {
        val first = Week.plan(pantry, emptyList(), today)[0].idea!!.name
        assertTrue(Week.plan(pantry, emptyList(), today, without = setOf(first)).none { it.idea?.name == first })
    }
}
