package com.vidv13.dashcode.shared

import kotlinx.serialization.Serializable

@Serializable
data class CodeEntry(val name: String, val content: String, val sortOrder: Int = 0)
