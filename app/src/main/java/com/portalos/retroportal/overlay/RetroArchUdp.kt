package com.portalos.retroportal.overlay

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Zero-root RetroArch UDP network command client (127.0.0.1:55355).
 * Works when RetroArch has Settings -> Network -> Network Commands enabled (ON by default on many builds).
 */
object RetroArchUdp {
    private const val HOST = "127.0.0.1"
    private const val PORT = 55355

    suspend fun saveState(): Boolean = send("SAVE_STATE")
    suspend fun loadState(): Boolean = send("LOAD_STATE")
    suspend fun screenshot(): Boolean = send("SCREENSHOT")
    suspend fun menuToggle(): Boolean = send("MENU_TOGGLE")

    private suspend fun send(cmd: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            DatagramSocket().use { socket ->
                val bytes = (cmd + "\n").toByteArray(Charsets.US_ASCII)
                val packet = DatagramPacket(bytes, bytes.size, InetAddress.getByName(HOST), PORT)
                socket.send(packet)
            }
            true
        }.getOrDefault(false)
    }
}
