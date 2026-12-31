package com.l0gic0l.larder.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskContextTest {
    private val day = LocalDate.of(2026, 12, 31)
    private fun parts(food: Int, things: Int) = listOf(
        AskContext.Part("FOOD", List(food) { "Food number$it Family Size | Fridge | 2027-01-02" }, 0.6),
        AskContext.Part("THINGS", List(things) { "Thing number$it | Tools | 2026-01-02 | Some Store | 12.00" } + "Cordless Drill | Tools | 2020-01-02 | Some Store | 80.00", 0.28),
        AskContext.Part("RECEIPTS", listOf("Aldi | 2026-12-30 | 40.00"), 0.12),
    )

    @Test fun aSmallHouseholdIsToldWhole() {
        val text = AskContext.build(day, "What can I cook?", parts(20, 10))
        assertTrue("Food number19 " in text && "Cordless Drill" in text && "Aldi" in text)
        assertFalse("don't fit" in text)
    }

    @Test fun aLargeOneFitsAndKeepsWhatWasAskedFor() {
        val text = AskContext.build(day, "When did I buy the drill?", parts(400, 300))
        assertTrue("${text.length}", text.length < AskContext.ROOM + 600)
        assertTrue("Cordless Drill" in text)
        assertTrue("the soonest food is there", "Food number0 " in text)
        assertTrue(Regex("and \\d+ more that don't fit").findAll(text).count() == 2)
    }

    @Test fun roomThatIsNotNeededGoesToOthers() {
        val few = AskContext.build(day, "?", parts(400, 0))
        val many = AskContext.build(day, "?", parts(400, 300))
        assertTrue(Regex("- Food").findAll(few).count() > Regex("- Food").findAll(many).count())
    }

    @Test fun onlyWholeTurnsAreRemembered() {
        val turns = listOf("a" to "x".repeat(2000), "b" to "y".repeat(1500), "c" to "z".repeat(500))
        assertEquals(listOf("b", "c"), AskContext.recent(turns).map { it.first })
        assertEquals(emptyList<Any>(), AskContext.recent(listOf("a" to "x".repeat(9000))))
    }
}
