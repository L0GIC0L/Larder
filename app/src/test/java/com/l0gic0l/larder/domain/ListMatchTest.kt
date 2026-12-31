package com.l0gic0l.larder.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ListMatchTest {
    private fun yes(listed: String, bought: String) = assertEquals("$listed, bought $bought", true, ListMatch.fits(listed, bought))
    private fun no(listed: String, bought: String) = assertEquals("$listed, bought $bought", false, ListMatch.fits(listed, bought))

    @Test fun whatWasMeantIsTickedOff() {
        yes("Eggs", "Large Eggs 12ct"); yes("eggs", "Eggs, Grade A Large"); yes("Milk", "2% Reduced Fat Milk 1 gal"); yes("Bread", "Whole Wheat Bread 20 oz")
        yes("Strawberries", "Organic Strawberry 16 oz"); yes("Tomatoes", "Tomatoes, Diced"); yes("Potato", "Russet Potatoes 5 lb"); yes("oat milk", "Vanilla Oat Milk")
        yes("Peanut butter", "Creamy Peanut Butter 16oz"); yes("Yogurt", "Greek Yogurt with Honey"); yes("Cheddar cheese", "Sharp Cheddar Cheese Shredded")
        yes("Cookies", "Chocolate Chip Cookies"); yes("Bananas", "Bananas")
    }

    @Test fun somethingElseIsNot() {
        no("Milk", "Milk Chocolate Bar"); no("Milk", "Coconut Milk"); no("Butter", "Peanut Butter"); no("Oat milk", "Whole Milk"); no("Eggs", "Egg Noodles")
        no("Cream", "Ice Cream"); no("Potatoes", "Sweet Potatoes"); no("", "Milk"); no("12", "Milk"); no("Bread", "Bread Crumbs"); no("Tomatoes", "Tomato Sauce")
    }
}
