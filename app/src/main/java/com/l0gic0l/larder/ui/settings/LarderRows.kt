@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.l0gic0l.larder.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.l0gic0l.larder.ai.OldModel
import com.l0gic0l.larder.ui.MainViewModel
import com.l0gic0l.larder.ui.Tab

/*
 * The rows of Settings that only Larder has.
 */

/** A setting with a button of its own at the end. */
@Composable
internal fun ButtonRow(title: String, subtitle: String, icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    RowFrame(title, subtitle, icon) {
        FilledTonalButton(onClick, enabled = enabled, shapes = ButtonDefaults.shapes()) { Text(label) }
    }
}

/** The tab Larder opens on. */
@Composable
internal fun StartTabRow(current: String, onPick: (Tab) -> Unit) {
    Column {
        RowFrame("Open on", "The page Larder starts with", Icons.Rounded.Home)
        FlowRow(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tab.entries.forEach { t -> FilterChip(current == t.name, { onPick(t) }, label = { Text(t.label) }) }
        }
    }
}

@Composable
internal fun RemindDaysRow(saved: Int, onChange: (Int) -> Unit) {
    var days by remember(saved) { mutableIntStateOf(saved) }
    SliderRow("Warn before food expires", if (days == 0) "On the day" else "$days day${if (days == 1) "" else "s"} before", Icons.Rounded.Timer, days, 0..7, { days = it }) { onChange(days) }
}

@Composable
internal fun ReminderHourRow(saved: Int, onChange: (Int) -> Unit) {
    var hour by remember(saved) { mutableIntStateOf(saved) }
    val time = "%d:00 %s".format(if (hour % 12 == 0) 12 else hour % 12, if (hour < 12) "AM" else "PM")
    SliderRow("Daily reminder", "At $time", Icons.Rounded.Notifications, hour, 5..21, { hour = it }) { onChange(hour) }
}

/** A whole number picked with a slider; it is saved when the finger lifts. */
@Composable
private fun SliderRow(title: String, value: String, icon: ImageVector, at: Int, range: IntRange, onSlide: (Int) -> Unit, onDone: () -> Unit) {
    Column {
        RowFrame(title, value, icon)
        Slider(
            at.toFloat(), { onSlide(it.toInt()) }, Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp).semantics { contentDescription = title },
            valueRange = range.first.toFloat()..range.last.toFloat(), steps = range.last - range.first - 1, onValueChangeFinished = onDone,
        )
    }
}

/** The last backup, with buttons to make one now and to restore an earlier one. */
@Composable
internal fun BackUpRow(state: SettingsState, failed: Boolean, act: SettingsActions) {
    Column {
        RowFrame("Backups in the folder", state.lastBackup, Icons.Rounded.Save, warning = failed)
        FlowRow(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(act.backUpNow, enabled = state.folder != null && !state.backingUp, shapes = ButtonDefaults.shapes()) { Text(if (state.backingUp) "Backing up…" else "Back up now") }
            OutlinedButton(act.restoreFromFolder, enabled = state.folder != null, shapes = ButtonDefaults.shapes()) { Text("Restore…") }
        }
    }
}

/** The app that holds the model: the way to it, and how it is doing. */
@Composable
internal fun TritomiteRow(vm: MainViewModel, onOpen: () -> Unit) {
    val t by vm.tritomite.collectAsStateWithLifecycle()
    val status = when {
        !t.here -> "Not installed. It holds the AI model (2.6 GB) for all your apps."
        !t.writes -> "Installed, but it has no model that writes yet"
        t.loading -> "Loading ${t.model}…"
        t.runsOn != null -> "${t.model}, ready on the ${t.runsOn}"
        else -> "${t.model}, loads on first use"
    }
    RowFrame("Tritomite", status, Icons.Rounded.AutoAwesome, active = t.writes) {
        FilledTonalButton(onOpen, shapes = ButtonDefaults.shapes()) { Text(if (!t.here) "Get it" else if (!t.writes) "Get the model" else "Open") }
    }
}

/** The model that Larder up to 1.2.0 kept for itself, until Tritomite has it. */
@Composable
internal fun OldModelRow(vm: MainViewModel, old: OldModel) {
    Column {
        when (old) {
            is OldModel.Moving -> {
                RowFrame("Moving your model to Tritomite", "Nothing is downloaded again", Icons.Rounded.DriveFileMove)
                LinearWavyProgressIndicator(progress = { if (old.total > 0) old.done.toFloat() / old.total else 0f }, modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 18.dp))
            }
            is OldModel.Failed -> RowFrame("Your model could not be moved", old.reason, Icons.Rounded.DriveFileMove, warning = true)
            else -> RowFrame("Larder's own copy", "%.1f GB. It moves to Tritomite by itself once that is installed, without a new download.".format(((old as? OldModel.Waiting)?.bytes ?: 0) / 1e9), Icons.Rounded.DriveFileMove)
        }
        if (old !is OldModel.Moving) FlowRow(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (old is OldModel.Failed) FilledTonalButton({ vm.moveOldModel() }, shapes = ButtonDefaults.shapes()) { Text("Try again") }
            OutlinedButton({ vm.deleteOldModel() }, shapes = ButtonDefaults.shapes()) { Text("Delete it") }
        }
    }
}

/** A try-out. */
@Composable
internal fun TestRow(vm: MainViewModel) {
    val t by vm.tritomite.collectAsStateWithLifecycle()
    val test by vm.testResult.collectAsStateWithLifecycle()
    Column {
        ButtonRow("Test the model", "Asks it about a line of a receipt", Icons.Rounded.Science, "Test", enabled = t.writes) { vm.testModel() }
        test?.let { Text(it, Modifier.padding(start = 70.dp, end = 14.dp, bottom = 14.dp), style = MaterialTheme.typography.bodySmall) }
    }
}
