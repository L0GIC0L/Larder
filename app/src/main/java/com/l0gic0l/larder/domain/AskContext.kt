package com.l0gic0l.larder.domain

import java.time.LocalDate

/**
 * What the AI is told about the household. Question, knowledge and answer share the 4096 tokens of the model, so a full pantry
 * doesn't fit: what the question names comes first, then the food that goes off soonest, and what is left out is counted.
 */
object AskContext {
    /** Characters for the knowledge, about 2200 tokens. The rest is for the talk so far and the answer. */
    const val ROOM = 6500
    private const val TALK = 2400

    class Part(val title: String, val rows: List<String>, val share: Double)

    fun build(today: LocalDate, question: String, parts: List<Part>, room: Int = ROOM): String {
        val asked = keywords(question)
        // What the question names goes to the front, in the order it had.
        val sorted = parts.map { p -> p.rows.sortedByDescending { r -> asked.any { it in keywords(r.substringBefore('|')) } } }
        val taken = IntArray(parts.size)
        val used = IntArray(parts.size)
        fun fill(i: Int, limit: Int) {
            while (taken[i] < sorted[i].size && used[i] + sorted[i][taken[i]].length + 3 <= limit) used[i] += sorted[i][taken[i]++].length + 3
        }
        parts.indices.forEach { fill(it, (room * parts[it].share).toInt()) }
        // Room that one part doesn't need goes to the others.
        parts.indices.forEach { fill(it, used[it] + room - used.sum()) }
        return buildString {
            appendLine("You are Larder, a concise household assistant living on the user's phone. Today is $today.")
            appendLine("Answer using ONLY the inventory and receipts below. If something is not listed, say so. Keep answers short and practical.")
            parts.forEachIndexed { i, p ->
                appendLine()
                appendLine(p.title)
                // In their own order again.
                val chosen = sorted[i].take(taken[i]).toSet()
                p.rows.filter { it in chosen }.forEach { appendLine("- $it") }
                val left = p.rows.count { it !in chosen }
                if (left > 0) appendLine("(and $left more that don't fit here)")
                if (p.rows.isEmpty()) appendLine("(none)")
            }
        }
    }

    /** The last turns of the talk that fit, whole ones only. */
    fun recent(turns: List<Pair<String, String>>, room: Int = TALK): List<Pair<String, String>> {
        var used = 0
        return turns.takeLastWhile { (a, b) -> used += a.length + b.length; used <= room }
    }

    private val plain = setOf("what", "which", "with", "have", "from", "that", "this", "when", "where", "there", "many", "much", "food", "item", "recipe", "quick", "give", "keep", "short", "use")
    private fun keywords(s: String) = Prices.key(s).split(' ').filter { it.length > 2 && it !in plain }.toSet()
}
