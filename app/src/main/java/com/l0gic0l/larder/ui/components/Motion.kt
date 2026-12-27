package com.l0gic0l.larder.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.l0gic0l.larder.ui.expressive.pressedStackShape
import com.l0gic0l.larder.ui.motion.decorativeMotion

/** From 0 to 1 with a spring once this enters the screen, for a bar that grows into place. Always 1 with Reduce motion on or without [animate]. */
@Composable
fun growth(animate: Boolean = true): () -> Float {
    val moving = decorativeMotion() && animate
    val grown = remember { Animatable(if (moving) 0f else 1f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { grown.animateTo(1f, spec) }
    return { grown.value }
}

/** How much of a budget is spent, from 0 to 1. The wave lies flat with Reduce motion on. */
@Composable
fun BudgetBar(fraction: Float, over: Boolean, animate: Boolean = true) {
    val grown = growth(animate)
    LinearWavyProgressIndicator(
        progress = { (fraction * grown()).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth(),
        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        amplitude = if (decorativeMotion()) WavyProgressIndicatorDefaults.indicatorAmplitude else { _ -> 0f },
    )
}

/** Row [index] of [count] in a stack of cards. Its corners open up and its badge ([leading]) changes shape while it is pressed. */
@Composable
fun StackRow(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    headline: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    container: Color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    leading: @Composable (active: Boolean) -> Unit,
    supporting: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    ListItem(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .clip(pressedStackShape(index, count, pressed || selected))
            .clickable(interaction, androidx.compose.foundation.LocalIndication.current, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = container),
        leadingContent = { leading(pressed || selected) },
        headlineContent = headline,
        supportingContent = supporting,
        trailingContent = trailing,
    )
}
