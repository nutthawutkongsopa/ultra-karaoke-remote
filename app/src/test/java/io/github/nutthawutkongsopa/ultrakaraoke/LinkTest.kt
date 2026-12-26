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
