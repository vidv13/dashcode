package com.vidv13.dashcode.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SharedTest {
    @Test
    fun `codes survive the phone to watch payload round trip`() {
        val codes = listOf(CodeEntry("Gym", "gym-1", 0), CodeEntry("Café", "WIFI:S:\"x\";;", 1))
        assertEquals(codes, SyncContract.decode(SyncContract.encode(codes)))
    }

    @Test
    fun `payload from a newer phone app with extra fields still decodes`() {
        val payload = """[{"name":"Gym","content":"g","colour":"red"}]"""
        assertEquals(listOf(CodeEntry("Gym", "g")), SyncContract.decode(payload))
    }

    @Test
    fun `short content encodes to one cell per module`() {
        assertEquals(21, QrEncoder.encode("HELLO")!!.width)
    }

    @Test
    fun `content beyond QR capacity is rejected instead of throwing`() {
        assertNotNull(QrEncoder.encode("a".repeat(2_900)))
        assertNull(QrEncoder.encode("a".repeat(3_000)))
        assertNull(QrEncoder.encode(""))
    }

    @Test
    fun `code type is derived from content`() {
        assertEquals(CodeType.Url, detectCodeType("https://example.com"))
        assertEquals(CodeType.Wifi, detectCodeType("WIFI:S:net;;"))
        assertEquals(CodeType.Text, detectCodeType("12345"))
    }
}
