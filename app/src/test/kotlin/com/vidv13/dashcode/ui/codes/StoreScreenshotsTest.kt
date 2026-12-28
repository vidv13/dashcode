package com.vidv13.dashcode.ui.codes

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.vidv13.dashcode.data.local.QrCode
import com.vidv13.dashcode.ui.theme.DashCodeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the Play listing images. Copy them from build/reports/store-screenshots to play/wear-screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, qualifiers = "w228dp-h228dp-small-notlong-round-watch-xhdpi")
class StoreScreenshotsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `renders one screenshot per sample code`() {
        val codes = listOf(
            QrCode(id = 1, name = "Gym", content = "https://example.com/member/12345"),
            QrCode(id = 2, name = "Guest WiFi", content = "WIFI:T:WPA;S:Guest;P:example-password;;"),
            QrCode(id = 3, name = "Library", content = "2900012345678")
        )
        compose.setContent { DashCodeTheme { CodesScreen(codes) } }
        codes.forEachIndexed { index, code ->
            if (index > 0) compose.onRoot().performTouchInput { swipeLeft() }
            compose.waitForIdle()
            compose.onNodeWithContentDescription("QR code for ${code.name}").assertIsDisplayed()
            save("${index + 1}.png")
        }
    }

    private fun save(name: String) = compose.runOnUiThread {
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        assertEquals("Play needs square Wear OS screenshots", bitmap.width, bitmap.height)
        bitmap.setHasAlpha(false)
        File("build/reports/store-screenshots").apply { mkdirs() }.resolve(name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
