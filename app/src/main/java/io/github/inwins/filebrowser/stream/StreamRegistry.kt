package io.github.inwins.filebrowser.stream

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

data class StreamEntry(
    val token: String,
    val profileId: String,
    val remotePath: String,
    val name: String,
    val mime: String,
    val size: Long,
)

object StreamRegistry {
    private const val MAX_ENTRIES = 2048

    private val entries = ConcurrentHashMap<String, StreamEntry>()
    private val order = ConcurrentLinkedQueue<String>()

    fun register(
        profileId: String,
        remotePath: String,
        name: String,
        mime: String,
        size: Long,
    ): String {
        val token = UUID.randomUUID().toString().replace("-", "")
        entries[token] = StreamEntry(token, profileId, remotePath, name, mime, size)
        order.add(token)
        while (order.size > MAX_ENTRIES) {
            val oldest = order.poll() ?: break
            entries.remove(oldest)
        }
        return token
    }

    fun get(token: String): StreamEntry? = entries[token]

    fun clear() {
        entries.clear()
        order.clear()
    }
}
