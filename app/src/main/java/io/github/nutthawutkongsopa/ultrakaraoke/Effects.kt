package io.github.nutthawutkongsopa.ultrakaraoke

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Effects of all the sound, of a bus, or of one instrument of the synth mixer: the player's F3 and the strips' own. */
@Composable
fun ColumnScope.Effects(m: RemoteModel) {
    var at by rememberSaveable { mutableStateOf("master") }
    var name by rememberSaveable { mutableStateOf("") }
    val chain = m.effects.find { it.at == at && it.name == name } ?: m.effects.first() // gone with its mixer profile: back to all the sound
    fun pick(c: Chain) {
        at = c.at
        name = c.name
    }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
        for (c in m.effects) if (c.at != "group") FilterChip(c == chain, { pick(c) }, { Text(if (c.at == "bus") "บัส ${c.name}" else c.name) })
        Box {
            var menu by remember { mutableStateOf(false) }
            FilterChip(chain.at == "group", { menu = true }, { Text(if (chain.at == "group") chain.name else "เครื่องดนตรี") }, trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, null) })
            DropdownMenu(menu, { menu = false }) {
                for (c in m.effects) if (c.at == "group") DropdownMenuItem({ Text(if (c.fx.isEmpty()) c.name else "${c.name} (${c.fx.size})", color = if (c.fx.isEmpty()) MaterialTheme.colorScheme.onSurface else Gold) }, { menu = false; pick(c) })
            }
        }
    }
    Slots(m, chain, Modifier.weight(1f))
}

/** The effects under a fader. */
@Composable
fun EffectsDialog(m: RemoteModel, chain: Chain, snack: SnackbarHostState, close: () -> Unit) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.padding(16.dp).widthIn(max = 560.dp).fillMaxWidth(), RoundedCornerShape(16.dp), Navy3, MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("เอฟเฟกต์ ${if (chain.at == "bus") "บัส " else ""}${chain.name}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(close) { Icon(Icons.Default.Close, "ปิด") }
            }
            Slots(m, chain, Modifier.weight(1f, fill = false))
            SnackbarHost(snack) // the screen's own is behind the dialog
        }
    }
}

@Composable
private fun Slots(m: RemoteModel, chain: Chain, modifier: Modifier) {
    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (m.state.song != null && m.state.vocalOn == null) item { Text("เพลงที่เล่นอยู่เป็นไฟล์เสียงหรือวิดีโอ เอฟเฟกต์มีผลกับเพลง MIDI เท่านั้น", color = Muted) }
        if (chain.fx.isEmpty()) item { Text("ยังไม่มีเอฟเฟกต์", color = Muted) }
        itemsIndexed(chain.fx) { i, fx -> key(chain.at, chain.i, i, fx.kind, fx.name) { Effect(m, chain, i, fx) } }
        if (chain.at != "master") item { AddEffect(m, chain) }
    }
}

@Composable
private fun Effect(m: RemoteModel, chain: Chain, i: Int, fx: Fx) {
    val kind = fx.kind?.let(m.fxKinds::getOrNull)
    fun tx(vararg what: Pair<String, Any>) = m.fx(chain, "fx" to i, *listOfNotNull(fx.kind?.let { "kind" to it }).toTypedArray(), *what)
    val shape = RoundedCornerShape(8.dp)
    Column(Modifier.fillMaxWidth().background(Navy2, shape).border(1.dp, if (fx.on) Accent.copy(alpha = 0.45f) else Edge, shape).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fx.name, Modifier.weight(1f), color = if (fx.on) Gold else Muted, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (chain.at != "master") {
                // the sound runs through them from top to bottom
                if (i > 0) IconButton({ tx("move" to -1) }) { Icon(Icons.Default.ArrowUpward, "เลื่อน ${fx.name} ขึ้น", tint = Muted) }
                if (i + 1 < chain.fx.size) IconButton({ tx("move" to 1) }) { Icon(Icons.Default.ArrowDownward, "เลื่อน ${fx.name} ลง", tint = Muted) }
                if (kind != null) IconButton({ tx("remove" to true) }) { Icon(Icons.Default.Delete, "เอา ${fx.name} ออก", tint = Muted) }
            }
            Switch(fx.on, { tx("on" to it) }, Modifier.semantics { contentDescription = fx.name })
        }
        if (kind == null) Text("ปลั๊กอินปรับค่าได้ที่เครื่องคาราโอเกะ", color = Muted)
        else if (fx.on) {
            if (kind.eq) LazyRow(Modifier.height(220.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(kind.params) { p, param ->
                    Column(Modifier.width(48.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                        Level(param.step(fx.values[p]), param.steps, "${param.name} Hz", null, { param.shown(it, fx.values[p]) }, own = fx.values[p] != param.usual) { tx("param" to p, "value" to param.at(it)) }
                        Text(param.name, color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else kind.params.forEachIndexed { p, param ->
                Fader(param.step(fx.values[p]), 0..param.steps, param.name, above = { at ->
                    Row(Modifier.padding(top = 8.dp)) {
                        Text(param.name, Modifier.weight(1f))
                        Text(param.shown(at, fx.values[p]), color = Gold)
                    }
                }) { tx("param" to p, "value" to param.at(it)) }
            }
            if (kind.params.indices.any { kind.params[it].usual != fx.values[it] }) TextButton({ tx("reset" to true) }) { Text(if (kind.eq) "ตั้งเป็น 0 ทั้งหมด" else "คืนค่าเริ่มต้น") }
        }
    }
}

@Composable
private fun AddEffect(m: RemoteModel, chain: Chain) = Box {
    var menu by remember { mutableStateOf(false) }
    OutlinedButton({ menu = true }, Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Add, null)
        Text("เพิ่มเอฟเฟกต์", Modifier.padding(start = 8.dp))
    }
    DropdownMenu(menu, { menu = false }) {
        m.fxKinds.forEachIndexed { k, kind -> DropdownMenuItem({ Text(kind.name) }, { menu = false; m.fx(chain, "add" to k) }) }
    }
}
