package io.github.nutthawutkongsopa.ultrakaraoke

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

// ---------- choosing a player ----------

@Composable
fun ConnectScreen(m: RemoteModel) {
    var found by remember { mutableStateOf(listOf<Found>()) }
    LaunchedEffect(Unit) {
        while (true) {
            found = withContext(Dispatchers.IO) { runCatching { discover() }.getOrDefault(emptyList()) }
            delay(1500)
        }
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Text("Ultra Karaoke Remote", style = MaterialTheme.typography.headlineMedium, color = Gold)
        Text("ที่เครื่องคาราโอเกะ กด F12 › รีโมต ติ๊กเปิดใช้แล้วกดบันทึก จะเห็น PIN 6 หลัก มือถือต้องอยู่ Wi-Fi เดียวกัน", color = Muted)
        if (found.isEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("กำลังหาเครื่องคาราโอเกะ…", color = Muted)
            }
        }
        for (f in found) {
            Card(onClick = { m.host = f.host }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                    Icon(Icons.Default.Computer, null, tint = if (m.host == f.host) Gold else Muted)
                    Column {
                        Text(f.name, style = MaterialTheme.typography.titleMedium)
                        Text(f.host, color = Muted)
                    }
                }
            }
        }
        OutlinedTextField(m.host, { m.host = it }, Modifier.fillMaxWidth(), label = { Text("ที่อยู่ของเครื่อง") }, placeholder = { Text("192.168.1.10") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next))
        val ready = m.host.isNotBlank() && m.pin.length == 6
        OutlinedTextField(m.pin, { m.pin = it.filter(Char::isDigit).take(6) }, Modifier.fillMaxWidth(), label = { Text("PIN") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Go), keyboardActions = KeyboardActions { if (ready) m.connect() })
        val note = when (m.status) {
            Status.Denied -> "PIN ไม่ถูกต้อง"
            Status.Mismatch -> "แอปกับโปรแกรมคาราโอเกะเป็นคนละรุ่นที่ใช้ด้วยกันไม่ได้ อัปเดตทั้งสองเป็นรุ่นล่าสุด"
            Status.Failed -> "ยังเชื่อมต่อไม่ได้ กำลังลองใหม่ ตรวจดูว่าโปรแกรมเปิดอยู่ เปิดรีโมตไว้ และอยู่ Wi-Fi เดียวกัน"
            Status.Connecting -> "กำลังเชื่อมต่อ…"
            else -> ""
        }
        if (note.isNotEmpty()) Text(note, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (m.status == Status.Connecting) Muted else Danger)
        Button({ m.connect() }, Modifier.fillMaxWidth().height(52.dp), enabled = ready) { Text("เชื่อมต่อ") }
        VersionRow(m)
    }
}

// ---------- the controls ----------

private val tabs = listOf(
    "เล่น" to Icons.Default.MusicNote, "ค้นหา" to Icons.Default.Search, "คิว" to Icons.AutoMirrored.Filled.QueueMusic,
    "มิกเซอร์" to Icons.Default.Tune, "จังหวะ" to Icons.Default.GraphicEq,
)

@Composable
fun MainScreen(m: RemoteModel) {
    var tab by rememberSaveable { mutableIntStateOf(1) }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        // the latest replaces the one still showing
        m.says.receiveAsFlow().collectLatest { say ->
            val answer = withTimeoutOrNull(if (say.undo == null) 2500 else 6000) {
                snack.showSnackbar(say.text, say.undo?.let { "เลิกทำ" }, duration = SnackbarDuration.Indefinite)
            }
            if (answer == SnackbarResult.ActionPerformed) say.undo?.let(m::undo)
        }
    }
    BackHandler(tab != 1) { tab = 1 }
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = { if (m.status != Status.Connected) Offline(m) },
        bottomBar = {
            Column {
                if (tab != 0 && m.state.song != null) MiniPlayer(m) { tab = 0 }
                NavigationBar {
                    tabs.forEachIndexed { i, (name, icon) ->
                        val label = if (i == 2 && m.queue.isNotEmpty()) "$name ${m.queue.size}" else name
                        NavigationBarItem(tab == i, { tab = i }, { Icon(icon, null) }, label = { Text(label, maxLines = 1) })
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> PlayTab(m) { tab = 2 }
                1 -> SearchTab(m)
                2 -> QueueTab(m)
                3 -> MixerTab(m)
                else -> RhythmTab(m)
            }
        }
    }
}

@Composable
private fun Offline(m: RemoteModel) {
    Row(Modifier.fillMaxWidth().background(Navy3).statusBarsPadding().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("กำลังเชื่อมต่อกับ ${m.player.ifEmpty { m.host }}…", Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, color = Gold)
        TextButton({ m.leave() }) { Text("เปลี่ยนเครื่อง") }
    }
}

@Composable
private fun PlayPause(m: RemoteModel) = Icon(if (m.state.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (m.state.playing) "พัก" else "เล่น")

@Composable
private fun MiniPlayer(m: RemoteModel, open: () -> Unit) {
    val s = m.state
    Column(Modifier.background(Navy2).clickable(onClickLabel = "เปิดหน้าเล่น", onClick = open)) {
        LinearProgressIndicator({ if (s.duration > 0) s.elapsed.toFloat() / s.duration else 0f }, Modifier.fillMaxWidth().height(2.dp), color = Accent, trackColor = Navy3, drawStopIndicator = {})
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.song?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.song?.artist.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            IconButton({ m.tx("toggle") }) { PlayPause(m) }
            IconButton({ m.tx("next") }) { Icon(Icons.Default.SkipNext, "เพลงถัดไป") }
        }
    }
}

@Composable
private fun PlayTab(m: RemoteModel, openQueue: () -> Unit) {
    val s = m.state
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp), Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(8.dp))
        Text(s.song?.title ?: "ยังไม่มีเพลงเล่นอยู่", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, color = Gold, textAlign = TextAlign.Center)
        Text(s.song?.let(::byline) ?: "เลือกเพลงจากหน้าค้นหา", Modifier.fillMaxWidth(), color = Muted, textAlign = TextAlign.Center)
        if (s.song != null) Column {
            // by the thousandth: a song is longer than the slider has pixels
            Fader(if (s.duration > 0) (s.elapsed * 1000L / s.duration).toInt() else 0, 0..1000, "ตำแหน่งเพลง", live = false,
                text = { at -> Row { Text(mmss(at * s.duration / 1000), Modifier.weight(1f), color = Muted); Text(mmss(s.duration), color = Muted) } }) { m.tx("seek", "to" to it / 1000.0) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            IconButton({ m.tx("prev") }, Modifier.size(56.dp)) { Icon(Icons.Default.SkipPrevious, "เพลงก่อนหน้า", Modifier.size(36.dp)) }
            FilledIconButton({ m.tx("toggle") }, Modifier.size(72.dp)) { Box(Modifier.size(40.dp), propagateMinConstraints = true) { PlayPause(m) } }
            IconButton({ m.tx("next") }, Modifier.size(56.dp)) { Icon(Icons.Default.SkipNext, "เพลงถัดไป", Modifier.size(36.dp)) }
        }
        if (s.song != null) Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            for ((cmd, icon, label) in listOf(Triple("restart", Icons.Default.Replay, "เริ่มเพลงใหม่"), Triple("stop", Icons.Default.Stop, "หยุดเพลง"))) {
                TextButton({ m.tx(cmd) }) {
                    Icon(icon, null, Modifier.size(20.dp), tint = Muted)
                    Text(label, Modifier.padding(start = 8.dp), color = Muted)
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Level("ระดับเสียง", s.volume, 150) { m.tx("volume", "v" to it) }
        if (s.song != null) {
            Stepper("คีย์", keyLabel(s.song.key, s.key).ifEmpty { "0" }, reset = if (s.key != 0) ({ m.tx("key", "d" to -s.key) }) else null) { m.tx("key", "d" to it) }
            Stepper("เทมโป", s.tempo, reset = if (s.tempoChanged) ({ m.tx("tempo") }) else null) { m.tx("tempo", "d" to it) }
            val level = s.vocalLevel
            if (level != null) Level("เสียงร้อง", level, 100) { m.tx("vocal", "level" to it) }
            else Row(verticalAlignment = Alignment.CenterVertically) {
                Text("เสียงร้องนำ", Modifier.weight(1f))
                if (s.vocalOn != null) Switch(s.vocalOn, { m.tx("vocal") }, Modifier.semantics { contentDescription = "เสียงร้องนำ" })
                else OutlinedButton({ m.tx("vocal") }) { Text(s.vocal) }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = "เปิดคิว", onClick = openQueue).padding(vertical = 8.dp), Arrangement.spacedBy(4.dp)) {
            Text("เพลงถัดไป", color = Muted)
            if (m.queue.isEmpty()) Text("ยังไม่มีเพลงในคิว")
            m.queue.take(3).forEachIndexed { i, q -> Text("${i + 1}  ${q.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (m.queue.size > 3) Text("และอีก ${m.queue.size - 3} เพลง", color = Muted)
        }
        if (m.status == Status.Connected) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("เชื่อมต่อกับ ${m.player}", Modifier.weight(1f), color = Muted)
            TextButton({ m.leave() }) { Text("เปลี่ยนเครื่อง", softWrap = false) }
        }
        VersionRow(m)
    }
}

@Composable
private fun Level(label: String, value: Int, max: Int, send: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.widthIn(min = 80.dp).padding(end = 8.dp), softWrap = false)
        Fader(value, 0..max, label, Modifier.weight(1f), text = { Text("$it%", Modifier.width(52.dp), textAlign = TextAlign.End, color = Gold) }, send = send)
    }
}

@Composable
private fun SongRow(s: Song, mark: String, onClick: () -> Unit, modifier: Modifier = Modifier, lead: (@Composable () -> Unit)? = null, trailing: @Composable () -> Unit) {
    ListItem(
        headlineContent = { Text(s.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                Text(byline(s), maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted)
                if (mark.isNotEmpty()) Text(mark, color = Gold)
            }
        },
        leadingContent = lead,
        trailingContent = trailing,
        modifier = modifier.clickable(onClick = onClick),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SearchTab(m: RemoteModel) {
    val keyboard = LocalSoftwareKeyboardController.current
    var picked by remember { mutableStateOf<Pair<Int, Song>?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(m.results) { if (list.firstVisibleItemIndex > 0) list.scrollToItem(0) }
    Column {
        OutlinedTextField(
            m.query, m::type, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(if (m.mode == Mode.YouTube && m.canPick) "ชื่อเพลง ลิงก์คลิป หรือ @ เลือกช่อง" else if (m.mode == Mode.YouTube) "ชื่อเพลง ศิลปิน หรือลิงก์คลิป" else "ชื่อเพลง ศิลปิน หรือรหัส") }, singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (m.query.isNotEmpty()) IconButton({ m.type("") }) { Icon(Icons.Default.Clear, "ล้างคำค้น") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions {
                keyboard?.hide()
                if (m.query.isNotBlank()) m.search()
            },
        )
        FlowRow(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            for (mode in Mode.entries) if (mode != Mode.YouTube || m.state.youtube) FilterChip(m.mode == mode, { m.pick(mode) }, { Text(mode.label) })
            if (m.mode != Mode.YouTube && m.genres.isNotEmpty()) Choice("ทุกแนวเพลง", m.genres, m.genre) { m.pickGenre(it) }
            if (m.mode == Mode.YouTube && m.canPick) Choice("ทุกช่อง", m.channels.orEmpty().map { it to it }, m.channel.orEmpty()) { m.pickChannel(it.ifEmpty { null }) }
            if (m.mode == Mode.YouTube && m.channels != null) AssistChip({
                if (m.added != null) m.added = Added("", false)
                adding = true
            }, { Text("เพิ่มช่อง") }, leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(18.dp)) })
        }
        if (m.searching) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp)) else Spacer(Modifier.height(2.dp))
        val choices = m.choices()
        val note = when {
            choices != null -> if (choices.isEmpty()) "ไม่มีช่องชื่อนี้ในรายการ กด เพิ่มช่อง เพื่อเพิ่ม" else ""
            m.results.isNotEmpty() -> ""
            m.searching -> if (m.mode == Mode.YouTube) "กำลังค้นใน YouTube…" else ""
            m.note.isNotEmpty() -> m.note
            m.mode == Mode.YouTube -> "พิมพ์ชื่อเพลงหรือศิลปิน แล้วกดค้นหาบนแป้นพิมพ์ หรือวางลิงก์คลิปจาก YouTube"
            m.status == Status.Connected -> "ไม่พบเพลง"
            else -> ""
        }
        if (note.isNotEmpty()) Text(note, Modifier.fillMaxWidth().padding(32.dp), color = Muted, textAlign = TextAlign.Center)
        LazyColumn(Modifier.fillMaxSize(), list) {
            items(choices.orEmpty()) { ListItem(headlineContent = { Text(it) }, supportingContent = { Text("ค้นในช่องนี้", color = Muted) }, modifier = Modifier.clickable { m.pickChannel(it) }) }
            itemsIndexed(m.results) { i, s ->
                val queued = m.queue.indexOfFirst(s::same)
                val mark = if (m.state.song?.same(s) == true) "กำลังเล่น" else if (queued >= 0) "อยู่ในคิว ลำดับ ${queued + 1}" else ""
                SongRow(s, mark, { m.add(i, 0, "end") }) { IconButton({ picked = i to s }) { Icon(Icons.Default.MoreVert, "ตัวเลือกของ ${s.title}") } }
            }
        }
    }
    if (adding) AddChannel(m) { adding = false }
    picked?.let { (i, s) ->
        var key by remember(picked) { mutableIntStateOf(0) }
        fun add(at: String) {
            m.add(i, key, at)
            picked = null
        }
        ModalBottomSheet({ picked = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
                SheetTitle(s)
                Stepper("คีย์", keyLabel(s.key, key).ifEmpty { "0" }) { key = (key + it).coerceIn(-12, 12) }
                Button({ add("end") }, Modifier.fillMaxWidth()) { Text("เพิ่มท้ายคิว") }
                FilledTonalButton({ add("next") }, Modifier.fillMaxWidth()) { Text("เล่นเป็นเพลงถัดไป") }
                FilledTonalButton({ add("now") }, Modifier.fillMaxWidth()) { Text("เล่นเลย") }
            }
        }
    }
}

/** A chip that narrows the search to one of `options` (id and name), or none of them (""). */
@Composable
private fun Choice(all: String, options: List<Pair<String, String>>, id: String, pick: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        FilterChip(id.isNotEmpty(), { menu = true }, { Text(options.find { it.first == id }?.second ?: all, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(18.dp)) })
        DropdownMenu(menu, { menu = false }) {
            for ((i, name) in listOf("" to all) + options) DropdownMenuItem({ Text(name) }, { menu = false; pick(i) })
        }
    }
}

/** Whose karaoke videos the player's YouTube search shows, and adding one. */
@Composable
private fun AddChannel(m: RemoteModel, close: () -> Unit) {
    // a link the search could not use, or a clip whose channel is wanted
    var link by rememberSaveable { mutableStateOf(if (isLink(m.query)) m.query else "") }
    val added = m.added
    val before = rememberSaveable { m.channels.orEmpty().size }
    val ready = added != null && link.isNotBlank() && m.status == Status.Connected
    LaunchedEffect(m.channels) { if (m.channels.orEmpty().size > before) link = "" }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("เพิ่มช่อง YouTube") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("การค้นหาใน YouTube จะแสดงคลิปคาราโอเกะจากช่องในรายการนี้", color = Muted)
                OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), enabled = added != null, label = { Text("ลิงก์ช่อง ลิงก์คลิป หรือ @ชื่อช่อง") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { if (ready) m.addChannel(link) })
                if (added == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (added.text.isNotEmpty()) Text(added.text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (added.bad) Danger else Gold)
                HorizontalDivider()
                Text("ช่องในรายการ (${m.channels.orEmpty().size})", color = Muted)
                LazyColumn(Modifier.heightIn(max = 180.dp)) {
                    items(m.channels.orEmpty()) { Text(it, Modifier.padding(vertical = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        },
        confirmButton = { Button({ m.addChannel(link) }, enabled = ready) { Text("เพิ่มช่อง") } },
        dismissButton = { TextButton(close) { Text("ปิด") } },
    )
}

@Composable
private fun SheetTitle(s: Song) = Column {
    Text(s.title, style = MaterialTheme.typography.titleLarge, color = Gold)
    Text(byline(s), color = Muted)
}

/** A queue row being pulled by its handle: from where, how far, and the place it would take. */
private data class Drag(val from: Int, val height: Int, val by: Float = 0f, val to: Int = from, val dropped: Boolean = false)

@Composable
private fun QueueTab(m: RemoteModel) {
    // by place and name: the queue moves on by itself
    var open by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val list = rememberLazyListState()
    var drag by remember(m.queue) { mutableStateOf<Drag?>(null) }
    LaunchedEffect(drag?.dropped) {
        if (drag?.dropped == true) {
            delay(1000) // the player's new list normally ends it before
            drag = null
        }
    }
    LazyColumn(Modifier.fillMaxSize(), list) {
        item { Medley(m) }
        if (m.queue.isEmpty()) item {
            Text("ยังไม่มีเพลงในคิว\nแตะเพลงในหน้าค้นหาเพื่อเพิ่ม", Modifier.fillMaxWidth().padding(48.dp), color = Muted, textAlign = TextAlign.Center)
        }
        itemsIndexed(m.queue) { i, s ->
            // shortcut: does not scroll while pulling, so a song moves within the screen; its sheet has up/down. Scroll at the edges if queues get long.
            val grip = Modifier.pointerInput(m.queue, i) {
                detectVerticalDragGestures(
                    onDragStart = { list.layoutInfo.visibleItemsInfo.find { it.index == i + 1 }?.let { drag = Drag(i, it.size) } },
                    onDragCancel = { drag = null },
                    onDragEnd = {
                        drag?.let {
                            if (it.to != i) m.tx("move", "i" to i, "of" to s.title, "to" to it.to)
                            drag = if (it.to != i) it.copy(dropped = true) else null
                        }
                    },
                ) { _, y ->
                    val rows = list.layoutInfo.visibleItemsInfo.filter { it.index > 0 }
                    val d = drag
                    val own = rows.find { it.index == i + 1 }
                    if (d != null && own != null) {
                        val middle = own.offset + own.size / 2 + d.by + y
                        drag = d.copy(by = d.by + y, to = rows.minBy { abs(it.offset + it.size / 2 - middle) }.index - 1)
                    }
                }
            }
            val move = Modifier.zIndex(if (drag?.from == i) 1f else 0f).graphicsLayer {
                val d = drag
                translationY = when {
                    d == null -> 0f
                    i == d.from -> d.by
                    i in d.from + 1..d.to -> -d.height.toFloat()
                    i in d.to..<d.from -> d.height.toFloat()
                    else -> 0f
                }
            }
            SongRow(s, "", { open = i to s.title }, move, lead = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(grip.size(40.dp, 48.dp), Alignment.CenterStart) { Icon(Icons.Default.DragHandle, null, tint = Muted) }
                    Text("${i + 1}", color = Gold)
                }
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(keyLabel(s.key, s.transpose), color = Gold)
                        if (s.profile != null && s.profile > 0) Text(m.mixer.profiles.getOrElse(s.profile) { "" }, color = Accent)
                        if (m.state.medley) s.cut?.let { Text("ห้อง ${it.first + 1}–${it.second}", color = Muted) }
                    }
                    IconButton({ open = i to s.title }) { Icon(Icons.Default.MoreVert, "แก้ไข ${s.title}") }
                }
            }
        }
    }
    open?.let { (i, title) ->
        val s = m.queue.getOrNull(i)?.takeIf { it.title == title }
        if (s == null) LaunchedEffect(i, title) {
            delay(600) // a move of ours shows here before the player's new list arrives
            open = null
        } else QueueSheet(m, i, s, { open = it to title }) { open = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(m: RemoteModel, i: Int, s: Song, moved: (Int) -> Unit, close: () -> Unit) {
    fun tx(cmd: String, vararg args: Pair<String, Any>) = m.tx(cmd, "i" to i, "of" to s.title, *args)
    val midi = s.kind !in listOf("YOUTUBE", "MP3", "VIDEO")
    LaunchedEffect(i, s.title) { if (midi) tx("cut_info") }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
            SheetTitle(s)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ลำดับ ${i + 1} จาก ${m.queue.size}", Modifier.weight(1f))
                for ((to, icon, label) in listOf(Triple(i - 1, Icons.Default.KeyboardArrowUp, "เลื่อนขึ้น"), Triple(i + 1, Icons.Default.KeyboardArrowDown, "เลื่อนลง"))) {
                    IconButton({ tx("move", "to" to to); moved(to) }, enabled = to in m.queue.indices) { Icon(icon, label) }
                }
            }
            Stepper("คีย์", keyLabel(s.key, s.transpose).ifEmpty { "0" }) { tx("key_at", "key" to s.transpose + it) }
            if (s.profile != null) SongProfile(m, s.profile) { to, name -> tx("profile_at", "to" to to, "profile" to name) }
            m.cut?.takeIf { midi && it.i == i && it.of == s.title }?.let { c ->
                Text("ช่วงที่เล่นในเมดเลย์")
                CutSlider(c) { a, b -> tx("cut", "a" to a, "b" to b) }
            }
            Button({ tx("play_at"); close() }, Modifier.fillMaxWidth()) { Text("เล่นเลย") }
            OutlinedButton({ tx("remove"); close() }, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Delete, null, tint = Danger)
                Text("เอาออกจากคิว", Modifier.padding(start = 8.dp), color = Danger)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MixerTab(m: RemoteModel) {
    val x = m.mixer
    var ask by remember { mutableStateOf(false) }
    var family by rememberSaveable { mutableStateOf<Family?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("โปรไฟล์", color = Muted)
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                x.profiles.forEachIndexed { i, name -> FilterChip(x.profile == i, { m.tx("profile", "i" to i, "of" to name) }, { Text(name) }) }
            }
            if (x.songProfile != null) SongProfile(m, x.songProfile) { i, name -> m.tx("song_profile", "i" to i, "of" to name) }
        }
        itemsIndexed(x.buses) { i, b -> StripRow(b, 200, Gold, "เสียงรวม") { m.tx("bus", "i" to i, "of" to b.name, it) } }
        stickyHeader {
            Row(Modifier.fillMaxWidth().background(Navy).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                for (f in listOf(null) + Family.entries) FilterChip(family == f, { family = f }, { Text(f?.label ?: "ทั้งหมด") })
            }
        }
        items(x.groups.withIndex().filter { family == null || it.value.family == family }) { (i, g) -> StripRow(g, 150, if (g.drum) Gold else Accent, g.sound, toggles = true) { m.tx("strip", "i" to i, "of" to g.name, it) } }
        item { TextButton({ ask = true }, Modifier.fillMaxWidth()) { Text("ตั้งทุกเครื่องเป็น 100%") } }
    }
    if (ask) AlertDialog(
        { ask = false },
        confirmButton = { TextButton({ m.tx("mixer_reset"); ask = false }) { Text("ตั้งเป็น 100%") } },
        dismissButton = { TextButton({ ask = false }) { Text("ยกเลิก") } },
        title = { Text("ตั้งทุกเครื่องเป็น 100%?") },
        text = { Text("ระดับเสียง ปิดเสียง และฟังเดี่ยวของทุกเครื่องในโปรไฟล์นี้จะกลับเป็นค่าเริ่มต้น ย้อนกลับไม่ได้") },
    )
}

@Composable
private fun SongProfile(m: RemoteModel, tied: Int, pick: (Int, String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("โปรไฟล์ของเพลงนี้", Modifier.weight(1f))
        Box {
            TextButton({ menu = true }) { Text(m.mixer.profiles.getOrElse(tied) { "" }) }
            DropdownMenu(menu, { menu = false }) {
                m.mixer.profiles.forEachIndexed { i, name ->
                    DropdownMenuItem({ Text(name) }, { pick(i, name); menu = false })
                }
            }
        }
    }
    if (m.mixer.keep) Text("เครื่องตั้งให้ค้างโปรไฟล์ปัจจุบันไว้ เปลี่ยนเพลงแล้วจะไม่สลับตามเพลง", color = Muted, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun StripRow(s: Strip, max: Int, color: androidx.compose.ui.graphics.Color, sub: String, toggles: Boolean = false, send: (Pair<String, Any>) -> Unit) {
    Card {
        Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (sub.isNotEmpty()) Text(sub, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (toggles) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(s.mute, { send("mute" to !s.mute) }, { Text("ปิดเสียง") }, Modifier.semantics { contentDescription = "ปิดเสียง ${s.name}" })
                    FilterChip(s.solo, { send("solo" to !s.solo) }, { Text("เดี่ยว") }, Modifier.semantics { contentDescription = "ฟังเฉพาะ ${s.name}" })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Fader(s.gain, 0..max, "ระดับเสียง ${s.name}", Modifier.weight(1f), color = color,
                    text = { Text("$it%", Modifier.width(52.dp), textAlign = TextAlign.End) }) { send("gain" to it) }
            }
        }
    }
}

/** Above the queue, which is what it plays. */
@Composable
private fun Medley(m: RemoteModel) {
    val s = m.state
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("เมดเลย์", style = MaterialTheme.typography.titleMedium, color = Gold)
                Text(if (s.medley) "แตะเพลงเพื่อเลือกช่วงที่เล่น" else "เล่นเพลงในคิวต่อกันด้วยความเร็วเดียว", color = Muted)
            }
            Switch(s.medley, { m.tx("medley", "on" to it) }, Modifier.padding(start = 16.dp).semantics { contentDescription = "เมดเลย์" })
        }
        if (s.medley) {
            Stepper("ความเร็ว", "${s.medleyBpm} BPM") { m.tx("medley_bpm", "v" to s.medleyBpm + it) }
            Fader(s.medleyBpm, 40..240, "ความเร็วเมดเลย์", live = false, color = Gold) { m.tx("medley_bpm", "v" to it) }
        }
        HorizontalDivider()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RhythmTab(m: RemoteModel) {
    val s = m.state
    val r = m.rhythms
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(12.dp)) {
        Text("จังหวะ", style = MaterialTheme.typography.titleLarge, color = Gold)
        Text("ใช้กลองจากจังหวะที่เลือกแทนกลองของเพลง MIDI", color = Muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!r.on, { m.tx("rhythm", "on" to false) }, { Text("ตามเพลง") })
            r.names.forEachIndexed { i, name -> FilterChip(r.on && r.i == i, { m.tx("rhythm", "on" to true, "i" to i, "of" to name) }, { Text(name) }) }
        }
        Text("ท่อนส่ง")
        if (!s.fill) Text("ใช้ได้ตอนจังหวะที่มีท่อนส่งกำลังเล่น", color = Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 0..3) OutlinedButton({ m.tx("fill", "n" to n) }, Modifier.weight(1f).height(56.dp), enabled = s.fill) { Text("${n + 1}") }
        }
        OutlinedButton({ m.tx("solo") }, Modifier.fillMaxWidth()) { Text(if (s.solo) "หยุดจังหวะ" else "เล่นจังหวะเปล่า ไม่มีเพลง") }
    }
}
