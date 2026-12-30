package io.github.nutthawutkongsopa.ultrakaraoke

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import org.json.JSONObject

// The look of the player's own mixers (src/mixer_ui.rs).

private const val SEGMENTS = 16
private val Box6 = RoundedCornerShape(6.dp)

@Composable
fun MixerTab(m: RemoteModel, snack: SnackbarHostState) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    LifecycleStartEffect(m.status) { // a new connection has to be told again; not while the screen is off
        if (m.status == Status.Connected) m.tx("levels", "on" to true)
        onStopOrDispose { m.tx("levels", "on" to false) }
    }
    Column(Modifier.fillMaxSize().padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
        // an older player knows only some of them
        val pages = listOfNotNull(0 to "ซินธ์มิกเซอร์", (1 to "16 ช่อง").takeIf { m.parts.isNotEmpty() }, (2 to "เอฟเฟกต์").takeIf { m.effects.isNotEmpty() })
        val open = page.takeIf { p -> pages.any { it.first == p } } ?: 0
        if (pages.size > 1) Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
            for ((i, label) in pages) Press(label, open == i, Modifier.weight(1f).selectable(open == i, role = Role.Tab) { page = i })
        }
        when (open) {
            1 -> Channels(m)
            2 -> Effects(m)
            else -> Synth(m, snack)
        }
    }
}

@Composable
private fun ColumnScope.Synth(m: RemoteModel, snack: SnackbarHostState) {
    val x = m.mixer
    var ask by remember { mutableStateOf(false) }
    var family by rememberSaveable { mutableStateOf<Family?>(null) }
    Column(Modifier.padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("โปรไฟล์", Modifier.weight(1f), color = Muted)
            TextButton({ ask = true }) { Text("ตั้งทุกเครื่องเป็น 100%") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            x.profiles.forEachIndexed { i, name -> FilterChip(x.profile == i, { m.tx("profile", "i" to i, "of" to name) }, { Text(name) }) }
        }
        if (x.songProfile != null) SongProfile(m, x.songProfile) { i, name -> m.tx("song_profile", "i" to i, "of" to name) }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            for (f in listOf(null) + Family.entries) FilterChip(family == f, { family = f }, { Text(f?.label ?: "ทั้งหมด") })
        }
    }
    // by name: the mixer profile, and with it the strips, can change meanwhile
    var fx by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    val effects = @Composable { at: String, name: String ->
        m.effects.find { it.at == at && it.name == name }?.let { chain -> // none: an older player
            val on = chain.fx.any { it.on }
            Text(if (chain.fx.isEmpty()) "เอฟเฟกต์" else "เอฟเฟกต์ ${chain.fx.size}", Modifier.fillMaxWidth().button(on).clickable { fx = at to name }.semantics { contentDescription = "เอฟเฟกต์ $name" }.padding(vertical = 10.dp),
                color = if (on) Gold else Color.Unspecified, style = small(), textAlign = TextAlign.Center, maxLines = 1)
        }
    }
    val bus = @Composable { i: Int, b: Strip ->
        Board(b.name, "บัส", Accent, Muted, Accent.copy(alpha = 0.45f)) {
            Level(b.gain, 200, "ระดับเสียง ${b.name}", { m.levels?.run { buses.getOrElse(i) { 0 } } }, { "$it%" }) { m.tx("bus", "i" to i, "of" to b.name, "gain" to it) }
            effects("bus", b.name)
        }
    }
    Row(Modifier.weight(1f).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(x.groups.withIndex().filter { family == null || it.value.family == family }, { it.index }) { (i, g) ->
                fun tx(what: Pair<String, Any>) = m.tx("strip", "i" to i, "of" to g.name, what)
                Board(g.name, g.sound.ifEmpty { "ค่าเริ่มต้น" }, if (g.drum) Gold else Color.Unspecified, if (g.sound.isEmpty()) Muted else Accent, if (g.drum) Gold.copy(alpha = 0.35f) else Edge, icon = m.icons[g.icon]) {
                    Switches(g.name, g.mute, g.solo, ::tx)
                    Level(g.gain, 150, "ระดับเสียง ${g.name}", { m.levels?.run { if (g.mute) 0 else groups.getOrElse(i) { 0 } } }, { "$it%" }) { tx("gain" to it) }
                    effects("group", g.name)
                }
            }
            itemsIndexed(x.buses.drop(1)) { i, b -> bus(i + 1, b) }
        }
        x.buses.firstOrNull()?.let { bus(0, it) } // always in view, as on the player
    }
    fx?.let { (at, name) -> m.effects.find { it.at == at && it.name == name } }?.let { EffectsDialog(m, it, snack) { fx = null } }
    if (ask) AlertDialog(
        { ask = false },
        confirmButton = { TextButton({ m.tx("mixer_reset"); ask = false }) { Text("ตั้งเป็น 100%") } },
        dismissButton = { TextButton({ ask = false }) { Text("ยกเลิก") } },
        title = { Text("ตั้งทุกเครื่องเป็น 100%?") },
        text = { Text("ระดับเสียง ปิดเสียง และฟังเดี่ยวของทุกเครื่องในโปรไฟล์นี้จะกลับเป็นค่าเริ่มต้น ย้อนกลับไม่ได้") },
    )
}

private fun partName(ch: Int) = if (ch == 9) "10 · กลอง" else "${ch + 1}"

@Composable
private fun ColumnScope.Channels(m: RemoteModel) {
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    Text("ช่องที่เพลงนี้ไม่ได้ใช้จะแสดงเป็นสีจาง", Modifier.padding(horizontal = 12.dp), color = Muted, style = MaterialTheme.typography.bodySmall)
    LazyRow(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(m.parts) { ch, p ->
            fun tx(what: Pair<String, Any>) = m.tx("channel_strip", "i" to ch, what)
            val sound = "${p.program} ${m.patches.family(ch == 9, p.program)}"
            Board(partName(ch), sound, Color.Unspecified, Gold, if (p.used) Edge else Navy3, if (p.used) Navy2 else Color.Transparent, Modifier.alpha(if (p.used) 1f else 0.45f)) {
                val own = p.set.any { it != "vol" }
                Text("ปรับเสียง", Modifier.fillMaxWidth().button(own).clickable { open = ch }.semantics { contentDescription = "ปรับเสียงช่อง ${ch + 1}" }.padding(vertical = 10.dp),
                    color = if (own) Gold else Color.Unspecified, style = small(), textAlign = TextAlign.Center)
                Switches("ช่อง ${ch + 1}", p.mute, p.solo, ::tx)
                Level(p.vol, 127, "ระดับเสียงช่อง ${ch + 1}", { m.levels?.run { this.channels.getOrElse(ch) { 0 } } }, { "$it" }, own = "vol" in p.set) { tx("vol" to it) }
            }
        }
    }
    open?.let { ch -> m.parts.getOrNull(ch)?.let { PartSheet(m, ch, it) { open = null } } }
}

/** What the player's strip has below the fader, and its list of instruments. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun PartSheet(m: RemoteModel, ch: Int, p: Part, close: () -> Unit) {
    val drum = ch == 9
    fun tx(what: Pair<String, Any>) = m.tx("channel_strip", "i" to ch, what)
    val patches = if (drum) m.patches.kits else m.patches.programs.withIndex().map { it.index to it.value }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            item {
                Text("ช่อง ${partName(ch)}", style = MaterialTheme.typography.titleLarge)
                Text("${p.program} ${m.patches.name(drum, p.program)}", color = Gold)
                for ((key, label, value) in listOf(Triple("pan", "ซ้าย-ขวา", p.pan), Triple("reverb", "ก้อง", p.reverb), Triple("chorus", "ประสาน", p.chorus))) {
                    Row(Modifier.padding(top = 12.dp)) {
                        Text(label, Modifier.weight(1f))
                        Text("$value", color = if (key in p.set) Gold else Muted)
                    }
                    Fader(value, 0..127, label) { tx(key to it) }
                }
                OutlinedButton({ tx("reset" to true) }, Modifier.fillMaxWidth(), enabled = p.set.isNotEmpty() || p.mute || p.solo) { Text("คืนค่าทั้งช่องตามเพลง") }
                Text(if (drum) "ชุดกลอง" else "เครื่องดนตรี", Modifier.padding(top = 16.dp, bottom = 4.dp), color = Gold, style = MaterialTheme.typography.titleMedium)
                Pick("ตามเพลง", "program" !in p.set) { tx("program" to JSONObject.NULL) }
            }
            for ((family, list) in patches.groupBy { if (drum) "" else m.patches.family(false, it.first) }) {
                if (!drum) stickyHeader { Text(family, Modifier.fillMaxWidth().background(Navy2).padding(vertical = 8.dp), color = Muted) }
                items(list) { (n, name) -> Pick("$n  $name", "program" in p.set && p.program == n) { tx("program" to n) } }
            }
        }
    }
}

@Composable
private fun Pick(text: String, on: Boolean, pick: () -> Unit) = Text(
    text,
    Modifier.fillMaxWidth().clip(Box6).background(if (on) Accent else Color.Transparent).selectable(on, role = Role.RadioButton, onClick = pick).padding(12.dp),
    color = if (on) Color.White else Color.Unspecified,
)

/** The card of one strip: name, what it plays, then its controls. */
@Composable
private fun Board(name: String, sound: String, color: Color, soundColor: Color, edge: Color, fill: Color = Navy2, modifier: Modifier = Modifier, icon: ImageBitmap? = null, controls: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val width = with(LocalDensity.current) { 16.sp.toDp() } * 6 // follows the font as the text in it does: Android enlarges big sizes less
    Column(modifier.width(width).fillMaxHeight().background(fill, shape).border(1.dp, edge, shape).padding(6.dp), Arrangement.spacedBy(4.dp)) {
        Row(Modifier.heightIn(min = 24.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            if (icon != null) Image(icon, null, Modifier.size(24.dp))
            Text(name, color = color, fontWeight = FontWeight.Bold, style = small(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(sound, color = soundColor, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        controls()
    }
}

@Composable
private fun small() = MaterialTheme.typography.bodyMedium

private fun Modifier.button(on: Boolean) = clip(Box6).background(Navy3).border(1.dp, if (on) Gold.copy(alpha = 0.6f) else Edge, Box6)

/** A button that stays pressed, blue while on. */
@Composable
private fun Press(text: String, on: Boolean, modifier: Modifier) = Box(
    Modifier.clip(Box6).background(if (on) Accent else Navy3).border(1.dp, if (on) Accent else Edge, Box6).then(modifier).heightIn(min = 44.dp), Alignment.Center,
) { Text(text, color = if (on) Color.White else Color.Unspecified, style = small(), maxLines = 1) }

@Composable
private fun Switches(name: String, muted: Boolean, soloed: Boolean, send: (Pair<String, Any>) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Press("M", muted, Modifier.weight(1f).toggleable(muted, role = Role.Switch) { send("mute" to it) }.semantics { contentDescription = "ปิดเสียง $name" })
    Press("S", soloed, Modifier.weight(1f).toggleable(soloed, role = Role.Switch) { send("solo" to it) }.semantics { contentDescription = "ฟังเฉพาะ $name" })
}

/** Meter and upright fader, as tall as there is room for, and the value under them. `lit` null: no meter. */
@Composable
fun ColumnScope.Level(value: Int, max: Int, label: String, lit: (() -> Int?)?, text: (Int) -> String, own: Boolean = false, send: (Int) -> Unit) {
    val held = rememberHeld(value, send = send)
    Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        if (lit != null) Led(lit)
        Upright(held, value, max, label)
    }
    Text(text(held.at?.toInt() ?: value), color = if (own) Gold else Color.Unspecified, style = small())
}

@Composable
private fun Led(lit: () -> Int?) = Canvas(Modifier.width(12.dp).fillMaxHeight().padding(vertical = 4.dp)) {
    val on = lit() ?: return@Canvas
    val gap = 2.dp.toPx()
    val h = (size.height - gap * (SEGMENTS - 1)) / SEGMENTS
    for (i in 0 until SEGMENTS) {
        val f = i.toFloat() / SEGMENTS
        val c = if (f > 0.85f) Color(0xFFFF3C32) else if (f > 0.65f) Color(0xFFFFCD3C) else Color(0xFF3CDC6E)
        drawRoundRect(if (i < on) c else c.copy(alpha = 0.15f), Offset(0f, size.height - (i + 1) * h - i * gap), Size(size.width, h), CornerRadius(1.dp.toPx()))
    }
}

/** The system's slider turned a quarter, so that touch and screen readers work as in the others. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Upright(held: Held, value: Int, max: Int, label: String) = Slider(
    value = (held.at ?: value.toFloat()).coerceIn(0f, max.toFloat()),
    onValueChange = held::drag,
    onValueChangeFinished = held::drop,
    valueRange = 0f..max.toFloat(),
    interactionSource = remember { MutableInteractionSource() },
    thumb = { Box(Modifier.size(26.dp).background(if (held.dragging) Accent else Color(0xFF384896), CircleShape).border(1.5.dp, if (held.dragging) Color.White else Line, CircleShape)) },
    track = { Box(Modifier.fillMaxWidth().height(8.dp).background(Rail, CircleShape)) },
    modifier = Modifier.graphicsLayer {
        rotationZ = -90f
        transformOrigin = TransformOrigin(0f, 0f)
    }.layout { slider, c ->
        val p = slider.measure(Constraints(c.minHeight, c.maxHeight, c.minWidth, c.maxWidth))
        layout(p.height, p.width) { p.place(-p.width, 0) }
    }.fillMaxWidth().semantics { contentDescription = label },
)
