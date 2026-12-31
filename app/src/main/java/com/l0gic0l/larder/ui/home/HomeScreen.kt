package com.l0gic0l.larder.ui.home

import com.l0gic0l.larder.ui.components.ScanReceiptButton
import com.l0gic0l.larder.ui.components.BudgetBar
import com.l0gic0l.larder.ui.expressive.arriving
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.l0gic0l.larder.data.MealEntity
import com.l0gic0l.larder.domain.MealCheck
import com.l0gic0l.larder.domain.Meals
import com.l0gic0l.larder.domain.DayPlan
import com.l0gic0l.larder.domain.Ingredient
import com.l0gic0l.larder.domain.Kind
import com.l0gic0l.larder.domain.Week
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l0gic0l.larder.data.ItemEntity
import com.l0gic0l.larder.data.Overview
import com.l0gic0l.larder.data.ShoppingEntity
import com.l0gic0l.larder.domain.CookIdea
import com.l0gic0l.larder.domain.ItemStatus
import com.l0gic0l.larder.ui.MainViewModel
import com.l0gic0l.larder.ui.Stats
import com.l0gic0l.larder.ui.Tab
import com.l0gic0l.larder.ui.components.CategoryBadge
import com.l0gic0l.larder.ui.components.EmojiBadge
import com.l0gic0l.larder.ui.components.EmptyState
import com.l0gic0l.larder.ui.components.ExpiryPill
import com.l0gic0l.larder.ui.components.asMoney
import com.l0gic0l.larder.ui.components.relativeDays
import com.l0gic0l.larder.ui.insights.budgetLeft
import com.l0gic0l.larder.ui.motion.pressScale
import com.l0gic0l.larder.ui.pantry.SwipeRow
import com.l0gic0l.larder.ui.pantry.UndoBar
import com.l0gic0l.larder.ui.theme.corner
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The dashboard: food to use soon, what to cook with it, return windows, the shopping list and this month's spending. */
@Composable
fun HomeScreen(
    vm: MainViewModel,
    undo: UndoBar,
    overview: Overview?,
    /** Everything in stock, to find the food a cooked meal used. */
    stock: List<ItemEntity>,
    shopping: List<ShoppingEntity>,
    stats: Stats,
    budget: Int,
    empty: Boolean,
    hasReceipts: Boolean,
    onOpenItem: (ItemEntity) -> Unit,
    onGo: (Tab) -> Unit,
    onCook: (CookIdea) -> Unit,
    onMoreIdeas: () -> Unit,
    onScan: () -> Unit,
    /** The cards rise into place: only the first time Home is shown, not after every change of tab. */
    arrive: Boolean = false,
    meals: List<Pair<MealEntity, MealCheck>> = emptyList(),
) {
    if (empty) {
        EmptyState("🧺", "Nothing in stock yet", "Scan a grocery receipt to see what to use up and cook.") {
            ScanReceiptButton(onScan)
        }
        return
    }
    if (overview == null) return
    // One column folded, two side by side unfolded.
    @Composable
    fun Arriving(index: Int, content: @Composable () -> Unit) = Box(if (arrive) Modifier.arriving(index) else Modifier) { content() }
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(320.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalItemSpacing = 12.dp,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "soon") { Arriving(0) { UseSoonCard(vm, undo, overview, onOpenItem, onGo) } }
        // Each one as if swiped: on the shopping list if that's switched on, and all back with Undo.
        val cooked = { meal: String, used: List<Long>, keep: Boolean ->
            val food = stock.filter { it.id in used }
            food.forEach { vm.setStatus(it, ItemStatus.USED) }
            val left = if (keep) vm.keepLeftover(meal) else null
            val gone = when (food.size) { 0 -> ""; 1 -> "${food[0].name}: used up"; else -> "${food.size} items used up" }
            undo.show(listOf(gone, if (keep) "leftovers in the fridge" else "").filter { it.isNotEmpty() }.joinToString(", ").replaceFirstChar(Char::uppercase)) { food.forEach(vm::restore); left?.let(vm::undoLeftover) }
        }
        item(key = "cook") { Arriving(1) { CookCard(vm, overview.ideas, stock, meals.map { it.first }, onCook, onMoreIdeas, cooked) } }
        item(key = "meals") { Arriving(2) { MealsCard(vm, meals, shopping.filter { !it.done }, cooked) } }
        if (overview.returns.isNotEmpty()) item(key = "returns") { Arriving(3) { ReturnsCard(overview.returns, onOpenItem) } }
        item(key = "list") { Arriving(4) { ShoppingCard(shopping.filter { !it.done }) { onGo(Tab.LIST) } } }
        if (hasReceipts) item(key = "month") { Arriving(5) { MonthCard(stats, budget, arrive) { onGo(Tab.INSIGHTS) } } }
    }
}

@Composable
private fun UseSoonCard(vm: MainViewModel, undo: UndoBar, o: Overview, onOpenItem: (ItemEntity) -> Unit, onGo: (Tab) -> Unit) {
    HomeCard("Use soon", count = o.useSoon.size) {
        if (o.useSoon.isEmpty()) Note("Nothing due in the next ${Overview.SOON_DAYS} days.")
        o.useSoon.take(SHOWN).forEach { item ->
            // Swiped like in the pantry: right for used up, left for thrown out. Keyed, so a row's swipe stays with its food.
            key(item.id) {
                SwipeRow(vm, item, undo, RectangleShape) {
                    Line(
                        item.name, onClick = { onOpenItem(item) }, leading = { CategoryBadge(item.category, 36.dp) }, trailing = { ExpiryPill(item) },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }
            }
        }
        if (o.useSoon.size > SHOWN) TextButton({ onGo(Tab.PANTRY) }, Modifier.padding(start = 8.dp)) { Text("See all ${o.useSoon.size}") }
        if (o.pastDate > 0) {
            Line(
                o.pastDateNote.orEmpty(),
                onClick = { onGo(Tab.PANTRY) },
                leading = { Icon(Icons.Filled.ErrorOutline, null, Modifier.padding(horizontal = 6.dp), tint = MaterialTheme.colorScheme.error) },
            )
        }
    }
}

@Composable
private fun CookCard(vm: MainViewModel, ideas: List<CookIdea>, stock: List<ItemEntity>, own: List<MealEntity>, onCook: (CookIdea) -> Unit, onMore: () -> Unit, onCooked: (String, List<Long>, Boolean) -> Unit) {
    var cooked by remember { mutableStateOf<CookIdea?>(null) }
    var week by rememberSaveable { mutableStateOf(false) }
    HomeCard("What to cook") {
        if (ideas.isEmpty()) Note("No ideas from what's in stock yet.")
        ideas.forEach { idea ->
            Line(
                idea.name,
                supporting = idea.uses.joinToString(" · ") { it.name },
                onClick = { onCook(idea) },
                leading = { EmojiBadge(idea.emoji, 36.dp) },
                trailing = {
                    TextButton({ cooked = idea }, Modifier.semantics { contentDescription = "Cooked ${idea.name}" }) { Text("Cooked") }
                },
            )
        }
        FlowRow(Modifier.padding(start = 8.dp)) {
            TextButton(onMore) {
                Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("More ideas")
            }
            TextButton({ week = true }) {
                Icon(Icons.Filled.DateRange, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Plan a week")
            }
        }
    }
    if (week) WeekSheet(vm, stock, own, { week = false }) { week = false; onCook(it) }
    cooked?.let { idea -> CookedDialog(idea, onDismiss = { cooked = null }) { ids, keep -> cooked = null; onCooked(idea.name, ids, keep) } }
}

/** Seven days of meals from what is there. It is worked out anew each time, so it always fits the pantry. */
@Composable
private fun WeekSheet(vm: MainViewModel, stock: List<ItemEntity>, own: List<MealEntity>, onDismiss: () -> Unit, onCook: (CookIdea) -> Unit) = ModalBottomSheet(onDismiss) {
    var without by remember { mutableStateOf(emptySet<String>()) }
    val today = LocalDate.now()
    val plan by produceState<List<DayPlan>?>(null, stock, own, without) {
        value = withContext(Dispatchers.Default) {
            Week.plan(stock.filter { it.kind == Kind.FOOD }.map { Ingredient(it.id, it.name, it.category, it.expiryDate) }, own.map { it.name to it.things }, today, without)
        }
    }
    val days = plan ?: return@ModalBottomSheet
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Text("A week of meals", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.headlineSmall)
        Note("From what you have, with what goes first eaten first.")
        val format = DateTimeFormatter.ofPattern("EEEE")
        days.forEach { d ->
            val name = when (d.day) { today -> "Today"; today.plusDays(1) -> "Tomorrow"; else -> d.day.format(format) }
            val idea = d.idea
            if (idea == null) ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent), overlineContent = { Text(name) },
                headlineContent = { Text("Nothing left to cook from", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            ) else ListItem(
                modifier = Modifier.clickable { onCook(idea) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { EmojiBadge(idea.emoji, 40.dp) },
                overlineContent = { Text(name) },
                headlineContent = { Text(idea.name) },
                supportingContent = { Text(if (d.missing.isEmpty()) idea.uses.joinToString(" · ") { it.name } else "Missing: " + d.missing.joinToString()) },
                trailingContent = { IconButton({ without = without + idea.name }) { Icon(Icons.Filled.Refresh, "Something else than ${idea.name}") } },
            )
        }
        val missing = days.flatMap { it.missing }.distinct()
        if (missing.isNotEmpty()) TextButton({ missing.forEach(vm::addShopping); onDismiss() }, Modifier.padding(start = 12.dp)) { Text("Put what is missing on the list") }
    }
}

/** The meals of one's own: whether everything is there, or what to buy for them. */
@Composable
private fun MealsCard(vm: MainViewModel, meals: List<Pair<MealEntity, MealCheck>>, listed: List<ShoppingEntity>, onCooked: (String, List<Long>, Boolean) -> Unit) {
    var cooked by remember { mutableStateOf<CookIdea?>(null) }
    var editing by remember { mutableStateOf<MealEntity?>(null) }
    HomeCard("Your meals") {
        if (meals.isEmpty()) Note("Add what you like to cook, and Larder tells you what is missing for it.")
        meals.forEach { (meal, check) ->
            val open = check.missing.filter { m -> listed.none { it.name.equals(m, ignoreCase = true) } }
            Line(
                meal.name,
                supporting = when {
                    check.missing.isEmpty() -> "Everything is there"
                    open.isEmpty() -> "The rest is on the list"
                    else -> "Missing: " + open.joinToString()
                },
                onClick = { editing = meal },
                leading = { EmojiBadge("🍽️", 36.dp) },
                trailing = {
                    if (check.missing.isEmpty()) TextButton({ cooked = CookIdea(meal.name, "🍽️", check.uses) }, Modifier.semantics { contentDescription = "Cooked ${meal.name}" }) { Text("Cooked") }
                    else if (open.isNotEmpty()) TextButton({ open.forEach(vm::addShopping) }, Modifier.semantics { contentDescription = "Put what ${meal.name} needs on the list" }) { Text("To the list") }
                },
            )
        }
        TextButton({ editing = MealEntity(name = "", needs = "") }, Modifier.padding(start = 8.dp)) {
            Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add a meal")
        }
    }
    cooked?.let { idea -> CookedDialog(idea, onDismiss = { cooked = null }) { ids, keep -> cooked = null; onCooked(idea.name, ids, keep) } }
    editing?.let { m -> MealDialog(m, { editing = null }, { editing = null; vm.deleteMeal(m) }) { editing = null; vm.saveMeal(it) } }
}

@Composable
private fun MealDialog(meal: MealEntity, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (MealEntity) -> Unit) {
    var name by rememberSaveable(meal.id) { mutableStateOf(meal.name) }
    var needs by rememberSaveable(meal.id) { mutableStateOf(meal.things.joinToString()) }
    val things = Meals.things(needs)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (meal.id == 0L) "Add a meal" else "Change the meal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                OutlinedTextField(needs, { needs = it }, Modifier.fillMaxWidth(), label = { Text("What it needs") }, supportingText = { Text("With commas: pasta, eggs, bacon") }, maxLines = 5)
            }
        },
        confirmButton = { TextButton({ onSave(meal.copy(name = name.trim(), needs = things.joinToString("\n"))) }, enabled = name.isNotBlank() && things.isNotEmpty()) { Text("Save") } },
        dismissButton = {
            if (meal.id != 0L) TextButton(onDelete) { Text("Delete") }
            TextButton(onDismiss) { Text("Cancel") }
        },
    )
}

/** After cooking: tick the food that's finished. Nothing is ticked to start with; most meals leave some eggs or cheese. */
@Composable
private fun CookedDialog(idea: CookIdea, onDismiss: () -> Unit, onDone: (List<Long>, Boolean) -> Unit) {
    var keep by remember(idea) { mutableStateOf(false) }
    var ticked by remember(idea) { mutableStateOf(emptySet<Long>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(idea.name) },
        text = {
            Column {
                Text("Tick what's used up.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                idea.uses.forEach { food -> Tick(food.name, food.id in ticked) { on -> ticked = if (on) ticked + food.id else ticked - food.id } }
                Spacer(Modifier.height(12.dp))
                Tick("Some is left. Put it in the fridge for ${Meals.LEFTOVER_DAYS} days.", keep) { keep = it }
            }
        },
        confirmButton = { TextButton({ onDone(ticked.toList(), keep) }, enabled = keep || ticked.isNotEmpty()) { Text("Done") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Tick(text: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(on, onCheckedChange = null)
    Spacer(Modifier.width(12.dp))
    Text(text, maxLines = 3, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ReturnsCard(returns: List<ItemEntity>, onOpenItem: (ItemEntity) -> Unit) {
    val day = DateTimeFormatter.ofPattern("MMM d")
    HomeCard("Return windows", count = returns.size) {
        returns.take(SHOWN).forEach { item ->
            val by = item.returnBy ?: return@forEach
            Line(
                item.name,
                supporting = "Return by ${by.format(day)}",
                onClick = { onOpenItem(item) },
                leading = { CategoryBadge(item.category, 36.dp) },
                trailing = { Pill(relativeDays(by)) },
            )
        }
    }
}

@Composable
private fun ShoppingCard(open: List<ShoppingEntity>, onClick: () -> Unit) {
    HomeCard("Shopping list", count = open.size, onClick = onClick) {
        Note(if (open.isEmpty()) "Nothing on the list." else open.take(5).joinToString(" · ") { it.name } + if (open.size > 5) " …" else "")
    }
}

@Composable
private fun MonthCard(stats: Stats, budget: Int, animate: Boolean, onClick: () -> Unit) {
    val today = LocalDate.now()
    HomeCard("Spent in ${today.format(DateTimeFormatter.ofPattern("MMMM"))}", onClick = onClick) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stats.monthSpend.asMoney(), style = MaterialTheme.typography.headlineSmall)
            if (budget > 0) {
                val over = stats.monthSpend > budget
                BudgetBar((stats.monthSpend / budget).toFloat(), over, animate)
                Text(
                    budgetLeft(stats.monthSpend, budget, today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (stats.lastMonthSpend > 0) {
                Text("${stats.lastMonthSpend.asMoney()} last month", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private const val SHOWN = 5

@Composable
private fun HomeCard(title: String, count: Int = 0, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (count > 0) Pill("$count")
            }
            content()
        }
    }
    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        Card(onClick = onClick, modifier = Modifier.pressScale(interaction, to = 0.97f), shape = corner(24.dp), colors = colors, interactionSource = interaction, content = body)
    } else Card(shape = corner(24.dp), colors = colors, content = body)
}

@Composable
private fun Line(
    text: String,
    supporting: String? = null,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    /** Solid under a swipe, so the colour behind shows only where the row has moved away. */
    color: Color = Color.Transparent,
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = color),
        leadingContent = leading,
        headlineContent = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = supporting?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        trailingContent = trailing,
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Pill(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer, shape = MaterialTheme.shapes.extraLarge) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}
