package com.vidv13.dashcode.shared

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SyncContract {
    const val DATA_PATH = "/qr-codes"
    const val KEY_CODES = "codes"
    const val KEY_TIMESTAMP = "timestamp"

    // Must match the capabilities declared in the watch app's res/values/wear.xml
    const val WATCH_CAPABILITY = "dashcode_watch"
    const val WATCH_ICONS_CAPABILITY = "dashcode_watch_icons"

    // Play services refuses data items over 100 KB
    private const val MAX_PAYLOAD_BYTES = 90_000

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(codes: List<CodeEntry>): String = json.encodeToString(codes)

    /** Leaves out icons, last codes first, when the list would be too big to send. The codes always go. */
    fun encodeForWatch(codes: List<CodeEntry>): String {
        val fitting = codes.toMutableList()
        while (encode(fitting).toByteArray().size > MAX_PAYLOAD_BYTES) {
            val last = fitting.indexOfLast { it.icon != null }
            if (last < 0) break
            fitting[last] = fitting[last].copy(icon = null)
        }
        return encode(fitting)
    }

    fun decode(payload: String): List<CodeEntry> = json.decodeFromString(payload)
}
