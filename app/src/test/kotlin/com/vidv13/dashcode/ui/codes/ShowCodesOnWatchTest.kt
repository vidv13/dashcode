package com.vidv13.dashcode.ui.codes

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMap
import com.google.android.wearable.compat.WearableActivityController
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.vidv13.dashcode.MainActivity
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.SyncContract
import com.vidv13.dashcode.sync.QrCodeSyncService
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import kotlin.math.hypot

/** Runs the real watch app: phone payload -> database -> screen pixels -> QR scanner. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w204dp-h204dp-small-notlong-round-watch-xhdpi")
class ShowCodesOnWatchTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `without codes the watch explains how to add one`() {
        waitForText("Add a code in the DashCode app on your phone")
    }

    @Test
    fun `a single code sent from the phone is scannable on a round watch`() {
        phoneSends(CodeEntry("Gym", "https://example.com/member/12345"))
        waitForCode("Gym")
        assertEquals("https://example.com/member/12345", scanScreen("single"))
    }

    @Test
    fun `a long wifi code with accents is scannable`() {
        val content = "WIFI:T:WPA;S:Café Réseau Principal;P:a-long-password-0123456789-abcdefghijkl;;"
        phoneSends(CodeEntry("Home WiFi", content))
        waitForCode("Home WiFi")
        assertEquals(content, scanScreen("wifi"))
    }

    @Test
    fun `swiping moves through the codes in phone order`() {
        phoneSends(CodeEntry("Second", "two", 1), CodeEntry("First", "one", 0))
        waitForCode("First")
        assertEquals("one", scanScreen("swipe-1"))

        compose.onRoot().performTouchInput { swipeLeft() }
        waitForCode("Second")
        assertEquals("two", scanScreen("swipe-2"))

        compose.onRoot().performTouchInput { swipeRight() }
        waitForCode("First")
        assertEquals("one", scanScreen("swipe-3"))
    }

    @Test
    fun `deleting the visible last code falls back to a remaining one`() {
        phoneSends(CodeEntry("First", "one", 0), CodeEntry("Second", "two", 1))
        waitForCode("First")
        compose.onRoot().performTouchInput { swipeLeft() }
        waitForCode("Second")

        phoneSends(CodeEntry("First", "one", 0))
        waitForCode("First")
        assertEquals("one", scanScreen("deleted"))
    }

    @Test
    fun `the code stays scannable when the watch dims to ambient mode`() {
        phoneSends(CodeEntry("Gym", "gym-1"))
        waitForCode("Gym")
        compose.runOnUiThread { WearableActivityController.current.enterAmbient() }
        compose.onNodeWithText("Gym").assertDoesNotExist()
        assertEquals("gym-1", scanScreen("ambient"))
    }

    @Test
    fun `a code with an icon is scannable, also in ambient mode`() {
        phoneSends(CodeEntry("Pass", "1234567890", 0, icon()))
        waitForCode("Pass")
        assertEquals("1234567890", scanScreen("icon"))
        assertEquals(Color.rgb(255, 196, 37), drawScreen().run { getPixel(width / 2 - 20, height / 2) })
        compose.runOnUiThread { WearableActivityController.current.enterAmbient() }
        assertEquals("1234567890", scanScreen("icon-ambient"))
    }

    @Test
    fun `a broken icon still shows the code`() {
        phoneSends(CodeEntry("Pass", "1234567890", 0, "not an image!"))
        waitForCode("Pass")
        assertEquals("1234567890", scanScreen("broken-icon"))
    }

    @Test
    fun `content too long for a QR code shows a message instead of crashing`() {
        phoneSends(CodeEntry("Essay", "a".repeat(3_000)))
        waitForText("too long")
    }

    private fun icon(): String {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(255, 196, 37))
        val paint = android.graphics.Paint().apply { color = Color.BLUE }
        android.graphics.Canvas(bitmap).drawCircle(48f, 48f, 16f, paint)
        val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    // Destroys the service right after delivery, as Play services does
    private fun phoneSends(vararg codes: CodeEntry) {
        val payload = DataMap().apply {
            putString(SyncContract.KEY_CODES, SyncContract.encode(codes.toList()))
        }
        val item = mockk<DataItem> {
            every { uri } returns Uri.parse("wear://phone${SyncContract.DATA_PATH}")
            every { data } returns payload.toByteArray()
            every { assets } returns emptyMap()
        }
        every { item.freeze() } returns item
        val event = mockk<DataEvent> {
            every { type } returns DataEvent.TYPE_CHANGED
            every { dataItem } returns item
        }
        val events = mockk<DataEventBuffer> {
            every { iterator() } answers { mutableListOf(event).iterator() }
        }
        val service = Robolectric.buildService(QrCodeSyncService::class.java).create()
        service.get().onDataChanged(events)
        service.destroy()
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        runCatching { compose.onNodeWithText(text, substring = true).assertIsDisplayed() }.isSuccess
    }

    private fun waitForCode(name: String) {
        compose.waitUntil(5_000) {
            runCatching {
                compose.onNodeWithContentDescription("QR code for $name").assertIsDisplayed()
            }.isSuccess
        }
        compose.waitForIdle()
    }

    private fun scanScreen(label: String): String {
        val screen = drawScreen()
        maskToRoundDisplay(screen)
        File("build/reports/watch-screens").apply { mkdirs() }.resolve("$label.png").outputStream().use {
            screen.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val pixels = IntArray(screen.width * screen.height)
        screen.getPixels(pixels, 0, screen.width, 0, 0, screen.width, screen.height)
        val source = RGBLuminanceSource(screen.width, screen.height, pixels)
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    }

    private fun drawScreen(): Bitmap {
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
        }
        return bitmap
    }

    private fun maskToRoundDisplay(bitmap: Bitmap) {
        val radius = bitmap.width / 2.0
        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                if (hypot(x + 0.5 - radius, y + 0.5 - radius) > radius) bitmap.setPixel(x, y, Color.BLACK)
            }
        }
    }
}
