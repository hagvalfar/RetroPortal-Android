package com.portalos.retroportal.overlay

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Zero-root RetroArch UDP network command client (127.0.0.1:55355).
 * Needs RetroArch's Settings → Network → Network Commands (off by default on most builds).
 *
 * UDP gives no delivery feedback, so commands are only sent after RetroArch has answered
 * a GET_STATUS query; otherwise the caller learns that RetroArch isn't listening.
 */
object RetroArchUdp {
    private const val HOST = "127.0.0.1"
    private const val PORT = 55355
    private const val REPLY_TIMEOUT_MS = 500

    enum class Result { SENT, NO_CONTENT, UNREACHABLE }

    suspend fun saveState(): Result = sendWhenRunning("SAVE_STATE")
    suspend fun loadState(): Result = sendWhenRunning("LOAD_STATE")
    suspend fun screenshot(): Result = sendWhenRunning("SCREENSHOT")
    suspend fun menuToggle(): Result = sendWhenRunning("MENU_TOGGLE")

    private suspend fun sendWhenRunning(cmd: String): Result = withContext(Dispatchers.IO) {
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = REPLY_TIMEOUT_MS
                val target = InetAddress.getByName(HOST)
                send(socket, target, "GET_STATUS")
                val buf = ByteArray(512)
                val reply = DatagramPacket(buf, buf.size)
                socket.receive(reply) // throws SocketTimeoutException when nobody answers
                val status = String(reply.data, 0, reply.length, Charsets.US_ASCII)
                // "GET_STATUS PLAYING snes,Game,crc32=…" / "GET_STATUS PAUSED …" / "GET_STATUS CONTENTLESS"
                if (status.contains("CONTENTLESS")) return@use Result.NO_CONTENT
                send(socket, target, cmd)
                Result.SENT
            }
        }.getOrDefault(Result.UNREACHABLE)
    }

    private fun send(socket: DatagramSocket, target: InetAddress, cmd: String) {
        val bytes = (cmd + "\n").toByteArray(Charsets.US_ASCII)
        socket.send(DatagramPacket(bytes, bytes.size, target, PORT))
    }
}
