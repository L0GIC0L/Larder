package com.l0gic0l.larder.domain

/**
 * Whether something bought is what the shopping list asked for: "Milk" is ticked off by "Whole Milk 1 gal", but not by "Milk
 * Chocolate" or "Coconut Milk". A list that asks for more than the receipt says stays open: "Oat Milk" isn't "Milk".
 */
object ListMatch {
    /** Words at the end of a name that say how something comes, not what it is: "Eggs, Grade A Large". */
    private val manner = setOf(
        "large", "medium", "small", "jumbo", "mini", "grade", "a", "aa", "organic", "fresh", "sliced", "shredded", "whole", "diced", "reduced", "low",
        "fat", "free", "lowfat", "nonfat", "skim", "unsalted", "salted", "boneless", "skinless", "frozen", "family", "size", "value", "bag", "box", "can",
        "bottle", "jar", "carton", "dozen", "dz", "natural", "raw", "ripe", "plain", "original", "unsweetened", "sweetened", "bunch", "bulk", "loose",
    )

    /** Two words that are something else than the second one alone. */
    private val another = setOf(
        "peanut butter", "almond butter", "cashew butter", "apple butter", "cookie butter", "body butter", "ice cream", "sour cream", "whipped cream",
        "shaving cream", "cream cheese", "cottage cheese", "coconut milk", "almond milk", "oat milk", "soy milk", "cashew milk", "chocolate milk",
        "condensed milk", "evaporated milk", "sweet potato", "green bean", "coffee bean", "jelly bean", "vanilla bean", "green onion", "corn dog",
        "garlic bread", "banana bread", "coconut water", "tonic water", "dish soap", "bell pepper", "banana pepper", "chili pepper", "black pepper",
        "coconut oil", "motor oil", "corn chip", "chocolate chip", "wood chip", "rice cake", "crab cake", "paper towel", "wine vinegar", "cauliflower rice",
        "fruit salad", "pasta salad", "potato salad", "tomato sauce", "tomato paste", "apple sauce", "apple juice", "orange juice",
    )

    fun fits(listed: String, bought: String): Boolean {
        val want = words(listed)
        if (want.isEmpty()) return false
        val got = words(bought)
        if (got == want) return true
        if (!got.containsAll(want)) return false
        val head = want.last()
        // "Tomatoes, Diced" is named before the comma.
        val names = listOf(got, words(bought.substringBefore(','))).filter { it.isNotEmpty() }
        return names.any { n ->
            val main = n.dropLastWhile { it in manner && it != head }
            main.lastOrNull() == head && "${main.getOrNull(main.size - 2)} $head".let { it !in another || it in want.zipWithNext { a, b -> "$a $b" } }
        }
    }

    private fun words(name: String) = Prices.key(name.lowercase().substringBefore(" with ")).split(' ').filter { it.isNotBlank() }
}
