package io.github.nutthawutkongsopa.ultrakaraoke

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

fun mmss(s: Int) = "%d:%02d".format(s / 60, s % 60)

/** `Am (+2)`; "" for a song in its own, unknown key. */
fun keyLabel(key: String, transpose: Int) = listOf(key, if (transpose == 0) "" else if (key.isEmpty()) "%+d".format(transpose) else "(%+d)".format(transpose))
    .filter { it.isNotEmpty() }.joinToString(" ")

fun byline(s: Song) = listOf(s.artist, s.code, if (s.kind == "YOUTUBE") "YouTube" else s.kind).filter { it.isNotEmpty() }.joinToString(" · ")

/**
 * What a slider on a value of the player's shows: while dragging the finger's place, sent a few times a second (`live`)
 * or only at the end; afterwards the player's word counts again.
 */
class Held(private val live: Boolean) {
    var at by mutableStateOf<Float?>(null)
    var dragging by mutableStateOf(false)
        private set
    private var sentAt = 0L
    var send: (Int) -> Unit = {}

    fun drag(v: Float) {
        at = v
        dragging = true
        val now = System.currentTimeMillis()
        if (live && now - sentAt > 80) {
            sentAt = now
            send(v.toInt())
        }
    }

    fun drop() {
        at?.let { send(it.toInt()) }
        dragging = false
    }
}

@Composable
fun rememberHeld(value: Int, live: Boolean = true, send: (Int) -> Unit): Held {
    val held = remember { Held(live) }
    held.send = send
    LaunchedEffect(held.dragging, value) {
        if (!held.dragging && held.at != null) {
            delay(400) // for the player's answer to the last move
            held.at = null
        }
    }
    return held
}

/** Rail and handle of the player's own sliders (egui's), the handle bigger for a finger. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSlider(held: Held, value: Int, range: IntRange, label: String, modifier: Modifier = Modifier) = Slider(
    value = (held.at ?: value.toFloat()).coerceIn(range.first.toFloat(), range.last.toFloat()),
    onValueChange = held::drag,
    onValueChangeFinished = held::drop,
    valueRange = range.first.toFloat()..range.last.toFloat(),
    interactionSource = remember { MutableInteractionSource() },
    thumb = {
        val shape = RoundedCornerShape(7.dp)
        Box(Modifier.size(20.dp, 28.dp).background(if (held.dragging) Color(0xFF384896) else Navy3, shape).border(1.5.dp, if (held.dragging) Accent else MaterialTheme.colorScheme.onSurface, shape))
    },
    track = { Box(Modifier.fillMaxWidth().height(8.dp).background(Navy3, CircleShape)) },
    modifier = modifier.semantics { contentDescription = label },
)

/** Name, slider and value on one line, as in the player's effects. */
@Composable
fun Dial(label: String, value: Int, range: IntRange, text: (Int) -> String, own: Boolean = false, send: (Int) -> Unit) {
    val held = rememberHeld(value, send = send)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(label, Modifier.weight(0.8f), style = MaterialTheme.typography.bodyMedium)
        PlayerSlider(held, value, range, label, Modifier.weight(1f))
        val shape = RoundedCornerShape(6.dp)
        Text(text(held.at?.toInt() ?: value), Modifier.widthIn(min = 60.dp).background(Navy3, shape).border(1.dp, Edge, shape).padding(horizontal = 8.dp, vertical = 6.dp),
            color = if (own) Gold else Color.Unspecified, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

@Composable
fun Fader(value: Int, range: IntRange, label: String, modifier: Modifier = Modifier, live: Boolean = true, text: (@Composable (Int) -> Unit)? = null, send: (Int) -> Unit) {
    val held = rememberHeld(value, live, send)
    PlayerSlider(held, value, range, label, modifier)
    text?.invoke(held.at?.toInt() ?: value)
}

/** Where the song is: filled up to there, as the player's own line. */
@Composable
fun SeekBar(value: Int, range: IntRange, label: String, text: @Composable (Int) -> Unit, send: (Int) -> Unit) {
    val held = rememberHeld(value, false, send)
    Slider(
        value = (held.at ?: value.toFloat()).coerceIn(range.first.toFloat(), range.last.toFloat()),
        onValueChange = held::drag,
        onValueChangeFinished = held::drop,
        valueRange = range.first.toFloat()..range.last.toFloat(),
        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Navy3),
        modifier = Modifier.semantics { contentDescription = label },
    )
    text(held.at?.toInt() ?: value)
}

@Composable
private fun quiet() = IconButtonDefaults.filledIconButtonColors(Navy3, Gold)

/** Label on the left, − value + on the right; `reset` when there is something to go back from. */
@Composable
fun Stepper(label: String, value: String, modifier: Modifier = Modifier, reset: (() -> Unit)? = null, step: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        if (reset != null) IconButton(reset) { Icon(Icons.Default.RestartAlt, "คืนค่า$label", tint = Muted) }
        FilledIconButton({ step(-1) }, colors = quiet()) { Icon(Icons.Default.Remove, "$label ลด") }
        Text(value, Modifier.widthIn(min = 88.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, color = Gold)
        FilledIconButton({ step(1) }, colors = quiet()) { Icon(Icons.Default.Add, "$label เพิ่ม") }
    }
}

/** The two ends of a medley cut, sent when the finger lets go. */
@Composable
fun CutSlider(cut: Cut, send: (Int, Int) -> Unit) {
    var a by remember(cut) { mutableFloatStateOf(cut.a.toFloat()) }
    var b by remember(cut) { mutableFloatStateOf(cut.b.toFloat()) }
    Text("ห้อง ${a.toInt() + 1} – ${b.toInt()}  (${b.toInt() - a.toInt()} จาก ${cut.bars} ห้อง)", color = Gold)
    androidx.compose.material3.RangeSlider(
        value = a..b,
        onValueChange = {
            a = it.start
            b = it.endInclusive
        },
        onValueChangeFinished = { send(a.toInt(), b.toInt()) },
        valueRange = 0f..cut.bars.toFloat(),
        colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = Navy3),
        modifier = Modifier.semantics { contentDescription = "ช่วงเมดเลย์" },
    )
}
