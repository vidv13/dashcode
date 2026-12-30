package com.vidv13.dashcode.shared

import com.google.zxing.qrcode.decoder.Decoder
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
    fun `spare room is used for damage repair without making the code bigger`() {
        assertEquals("H", Decoder().decode(QrEncoder.encode("1234567890")).ecLevel)
        assertEquals(21, QrEncoder.encode("1234567890")!!.width)
        val url = "https://example.com/member/12345"
        assertEquals(25, QrEncoder.encode(url)!!.width)
    }

    @Test
    fun `a code still reads when everything under its icon is misread`() {
        listOf(
            "1234567890",
            "https://example.com/member/12345",
            "WIFI:T:WPA;S:Café;P:0123456789-abc;;"
        ).forEach { text ->
            val code = QrEncoder.encodeWithIcon(text, 96, 96)!!
            val damaged = code.matrix.clone()
            damaged.setRegion(code.left, code.top, code.width, code.height)
            assertEquals(text, Decoder().decode(code.matrix.clone()).text)
            assertEquals(text, Decoder().decode(damaged).text)
        }
    }

    @Test
    fun `the icon is dropped when the content leaves no room for it`() {
        assertNull(QrEncoder.encodeWithIcon("a".repeat(2_900), 96, 96))
    }

    @Test
    fun `icons are left out before the list gets too big to send`() {
        val codes = List(4) { CodeEntry("Code $it", "content", it, "x".repeat(40_000)) }
        val sent = SyncContract.decode(SyncContract.encodeForWatch(codes))
        assertEquals(listOf(true, true, false, false), sent.map { it.icon != null })
        assertEquals(codes.map { it.content }, sent.map { it.content })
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

    @Test
    fun `content is described in plain words without the WiFi password`() {
        assertEquals("example.com/member", describeContent("https://example.com/member/"))
        assertEquals("12345", describeContent("12345"))
        assertEquals("Network: Guest", describeContent("WIFI:T:WPA;S:Guest;P:secret;;"))
        assertEquals("Network: Guest", describeContent("""WIFI:P:a\;S:secret;S:Guest;;"""))
        assertEquals("Network: A;B", describeContent("""WIFI:S:A\;B;;"""))
        assertEquals("WiFi network", describeContent("WIFI:P:secret;;"))
    }
}
