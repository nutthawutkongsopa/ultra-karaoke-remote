package io.github.nutthawutkongsopa.ultrakaraoke

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class LinkTest {
    private val local = InetAddress.getLoopbackAddress()

    @Test
    fun findsNewerRelease() {
        assertEquals(listOf(true, true, false, false, false), listOf("v0.2.0" to "0.1.9", "1.10.0" to "1.9.3", "v0.1.0" to "0.1.0", "v0.1" to "0.1.0", "0.1.9" to "0.2.0").map { newer(it.first, it.second) })
        val m = JSONObject("""{"tag_name":"v0.2.0","html_url":"page","assets":[{"name":"x.txt","browser_download_url":"x"},{"name":"ultra-karaoke-remote.apk","browser_download_url":"apk"}]}""")
        assertEquals("apk", releaseOf(m, "0.1.0")!!.apk)
        assertNull(releaseOf(m, "0.2.0"))
    }

    @Test
    fun readsState() {
        val s = stateOf(JSONObject("""{"t":"state","song":{"code":"000003","title":"เพลง","artist":"","kind":"EMK","key":"Am","transpose":-2,"cut":[4,20]},
            "playing":true,"elapsed":3,"duration":264,"key":1,"tempo":"120","tempo_changed":false,"vocal":"เปิด","vocal_on":true,"vocal_level":null,"volume":80,"medley":false,"medley_bpm":120,"fill":false,"solo":false,"youtube":true}"""))
        assertEquals(4 to 20, s.song!!.cut)
        assertNull(s.vocalLevel)
        assertEquals(true, s.vocalOn)
        assertEquals(listOf(Family.Keys, Family.Guitar, Family.Wind, Family.Drum, Family.Other), listOf(familyOf(false, 0), familyOf(false, 39), familyOf(false, 56), familyOf(true, 36), familyOf(false, null)))
        assertNull(songOf(JSONObject("""{"code":"","title":"x","artist":"","kind":"YOUTUBE","key":"","transpose":0,"cut":null}""")).cut)
        assertNull(mixerOf(JSONObject("""{"profiles":["ทั่วไป"],"profile":0,"song_profile":null,"keep":false,"groups":[],"buses":[]}""")).songProfile)
    }

    @Test
    fun readsChannelMixer() {
        val p = partsOf(JSONObject("""{"strips":[{"program":25,"vol":100,"pan":64,"reverb":40,"chorus":0,"set":["vol"],"mute":true,"solo":false,"used":true}]}""")).single()
        assertEquals(Part(25, 100, 64, 40, 0, setOf("vol"), true, false, true), p)
        val names = patchesOf(JSONObject("""{"programs":["Piano 1","Piano 2"],"families":["Piano"],"kits":[[0,"Standard"],[25,"TR-808"]]}"""))
        assertEquals(listOf("Piano 2", "TR-808", "99", "Piano", ""), listOf(names.name(false, 1), names.name(true, 25), names.name(true, 99), names.family(false, 7), names.family(false, 8)))
        assertEquals(Levels(listOf(1, 16), emptyList(), listOf(3)), levelsOf(JSONObject("""{"channels":[1,16],"groups":[],"buses":[3]}""")))
        assertEquals("", mixerOf(JSONObject("""{"profiles":[],"profile":0,"song_profile":null,"keep":false,"groups":[{"name":"x","gain":1,"drum":false,"mute":false,"solo":false,"sound":"","member":0}],"buses":[]}""")).groups[0].icon)
    }

    /** As `remote_fx_kinds` and `remote_effects` of the player write them. */
    @Test
    fun readsEffects() {
        val kinds = fxKindsOf(JSONObject("""{"kinds":[{"name":"EQ","eq":true,"params":[["25",-12.0,12.0,0.0]]},{"name":"Reverb","eq":false,"params":[["Wet",0.0,1.0,0.25],["Time",20.0,2000.0,350.0]]}]}"""))
        val chains = chainsOf(JSONObject("""{"chains":[{"at":"master","i":0,"name":"All","fx":[{"kind":1,"name":"Reverb","on":true,"values":[0.6000000238418579,350]},{"kind":null,"name":"Plugin","on":false,"values":[]}]}]}"""))
        assertEquals(Chain("master", 0, "All", listOf(Fx(1, "Reverb", true, listOf(0.6, 350.0)), Fx(null, "Plugin", false, emptyList()))), chains[0])
        val (wet, time) = kinds[1].params
        val band = kinds[0].params[0]
        assertEquals(listOf(60, 0.6, "0.60"), listOf(wet.step(0.6), wet.at(60), wet.text(0.6)))
        assertEquals(listOf(20.0, 2000.0, "350", "376"), listOf(time.at(0), time.at(100), time.shown(17, 350.0), time.shown(18, 350.0)))
        assertEquals(listOf(24, 0.0, -11.5, "3.5"), listOf(band.step(0.0), band.at(24), band.at(1), band.text(band.at(31))))
        for (p in listOf(wet, time, band)) for (n in 0..p.steps) assertEquals("${p.name} $n", n, p.step(p.at(n)))
    }

    @Test
    fun knowsLinks() {
        for (s in listOf("https://youtu.be/x?si=1", " https://www.youtube.com/watch?v=x\n", "m.youtube.com/shorts/x", "youtube.com/@gmm")) assertEquals(s, true, isLink(s))
        for (s in listOf("", "youtube", "https://youtu.be/", "https://example.com/youtube.com/x", "ฝุ่น youtu.be/x")) assertEquals(s, false, isLink(s))
    }

    @Test
    fun findsChannels() {
        val all = listOf("GMM Karaoke", "TMC")
        assertEquals(listOf(all, listOf(all[0]), emptyList(), null), listOf("@", " @gmm ", "@x", "gmm").map { channelsFor(it, all) })
        assertEquals(listOf("pop" to "ป๊อป"), genresOf(JSONObject("""{"ids":["pop"],"names":["ป๊อป"]}""")))
    }

    /** Says who it is, reconnects when the line drops, and stops asking after a wrong PIN. */
    @Test
    fun reconnectsUntilDenied() {
        ServerSocket(0, 5, local).use { server ->
            val seen = LinkedBlockingQueue<Any>()
            val link = Link(local.hostAddress!!, "012345", "phone", server.localPort, { seen += it }, { seen += it.getString("t") })
            link.start()
            for (answer in listOf("hello", "denied")) server.accept().use {
                assertEquals("012345", JSONObject(it.getInputStream().bufferedReader().readLine()).getString("pin"))
                it.getOutputStream().write("{\"t\":\"$answer\",\"protocol\":$PROTOCOL}\n".toByteArray())
            }
            val got = List(5) { seen.poll(5, TimeUnit.SECONDS) }
            assertEquals(listOf(Status.Connecting, Status.Connected, "hello", Status.Failed, Status.Denied), got)
            link.close()
        }
    }

    @Test
    fun refusesAnotherProtocol() {
        ServerSocket(0, 5, local).use { server ->
            val seen = LinkedBlockingQueue<Any>()
            val link = Link(local.hostAddress!!, "012345", "phone", server.localPort, { seen += it }, { seen += it.getString("t") })
            link.start()
            server.accept().use { it.getOutputStream().write("{\"t\":\"hello\"}\n".toByteArray()); assertEquals(listOf(Status.Connecting, Status.Mismatch), List(2) { seen.poll(5, TimeUnit.SECONDS) }) }
            link.close()
        }
    }

    @Test
    fun findsPlayer() {
        DatagramSocket(0, local).use { player ->
            thread {
                val p = DatagramPacket(ByteArray(64), 64)
                player.receive(p)
                for (text in listOf("junk", """{"app":"other"}""", """{"app":"ultra-karaoke","name":"PC","port":47810}""")) {
                    player.send(DatagramPacket(text.toByteArray(), text.length, p.socketAddress))
                }
            }
            assertEquals(listOf(Found("PC", "127.0.0.1")), discover(player.localPort, listOf(local)))
        }
    }
}
