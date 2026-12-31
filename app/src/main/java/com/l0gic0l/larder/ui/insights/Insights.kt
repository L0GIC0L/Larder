package com.l0gic0l.larder.ui.insights

import com.l0gic0l.larder.ui.components.BudgetBar
import com.l0gic0l.larder.ui.components.growth
import com.l0gic0l.larder.ui.expressive.arriving
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l0gic0l.larder.ui.Stats
import com.l0gic0l.larder.ui.components.EmptyState
import com.l0gic0l.larder.ui.components.StatTile
import com.l0gic0l.larder.ui.components.asMoney
import com.l0gic0l.larder.ui.theme.LocalFreshness
import java.time.LocalDate
import java.time.YearMonth
import com.l0gic0l.larder.domain.PriceInsights
import com.l0gic0l.larder.ui.components.PriceChangeRow
import com.l0gic0l.larder.ui.components.StoreComparisonRow
import com.l0gic0l.larder.ui.theme.corner
import java.time.format.DateTimeFormatter

@Composable
fun InsightsScreen(stats: Stats, hasData: Boolean, prices: PriceInsights = PriceInsights(), budget: Int = 0, arrive: Boolean = false) {
    if (!hasData) {
        EmptyState("📊", "Nothing to chart yet", "Scan a few receipts to see your spending.")
        return
    }
    val panels = buildList<@Composable () -> Unit> {
        fun panel(title: String, content: @Composable () -> Unit) { add { Panel(title, content) } }
        if (budget > 0) {
            val today = LocalDate.now()
            val over = stats.monthSpend > budget
            panel("Budget · ${today.format(DateTimeFormatter.ofPattern("MMMM"))}") {
                Text("${stats.monthSpend.asMoney()} of ${budget.toDouble().asMoney()}", style = MaterialTheme.typography.headlineSmall)
                BudgetBar((stats.monthSpend / budget).toFloat(), over, arrive)
                Text(
                    budgetLeft(stats.monthSpend, budget, today),
                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        panel("Spending by month") { MonthBars(stats.byMonth, arrive) }
        if (stats.byCategory.isNotEmpty()) panel("By category · last 3 months") {
            val max = stats.byCategory.maxOf { it.second }.coerceAtLeast(0.01)
            stats.byCategory.take(10).forEach { (cat, total) -> BarRow("${cat.emoji} ${cat.label}", total, (total / max).toFloat(), arrive) }
        }
        if (stats.byStore.isNotEmpty()) panel("By store · last 3 months") {
            val max = stats.byStore.maxOf { it.second }.coerceAtLeast(0.01)
            stats.byStore.take(8).forEach { (store, total, visits) -> BarRow("$store ($visits)", total, (total / max).toFloat(), arrive) }
        }
        if (prices.comparisons.isNotEmpty()) panel("Cheaper elsewhere · last 6 months") {
            prices.comparisons.forEach { StoreComparisonRow(it) }
        }
        if (prices.changes.isNotEmpty()) panel("Price changes · last 2 months") {
            prices.changes.forEach { PriceChangeRow(it) }
        }
        panel("Food waste · last 90 days") {
            val total = stats.used90 + stats.wasted90
            if (total == 0) Text("Swipe food in the Pantry to mark it used or thrown out.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                val rate = stats.wasted90.toFloat() / total
                val f = LocalFreshness.current
                Text("${(rate * 100).toInt()}% thrown out", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { rate }, modifier = Modifier.fillMaxWidth().height(10.dp), color = f.onExpired, trackColor = f.fresh)
                Spacer(Modifier.height(8.dp))
                Text(
                    "${stats.used90} used · ${stats.wasted90} thrown out · ${stats.wastedValue90.asMoney()} wasted",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (stats.wastedMost.isNotEmpty()) {
                    Text("Thrown out most often", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                    stats.wastedMost.forEach { (name, times, cost) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            Text("$times times · ${cost.asMoney()}", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
    BoxWithConstraints {
        // Side by side when unfolded, one under the other when folded.
        val columns = if (maxWidth >= 640.dp) 2 else 1
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(if (arrive) Modifier.arriving(0) else Modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("This month", stats.monthSpend.asMoney(), Modifier.weight(1f), emphasis = true)
                StatTile("Last month", stats.lastMonthSpend.asMoney(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(columns) { column ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        panels.forEachIndexed { i, panel ->
                            if (i % columns == column) Box(if (arrive) Modifier.arriving(i + 1) else Modifier) { panel() }
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

/** "$88.00 left · 16 days to go", or "$12.00 over". */
internal fun budgetLeft(spent: Double, budget: Int, today: LocalDate): String {
    val left = budget - spent
    val days = today.lengthOfMonth() - today.dayOfMonth
    return if (left < 0) "${(-left).asMoney()} over"
    else "${left.asMoney()} left · " + if (days == 0) "last day" else "$days day${if (days == 1) "" else "s"} to go"
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Card(shape = corner(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** The name and the amount over their bar, so that a long name never runs into it. */
@Composable
private fun BarRow(label: String, value: Double, frac: Float, animate: Boolean) {
    val grown = growth(animate)
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(value.asMoney(), style = MaterialTheme.typography.labelLarge)
        }
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = round)
            drawRoundRect(bar, size = Size(size.width * (frac * grown()).coerceIn(0.03f, 1f), size.height), cornerRadius = round)
        }
    }
}

@Composable
private fun MonthBars(data: List<Pair<String, Double>>, animate: Boolean) {
    val grown = growth(animate)
    val now = YearMonth.now()
    val months = (5 downTo 0).map { now.minusMonths(it.toLong()) }
    val values = months.map { m -> data.firstOrNull { it.first == m.toString() }?.second ?: 0.0 }
    val max = values.maxOrNull()?.coerceAtLeast(0.01) ?: 1.0
    val bar = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.primaryContainer
    Column {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val slot = size.width / months.size
            val w = slot * 0.56f
            values.forEachIndexed { i, v ->
                val h = ((v / max).toFloat() * grown()).coerceIn(0f, 1f) * size.height
                drawRoundRect(
                    if (i == values.lastIndex) bar else dim,
                    topLeft = Offset(i * slot + (slot - w) / 2, size.height - h),
                    size = Size(w, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            months.forEachIndexed { i, m ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(m.format(DateTimeFormatter.ofPattern("MMM")), style = MaterialTheme.typography.labelMedium)
                        Text("$" + values[i].toInt(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
