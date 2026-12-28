package com.vidv13.dashcode.mobile

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.vidv13.dashcode.mobile.data.PhoneQrCodeStore
import com.vidv13.dashcode.mobile.scan.DeviceQrSource
import com.vidv13.dashcode.mobile.sync.SyncResult
import com.vidv13.dashcode.mobile.sync.WatchSync
import com.vidv13.dashcode.mobile.ui.QrCodeListScreen
import com.vidv13.dashcode.mobile.ui.QrCodeViewModel
import com.vidv13.dashcode.shared.CodeEntry
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the phone screen that play/graphics/render.js places in the Play listing images. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, qualifiers = "w360dp-h740dp-xxhdpi")
class StoreScreenshotsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `renders the code list`() {
        val store = PhoneQrCodeStore(ApplicationProvider.getApplicationContext())
        runBlocking {
            store.update {
                listOf(
                    CodeEntry("Gym", "https://example.com/member/12345"),
                    CodeEntry("Guest WiFi", "WIFI:T:WPA;S:Guest;P:example-password;;"),
                    CodeEntry("Library", "2900012345678")
                )
            }
        }
        val viewModel = QrCodeViewModel(
            store,
            object : WatchSync {
                override suspend fun send(codes: List<CodeEntry>) = SyncResult.Sent
            },
            DeviceQrSource(ApplicationProvider.getApplicationContext())
        )
        compose.setContent { MaterialTheme { QrCodeListScreen(viewModel = viewModel) } }
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithText("Library").assertIsDisplayed() }.isSuccess
        }
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            File("build/reports/store-screenshots").apply { mkdirs() }.resolve("phone-list.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
