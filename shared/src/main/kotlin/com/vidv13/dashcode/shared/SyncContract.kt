package com.vidv13.dashcode.shared

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SyncContract {
    const val DATA_PATH = "/qr-codes"
    const val KEY_CODES = "codes"
    const val KEY_TIMESTAMP = "timestamp"

    // Must match the capability declared in the watch app's res/values/wear.xml
    const val WATCH_CAPABILITY = "dashcode_watch"

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(codes: List<CodeEntry>): String = json.encodeToString(codes)

    fun decode(payload: String): List<CodeEntry> = json.decodeFromString(payload)
}
