package com.l0gic0l.larder.ui.shopping

import com.l0gic0l.larder.ui.components.StackRow
import com.l0gic0l.larder.ui.theme.corner
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import com.l0gic0l.larder.domain.Due
import com.l0gic0l.larder.domain.Trip
import com.l0gic0l.larder.ui.components.asMoney
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.l0gic0l.larder.data.ItemEntity
import com.l0gic0l.larder.data.ShoppingEntity
import com.l0gic0l.larder.domain.PriceInsights
import com.l0gic0l.larder.domain.Prices
import com.l0gic0l.larder.domain.StoreComparison
import com.l0gic0l.larder.ui.MainViewModel
import com.l0gic0l.larder.ui.components.unitLabel
import com.l0gic0l.larder.ui.components.EmptyState
import com.l0gic0l.larder.ui.components.SectionHeader

/** The list for a message to somebody else: in the order of the shelves, one thing in each line. */
internal fun listText(open: List<ShoppingEntity>): String = open.sortedBy { it.category.ordinal }.joinToString("\n") { "- ${it.name}" }

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Shopping list").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share the list"))
}

@Composable
fun ShoppingScreen(vm: MainViewModel, list: List<ShoppingEntity>, restock: List<ItemEntity>, prices: PriceInsights = PriceInsights(), due: List<Due> = emptyList(), trip: Trip? = null) {
    var text by rememberSaveable { mutableStateOf("") }
    val open = list.filter { !it.done }
    val done = list.filter { it.done }
    // In the store only the list counts: large rows, and a screen that stays on.
    var inStore by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(inStore) { view.keepScreenOn = inStore; onDispose { view.keepScreenOn = false } }
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp)) {
        if (!inStore) item {
            TextField(
                text, { text = it }, Modifier.fillMaxWidth().padding(16.dp),
                shape = corner(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
                placeholder = { Text("Milk, eggs, bread") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.addTyped(text); text = "" }),
                trailingIcon = { IconButton({ vm.addTyped(text); text = "" }, enabled = text.isNotBlank()) { Icon(Icons.Filled.Add, "Add") } },
            )
        }
        if (open.isNotEmpty() || inStore) item(key = "ways") {
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = if (inStore) 16.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(inStore, { inStore = !inStore }, { Text("In the store") }, leadingIcon = { Icon(if (inStore) Icons.Filled.Check else Icons.Filled.ShoppingCart, null, Modifier.size(18.dp)) })
                if (!inStore) AssistChip({ share(context, listText(open)) }, { Text("Share the list") }, leadingIcon = { Icon(Icons.Filled.Share, null, Modifier.size(18.dp)) })
            }
        }
        if (trip != null && !inStore) item(key = "trip") { TripCard(trip) }
        if (due.isNotEmpty() && !inStore) item(key = "due") {
            SectionHeader("Probably running low")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(due, key = { it.name }) { d ->
                    SuggestionChip({ vm.addShopping(d.name) }, label = { Text("${d.category.emoji} ${d.name}, every ${d.every} days") })
                }
            }
        }
        if (restock.isNotEmpty() && !inStore) item {
            SectionHeader("Recently used up")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(restock, key = { it.id }) { i ->
                    SuggestionChip({ vm.addShopping(i.name) }, label = { Text("${i.category.emoji} ${i.name}") })
                }
            }
        }
        if (open.isEmpty() && done.isEmpty()) item {
            EmptyState("📝", "List is empty", "Add things here or from any item. A scanned receipt ticks them off.")
        }
        if (open.isNotEmpty()) {
            val grouped = open.groupBy { it.category }.toSortedMap(compareBy { it.ordinal })
            grouped.forEach { (cat, l) ->
                item(key = "h-${cat.name}") { SectionHeader("${cat.emoji} ${cat.label}", l.size) }
                itemsIndexed(l, key = { _, s -> s.id }) { i, s -> ShopRow(vm, s, i, l.size, Modifier.animateItem(), if (inStore) null else prices.cheapestFor(s.name), inStore) }
            }
        }
        if (done.isNotEmpty()) {
            item(key = "done") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader("Done", done.size, Modifier.weight(1f))
                    TextButton(vm::clearDone, Modifier.padding(end = 12.dp)) { Text("Clear") }
                }
            }
            itemsIndexed(done, key = { _, s -> s.id }) { i, s -> ShopRow(vm, s, i, done.size, Modifier.animateItem(), large = inStore) }
        }
    }
}

/** What the list costs, going by what was paid before. */
@Composable
private fun TripCard(trip: Trip) = Card(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = corner(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text("About ${trip.total.asMoney()}", style = MaterialTheme.typography.headlineSmall)
        val missing = trip.of - trip.known
        Text(
            "At the prices you last paid" + when (missing) { 0 -> ""; 1 -> ", without 1 thing you have not bought before"; else -> ", without $missing things you have not bought before" },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (trip.cheapest != null) Text("Cheapest at ${trip.cheapest}: about ${trip.cheapestTotal.asMoney()}", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ShopRow(vm: MainViewModel, s: ShoppingEntity, index: Int, count: Int, modifier: Modifier, cheapest: StoreComparison? = null, large: Boolean = false) {
    StackRow(
        index, count, onClick = { vm.toggleShopping(s) }, modifier = modifier,
        leading = { Checkbox(s.done, { vm.toggleShopping(s) }) },
        headline = {
            Text(
                s.name, Modifier.padding(vertical = if (large) 10.dp else 0.dp),
                style = if (large) MaterialTheme.typography.headlineSmall else LocalTextStyle.current,
                textDecoration = if (s.done) TextDecoration.LineThrough else null,
                color = if (s.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        },
        supporting = cheapest?.let { c ->
            {
                val same = Prices.key(c.cheapest.name) == Prices.key(s.name)
                Text("Cheapest lately at ${c.cheapest.store}: ${c.cheapest.unitLabel()}" + if (same) "" else " (${c.cheapest.name})")
            }
        },
        trailing = if (large) null else ({ IconButton({ vm.deleteShopping(s) }) { Icon(Icons.Filled.Close, "Remove") } }),
    )
}
