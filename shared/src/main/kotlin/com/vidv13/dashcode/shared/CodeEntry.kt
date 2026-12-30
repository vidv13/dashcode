package com.vidv13.dashcode.shared

import kotlinx.serialization.Serializable

/** [icon] is a small Base64 image shown in the middle of the code. [scanned] content was not typed by the user. */
@Serializable
data class CodeEntry(
    val name: String,
    val content: String,
    val sortOrder: Int = 0,
    val icon: String? = null,
    val scanned: Boolean = false
) {
    // Codes saved before [scanned] existed are only known to be scanned when they have an icon
    val contentEditable: Boolean get() = !scanned && icon == null
}
