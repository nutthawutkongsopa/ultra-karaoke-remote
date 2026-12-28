package io.github.nutthawutkongsopa.ultrakaraoke

import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

// The other end is src/remote.rs (messages) and src/app/remote.rs (commands) of github.com/nutthawutkongsopa/ultra-karaoke.
/** Must equal the player's. */
const val PROTOCOL = 1
const val PORT = 47810
private const val ASK = "ultra-karaoke?"

data class Song(
    val code: String, val title: String, val artist: String, val kind: String, val key: String,
    val transpose: Int, val cut: Pair<Int, Int>?,
    /** In the queue: the mixer profile it is tied to; null for MP3 and video, which have none. */
    val profile: Int? = null,
) {
    fun same(o: Song) = code == o.code && title == o.title && artist == o.artist && kind == o.kind
}

data class State(
    val song: Song? = null, val playing: Boolean = false, val elapsed: Int = 0, val duration: Int = 0, val key: Int = 0,
    val tempo: String = "", val tempoChanged: Boolean = false,
    /** `vocalOn`: only on or off (MIDI); else `vocalLevel`, or steps through sides or tracks called `vocal`. */
    val vocal: String = "", val vocalOn: Boolean? = null, val vocalLevel: Int? = null, val volume: Int = 80,
    val medley: Boolean = false, val medleyBpm: Int = 120, val fill: Boolean = false, val solo: Boolean = false, val youtube: Boolean = true,
)

data class Strip(val name: String, val gain: Int, val drum: Boolean = false, val mute: Boolean = false, val solo: Boolean = false, val sound: String = "", val family: Family = Family.Other,
    /** What to ask the player for the picture by; "" = none. */
    val icon: String = "",
)

/** One of the 16 MIDI channels: what sounds now, and which of it (`set`, by its name in a command) was set in the mixer rather than by the song. */
data class Part(
    val program: Int, val vol: Int, val pan: Int, val reverb: Int, val chorus: Int,
    val set: Set<String>, val mute: Boolean, val solo: Boolean, val used: Boolean,
)

/** What a channel can play: instruments, the names of their families (8 each, then the drums), and drum kits by number. */
data class Patches(val programs: List<String> = emptyList(), val families: List<String> = emptyList(), val kits: List<Pair<Int, String>> = emptyList()) {
    fun family(drum: Boolean, program: Int) = if (drum) "กลอง" else families.getOrElse(program / 8) { "" }
    fun name(drum: Boolean, program: Int) = (if (drum) kits.find { it.first == program }?.second else programs.getOrNull(program)) ?: "$program"
}

/** Lit segments, 0 to 16, of each meter. */
data class Levels(val channels: List<Int>, val groups: List<Int>, val buses: List<Int>)

enum class Family(val label: String) {
    Drum("กลอง"), Keys("คีย์บอร์ด"), Guitar("กีตาร์/เบส"), Strings("เครื่องสาย"), Wind("เครื่องเป่า"), Synth("ซินธ์"), Other("อื่นๆ")
}

/** Of a mixer group, by its first General MIDI program. */
fun familyOf(drum: Boolean, program: Int?) = when {
    drum -> Family.Drum
    program == null -> Family.Other
    program < 24 -> Family.Keys
    program < 40 -> Family.Guitar
    program < 56 -> Family.Strings
    program < 80 -> Family.Wind
    program < 104 -> Family.Synth
    else -> Family.Other
}

data class Mixer(
    val profiles: List<String> = emptyList(), val profile: Int = 0, val songProfile: Int? = null, val keep: Boolean = false,
    val groups: List<Strip> = emptyList(), val buses: List<Strip> = emptyList(),
)

data class Rhythms(val on: Boolean = false, val i: Int = 0, val names: List<String> = emptyList())

/** What came of adding a YouTube channel. */
data class Added(val text: String, val bad: Boolean)

private val LINK = Regex("(https?://)?((www|m|music)\\.)?(youtube\\.com|youtu\\.be)/\\S+")

/** A link to YouTube, which the player opens instead of searching for it. */
fun isLink(text: String) = LINK.matches(text.trim())

/** The medley cut of the queue's song `i`, in bars; `b` is not part of it. */
data class Cut(val i: Int, val of: String, val a: Int, val b: Int, val bars: Int)

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
private fun JSONArray.strings() = List(length()) { getString(it) }
private fun JSONArray.ints() = List(length()) { getInt(it) }
private fun JSONObject.intOrNull(k: String) = if (isNull(k)) null else getInt(k)

fun songOf(j: JSONObject) = Song(
    j.getString("code"), j.getString("title"), j.getString("artist"), j.getString("kind"), j.getString("key"),
    j.getInt("transpose"), j.optJSONArray("cut")?.let { it.getInt(0) to it.getInt(1) }, j.intOrNull("profile"),
)

fun songsOf(j: JSONObject) = j.getJSONArray("songs").objects().map(::songOf)

fun stateOf(j: JSONObject) = State(
    j.optJSONObject("song")?.let(::songOf), j.getBoolean("playing"), j.getInt("elapsed"), j.getInt("duration"), j.getInt("key"),
    j.getString("tempo"), j.getBoolean("tempo_changed"), j.getString("vocal"), if (j.isNull("vocal_on")) null else j.getBoolean("vocal_on"), j.intOrNull("vocal_level"), j.getInt("volume"),
    j.getBoolean("medley"), j.getInt("medley_bpm"), j.getBoolean("fill"), j.getBoolean("solo"), j.getBoolean("youtube"),
)

fun mixerOf(j: JSONObject) = Mixer(
    j.getJSONArray("profiles").strings(), j.getInt("profile"), j.intOrNull("song_profile"), j.getBoolean("keep"),
    j.getJSONArray("groups").objects().map {
        Strip(it.getString("name"), it.getInt("gain"), it.getBoolean("drum"), it.getBoolean("mute"), it.getBoolean("solo"), it.getString("sound"),
            familyOf(it.getBoolean("drum"), it.intOrNull("member")), it.optString("icon"))
    },
    j.getJSONArray("buses").objects().map { Strip(it.getString("name"), it.getInt("gain")) },
)

fun partsOf(j: JSONObject) = j.getJSONArray("strips").objects().map {
    Part(it.getInt("program"), it.getInt("vol"), it.getInt("pan"), it.getInt("reverb"), it.getInt("chorus"),
        it.getJSONArray("set").strings().toSet(), it.getBoolean("mute"), it.getBoolean("solo"), it.getBoolean("used"))
}

fun patchesOf(j: JSONObject) = Patches(
    j.getJSONArray("programs").strings(), j.getJSONArray("families").strings(),
    j.getJSONArray("kits").let { k -> List(k.length()) { i -> k.getJSONArray(i).let { it.getInt(0) to it.getString(1) } } },
)

fun levelsOf(j: JSONObject) = Levels(j.getJSONArray("channels").ints(), j.getJSONArray("groups").ints(), j.getJSONArray("buses").ints())

fun rhythmsOf(j: JSONObject) = Rhythms(j.getBoolean("on"), j.getInt("i"), j.getJSONArray("names").strings())

fun channelsOf(j: JSONObject) = j.getJSONArray("names").strings()

/** What a search in the library can be narrowed to: id and name. */
fun genresOf(j: JSONObject) = j.getJSONArray("ids").strings().zip(j.getJSONArray("names").strings())

/** The channels that `@text` in the search box means; null when it is not one. */
fun channelsFor(text: String, channels: List<String>) =
    if (text.trimStart().startsWith("@")) channels.filter { it.contains(text.trimStart().drop(1).trim(), ignoreCase = true) } else null

fun addedOf(j: JSONObject) = Added(j.getString("text"), j.getBoolean("bad"))

fun cutOf(j: JSONObject) = Cut(j.getInt("i"), j.getString("of"), j.getInt("a"), j.getInt("b"), j.getInt("bars"))

/** `Failed` keeps trying; `Denied` (wrong PIN) and `Mismatch` (the player speaks another protocol) do not. */
enum class Status { Off, Connecting, Connected, Failed, Denied, Mismatch }

/** One connection to a player, made again whenever it breaks, until closed. The callbacks come from its own thread. */
class Link(
    private val host: String, private val pin: String, private val name: String, private val port: Int = PORT,
    private val status: Link.(Status) -> Unit, private val message: Link.(JSONObject) -> Unit,
) : Closeable {
    @Volatile private var open = true
    @Volatile private var socket: Socket? = null
    private val out = Executors.newSingleThreadScheduledExecutor()

    fun start() {
        status(Status.Connecting)
        out.scheduleWithFixedDelay({ write(JSONObject().put("cmd", "ping")) }, 5, 5, TimeUnit.SECONDS)
        thread(isDaemon = true) {
            while (open) {
                val end = runCatching { session() }.getOrDefault(Status.Failed)
                socket = null
                if (!open) break
                status(end)
                if (end != Status.Failed) break
                Thread.sleep(1500)
            }
        }
    }

    /** Returns why it ended. */
    private fun session(): Status = Socket().use { s ->
        s.tcpNoDelay = true
        s.connect(InetSocketAddress(host, port), 3000)
        s.soTimeout = 12_000 // the player answers a ping every 5 s
        s.getOutputStream().write((JSONObject().put("pin", pin).put("name", name).toString() + "\n").toByteArray())
        socket = s
        if (!open) return Status.Failed
        val lines = s.getInputStream().bufferedReader()
        while (true) {
            val m = JSONObject(lines.readLine() ?: return Status.Failed)
            when (m.getString("t")) {
                "denied" -> return Status.Denied
                "pong" -> {}
                else -> {
                    if (m.getString("t") == "hello") {
                        if (m.optInt("protocol") != PROTOCOL) return Status.Mismatch
                        status(Status.Connected)
                    }
                    message(m)
                }
            }
        }
        @Suppress("UNREACHABLE_CODE") Status.Failed
    }

    private fun write(m: JSONObject) {
        runCatching { socket?.getOutputStream()?.write((m.toString() + "\n").toByteArray()) }
    }

    fun send(m: JSONObject) {
        if (open) out.execute { write(m) }
    }

    override fun close() {
        open = false
        out.shutdown()
        thread { runCatching { socket?.close() } } // not on the UI thread
    }
}

data class Found(val name: String, val host: String)

/** Ask the network for players and wait a moment for answers. Blocks. */
fun discover(port: Int = PORT, targets: List<InetAddress> = broadcasts()): List<Found> = DatagramSocket().use { s ->
    s.broadcast = true
    s.soTimeout = 1200
    for (to in targets) runCatching { s.send(DatagramPacket(ASK.toByteArray(), ASK.length, to, port)) }
    val found = mutableListOf<Found>()
    val p = DatagramPacket(ByteArray(512), 512)
    try {
        while (found.size < 20) {
            p.length = 512
            s.receive(p)
            val j = runCatching { JSONObject(String(p.data, 0, p.length)) }.getOrNull() ?: continue
            if (j.optString("app") == "ultra-karaoke") found += Found(j.optString("name"), p.address.hostAddress!!)
        }
    } catch (_: SocketTimeoutException) {
    }
    found.distinct()
}

private fun broadcasts() = NetworkInterface.getNetworkInterfaces().toList()
    .filter { it.isUp && !it.isLoopback }
    .flatMap { it.interfaceAddresses }.mapNotNull { it.broadcast }
