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
