package com.vidv13.dashcode.shared

enum class CodeType(val label: String) {
    Url("URL"),
    Wifi("WiFi"),
    Text("Text")
}

fun detectCodeType(content: String): CodeType = when {
    content.startsWith("http://") || content.startsWith("https://") -> CodeType.Url
    content.startsWith("WIFI:") -> CodeType.Wifi
    else -> CodeType.Text
}

/** One readable line about the content, which never includes a WiFi password. */
fun describeContent(content: String): String = when (detectCodeType(content)) {
    CodeType.Url -> content.substringAfter("://").removeSuffix("/")
    CodeType.Wifi -> wifiNetwork(content)?.let { "Network: $it" } ?: "WiFi network"
    CodeType.Text -> content
}

// Fields end at a semicolon, unless a backslash in front makes it part of the value
private val wifiField = Regex("""(?:\\.|[^\\;])+""")
private val escapedCharacter = Regex("""\\(.)""")

private fun wifiNetwork(content: String): String? = wifiField.findAll(content.removePrefix("WIFI:"))
    .map { it.value }
    .firstOrNull { it.startsWith("S:") }
    ?.removePrefix("S:")
    ?.replace(escapedCharacter, "$1")
    ?.takeIf { it.isNotBlank() }
