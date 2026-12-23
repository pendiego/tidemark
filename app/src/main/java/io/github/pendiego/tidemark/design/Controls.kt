package io.github.pendiego.tidemark.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun AppToggle(checked: Boolean) {
    val shift by animateFloatAsState(if (checked) 1f else 0f, tideSpring(), label = "toggleKnob")
    val track by animateColorAsState(if (checked) Ink2 else SurfaceWarm, tween(Motion.Fast), label = "toggleTrack")
    val edge by animateColorAsState(if (checked) Ink2 else ControlBorder, tween(Motion.Fast), label = "toggleEdge")
    val knob by animateColorAsState(if (checked) SurfaceCream else MutedInk, tween(Motion.Fast), label = "toggleDot")
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 28.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, edge, CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((shift * 18.dp.toPx()).roundToInt(), 0) }
                .size(20.dp)
                .clip(CircleShape)
                .background(knob),
        )
    }
}

@Composable
internal fun SettingRow(
    title: String,
    helper: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(text = helper, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        }
        Spacer(modifier = Modifier.width(16.dp))
        AppToggle(checked = checked)
    }
}

@Composable
internal fun <T> SegmentedSwitch(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(SurfaceWarm)
            .selectableGroup()
            .padding(4.dp)
            .slidingPill(options.indexOfFirst { it.first == selected }, options.size, gap = 8.dp, corner = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val textColor by animateColorAsState(if (isSelected) Ink else MutedInk, tween(Motion.Fast), label = "segment")
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = label, style = MaterialTheme.typography.titleMedium, color = textColor)
            }
        }
    }
}

/** Draws one highlight behind a row of [count] equal slots and slides it to the [selected] one. */
@Composable
internal fun Modifier.slidingPill(selected: Int, count: Int, gap: Dp, corner: Dp): Modifier {
    val position by animateFloatAsState(selected.toFloat(), tideSpring(), label = "pill")
    val fill = SurfaceCream
    val line = MutedInk
    return drawBehind {
        val space = gap.toPx()
        val width = (size.width - space * (count - 1)) / count
        val slot = if (layoutDirection == LayoutDirection.Rtl) count - 1 - position else position
        val x = slot * (width + space)
        val radius = minOf(corner.toPx(), size.height / 2)
        val stroke = 1.dp.toPx()
        drawRoundRect(fill, Offset(x, 0f), Size(width, size.height), CornerRadius(radius))
        drawRoundRect(
            color = line,
            topLeft = Offset(x + stroke / 2, stroke / 2),
            size = Size(width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(radius - stroke / 2),
            style = Stroke(stroke),
        )
    }
}

@Composable
internal fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        visualTransformation = visualTransformation,
        shape = MaterialTheme.shapes.medium,
        colors = appFieldColors(),
        trailingIcon = trailingIcon,
    )
}

@Composable
private fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SurfaceCream,
    unfocusedContainerColor = SurfaceCream,
    focusedBorderColor = Accent,
    unfocusedBorderColor = ControlBorder,
    focusedLabelColor = AccentActive,
    unfocusedLabelColor = MutedInk,
    cursorColor = Accent,
)
