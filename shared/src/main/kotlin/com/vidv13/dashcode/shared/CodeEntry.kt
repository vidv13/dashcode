package com.vidv13.dashcode.shared

import kotlinx.serialization.Serializable

/** [icon] is a small Base64 image shown in the middle of the code. */
@Serializable
data class CodeEntry(val name: String, val content: String, val sortOrder: Int = 0, val icon: String? = null)
