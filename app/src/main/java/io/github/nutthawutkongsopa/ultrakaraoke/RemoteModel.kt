package io.github.nutthawutkongsopa.ultrakaraoke

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class Mode(val id: String, val label: String) {
    All("all", "ทั้งหมด"), Title("title", "ชื่อ"), Artist("artist", "ศิลปิน"), Code("code", "รหัส"), YouTube("youtube", "YouTube")
}

/** A message from the player, and the command that takes back what it is about. */
class Say(val text: String, val undo: JSONObject?)

/** What the player last said, and the commands to it. */
class RemoteModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("remote", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var link: Link? = null
    private var visible = false
    /** Off the screen for too long: stop using the battery. Coming back connects again. */
    private val giveUp = Runnable { disconnect() }

    var host by mutableStateOf(prefs.getString("host", "")!!)
    var pin by mutableStateOf(prefs.getString("pin", "")!!)
    /** A player has accepted us before: go straight to the controls. */
    var paired by mutableStateOf(prefs.getBoolean("paired", false))
    var status by mutableStateOf(Status.Off)
    var player by mutableStateOf("")

    var state by mutableStateOf(State())
    var queue by mutableStateOf(listOf<Song>())
    var mixer by mutableStateOf(Mixer())
    var rhythms by mutableStateOf(Rhythms())
    /** The 16 channels; empty: a player too old to tell, or without a synth. */
    var parts by mutableStateOf(listOf<Part>())
    var patches by mutableStateOf(Patches())
    /** Empty: a player too old to have its effects set from here. */
    var effects by mutableStateOf(listOf<Chain>())
    var fxKinds by mutableStateOf(listOf<FxKind>())
    /** null: not sent (an older player). */
    var levels by mutableStateOf<Levels?>(null)
    /** The strips' pictures; null: asked for. */
    val icons = mutableStateMapOf<String, ImageBitmap?>()
    var cut by mutableStateOf<Cut?>(null)
    /** The player's YouTube channels; null: a player too old to add one from here. */
    var channels by mutableStateOf<List<String>?>(null)
    /** The player can search a single channel. */
    var canPick by mutableStateOf(false)
    /** The only one to search; null: all of them. */
    var channel by mutableStateOf<String?>(null)
    /** Empty: a player too old to filter by them. */
    var genres by mutableStateOf(listOf<Pair<String, String>>())
    var genre by mutableStateOf("")
    /** How the last adding of a channel went; null while it is looked up. */
    var added by mutableStateOf<Added?>(Added("", false))
    val says = Channel<Say>(Channel.CONFLATED)

    var query by mutableStateOf("")
    var mode by mutableStateOf(Mode.All)
    var results by mutableStateOf(listOf<Song>())
    var note by mutableStateOf("")
    var searching by mutableStateOf(false)
    /** The search `results` came from: the player keeps the same list. */
    var shown = 0
    private var seq = 0
    private var typing: Job? = null

    val version: String = app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "0"
    /** A newer version to offer. */
    var release by mutableStateOf<Release?>(null)
    /** It is being downloaded. */
    var updating by mutableStateOf(false)

    init {
        checkUpdate(asked = false)
    }

    /** Not `asked` = when the app opens: only speaks up when there is a new version. */
    fun checkUpdate(asked: Boolean) {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { checkUpdate(version) } }
                .onSuccess { release = it; if (asked && it == null) toast("เป็นรุ่นล่าสุดแล้ว ($version)") }
                .onFailure { if (asked) toast("ตรวจสอบรุ่นใหม่ไม่ได้: ${it.message}") }
        }
    }

    fun installUpdate(r: Release) {
        release = null
        updating = true
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { installUpdate(getApplication(), r) } }.onFailure { toast("ติดตั้งรุ่นใหม่ไม่สำเร็จ: ${it.message}") }
            updating = false
        }
    }

    private fun toast(text: String) = Toast.makeText(getApplication(), text, Toast.LENGTH_LONG).show()

    fun connect() {
        link?.close()
        link = Link(host.trim(), pin.trim(), Build.MODEL,
            status = { s ->
                main.post {
                    if (link === this) {
                        status = s
                        if (s == Status.Denied || s == Status.Mismatch) keepAlive(false)
                    }
                }
            },
            message = { m -> main.post { if (link === this) receive(m) } },
        ).also { it.start() }
    }

    fun disconnect() {
        link?.close()
        link = null
        status = Status.Off
        main.removeCallbacks(giveUp)
        keepAlive(false)
    }

    /** The app came on screen. */
    fun shown() {
        visible = true
        main.removeCallbacks(giveUp)
        if (!paired) return
        if (status == Status.Off) connect()
        if (status != Status.Denied && status != Status.Mismatch) keepAlive(true)
    }

    /** The screen went off, or another app came in front: a paired player stays connected for a while. */
    fun hidden() {
        visible = false
        if (paired && status != Status.Denied && status != Status.Mismatch) main.postDelayed(giveUp, KeepAlive.HIDDEN_MS) else disconnect()
    }

    private fun keepAlive(on: Boolean) {
        val app = getApplication<Application>()
        val service = Intent(app, KeepAlive::class.java)
        // Android refuses to start it when the app is no longer on screen: then the connection may drop, and is made again on return
        if (on) runCatching { app.startService(service) } else app.stopService(service)
    }

    /** Back to choosing a player. */
    fun leave() {
        disconnect()
        paired = false
        prefs.edit().putBoolean("paired", false).apply()
    }

    override fun onCleared() = disconnect()

    fun tx(cmd: String, vararg args: Pair<String, Any>) {
        val m = JSONObject().put("cmd", cmd)
        for ((k, v) in args) m.put(k, v)
        link?.send(m)
    }

    /** A change to the effects of `chain`. */
    fun fx(chain: Chain, vararg what: Pair<String, Any>) = tx("fx", "at" to chain.at, "i" to chain.i, "of" to chain.name, *what)

    fun undo(cmd: JSONObject) = link?.send(cmd)

    private fun receive(m: JSONObject) {
        when (m.getString("t")) {
            "hello" -> {
                player = m.getString("name")
                channels = null
                canPick = false
                genres = emptyList()
                parts = emptyList()
                effects = emptyList()
                levels = null
                icons.clear()
                added = Added("", false) // the answer to an older connection will not come
                paired = true
                if (visible) keepAlive(true)
                prefs.edit().putString("host", host.trim()).putString("pin", pin.trim()).putBoolean("paired", true).apply()
                if (mode != Mode.YouTube) search() // songs are added from the player's own list, which a new connection starts without
                else results = emptyList()
            }
            "state" -> state = stateOf(m)
            "queue" -> queue = songsOf(m)
            "mixer" -> {
                mixer = mixerOf(m)
                for (icon in mixer.groups.map { it.icon }.distinct()) if (icon.isNotEmpty() && icon !in icons) {
                    icons[icon] = null
                    tx("icon", "icon" to icon)
                }
            }
            "icon" -> {
                val png = m.getString("png").chunked(2) { it.toString().toInt(16).toByte() }.toByteArray()
                icons[m.getString("icon")] = BitmapFactory.decodeByteArray(png, 0, png.size)?.asImageBitmap()
            }
            "strips" -> parts = partsOf(m)
            "patches" -> patches = patchesOf(m)
            "fx_kinds" -> fxKinds = fxKindsOf(m)
            "effects" -> effects = chainsOf(m)
            "levels" -> levels = levelsOf(m)
            "rhythms" -> rhythms = rhythmsOf(m)
            "cut" -> cut = cutOf(m)
            "channels" -> {
                channels = channelsOf(m)
                canPick = m.optBoolean("pick")
                if (channel != null && channel !in channels.orEmpty()) pickChannel(null)
            }
            "genres" -> genres = genresOf(m)
            "channel" -> added = addedOf(m)
            "say" -> says.trySend(Say(m.getString("text"), m.optJSONObject("undo")))
            "songs" -> if (m.getInt("seq") == seq) {
                shown = seq
                results = songsOf(m)
                note = m.getString("note")
                searching = false
            }
        }
    }

    /** The channels to choose from while `@` is typed. */
    fun choices() = if (canPick && state.youtube) channelsFor(query, channels.orEmpty()) else null

    fun search() {
        typing?.cancel()
        if (choices() != null) return
        seq++
        searching = true
        note = ""
        val only = if (mode == Mode.YouTube) channel?.let { "in" to it } else "genre" to genre
        tx("search", *listOfNotNull("seq" to seq, "q" to query, "mode" to mode.id, only).toTypedArray())
    }

    fun type(text: String) {
        query = text
        typing?.cancel()
        if (isLink(text) && state.youtube) {
            mode = Mode.YouTube
            results = emptyList()
            note = ""
            typing = viewModelScope.launch {
                delay(600) // a link typed by hand is not whole at once
                search()
            }
            return
        }
        if (choices() != null) {
            mode = Mode.YouTube
            clear()
            return
        }
        if (mode == Mode.YouTube) return // takes seconds: only when asked
        typing = viewModelScope.launch {
            delay(250)
            search()
        }
    }

    fun pick(m: Mode) {
        if (choices() != null) query = "" // a channel means nothing in the library
        mode = m
        clear()
        if (m != Mode.YouTube || query.isNotBlank()) search()
    }

    /** Search only this channel, or all of them again (null). */
    fun pickChannel(name: String?) {
        if (choices() != null) query = ""
        channel = name
        if (mode == Mode.YouTube) pick(mode)
    }

    fun pickGenre(id: String) {
        genre = id
        pick(mode)
    }

    private fun clear() {
        results = emptyList()
        note = ""
        seq++ // an answer still on its way is not for this list
        searching = false
    }

    fun addChannel(link: String) {
        added = null
        tx("channel_add", "link" to link.trim())
    }

    fun add(i: Int, key: Int, at: String) = tx("add", "seq" to shown, "i" to i, "key" to key, "at" to at)
}
