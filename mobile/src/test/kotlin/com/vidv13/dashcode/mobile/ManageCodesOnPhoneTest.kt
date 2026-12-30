package com.vidv13.dashcode.mobile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.vidv13.dashcode.mobile.data.PhoneQrCodeStore
import com.vidv13.dashcode.mobile.scan.DeviceQrSource
import com.vidv13.dashcode.mobile.scan.QrResult
import com.vidv13.dashcode.mobile.scan.QrSource
import com.vidv13.dashcode.mobile.sync.SyncResult
import com.vidv13.dashcode.mobile.sync.WatchSync
import com.vidv13.dashcode.mobile.ui.QrCodeListScreen
import com.vidv13.dashcode.mobile.ui.QrCodeViewModel
import com.vidv13.dashcode.mobile.ui.theme.DashCodeTheme
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.QrEncoder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, qualifiers = "w390dp-h844dp-xhdpi")
class ManageCodesOnPhoneTest {

    private class FakeWatch : WatchSync {
        val received = CopyOnWriteArrayList<List<CodeEntry>>()
        var result = SyncResult.Sent
        override suspend fun send(codes: List<CodeEntry>): SyncResult {
            received += codes
            return result
        }
    }

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val watch = FakeWatch()
    private val store = PhoneQrCodeStore(ApplicationProvider.getApplicationContext())
    private val realSource = DeviceQrSource(ApplicationProvider.getApplicationContext())
    private var cameraResult: QrResult = QrResult.Cancelled
    private val qrSource = object : QrSource by realSource {
        override suspend fun fromCamera() = cameraResult
    }
    private lateinit var viewModel: QrCodeViewModel

    @Before
    fun setUp() {
        runBlocking { store.update { emptyList() } }
        viewModel = QrCodeViewModel(store, watch, qrSource)
        compose.setContent {
            DashCodeTheme { QrCodeListScreen(viewModel = viewModel) }
        }
    }

    @Test
    fun `adding a code saves it and sends it to the watch`() {
        addThroughDialog("Gym", " gym-1 ")
        val expected = listOf(CodeEntry("Gym", "gym-1", 0))
        waitForWatchToHave(expected)
        assertEquals(expected, runBlocking { store.codes.first() })
        waitForText("Gym")
    }

    @Test
    fun `adding the same code twice does not crash the list`() {
        addThroughDialog("Gym", "gym-1")
        waitForText("gym-1")
        addThroughDialog("Gym", "gym-1")
        waitForWatchToHave(listOf(CodeEntry("Gym", "gym-1", 0), CodeEntry("Gym", "gym-1", 1)))
        compose.waitForIdle()
    }

    @Test
    fun `reordering then adding keeps the list order on the watch`() {
        viewModel.addCode("A", "a")
        viewModel.addCode("B", "b")
        viewModel.reorderCodes(1, 0)
        viewModel.addCode("C", "c")
        waitForWatchToHave(listOf(CodeEntry("B", "b", 0), CodeEntry("A", "a", 1), CodeEntry("C", "c", 2)))
    }

    @Test
    fun `deleting a code removes it from the watch`() {
        addThroughDialog("Gym", "gym-1")
        waitForText("gym-1")
        compose.onNodeWithText("gym-1").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        waitForWatchToHave(emptyList())
    }

    @Test
    fun `sync button says when the watch app is missing`() {
        watch.result = SyncResult.WatchAppMissing
        compose.onNodeWithContentDescription("Sync to watch").performClick()
        waitForText("DashCode isn't installed on your watch yet")
    }

    @Test
    fun `a code scanned with the camera is sent to the watch unchanged`() {
        cameraResult = QrResult.Found("ticket-42 ")
        openDialog()
        compose.onNodeWithText("Scan with camera").performClick()
        waitForText("ticket-42 ")
        enterName("Ticket")
        compose.onNodeWithText("Add").performClick()
        waitForWatchToHave(listOf(CodeEntry("Ticket", "ticket-42 ", 0, scanned = true)))
    }

    @Test
    fun `cancelling or failing a scan keeps the dialog and what was typed`() {
        fillDialog("Gym", "gym-1")
        compose.onNodeWithText("Scan with camera").performClick()
        waitForText("gym-1")
        cameraResult = QrResult.Failed("Scanner problem")
        compose.onNodeWithText("Scan with camera").performClick()
        waitForText("Scanner problem")
        waitForText("gym-1")
    }

    @Test
    fun `a QR code inside a photo is read and sent to the watch`() {
        val content = "https://example.com/pass?id=ABC-123&t=9"
        openDialog()
        viewModel.readImage(photoOf(content))
        waitForText(content)
        enterName("Pass")
        compose.onNodeWithText("Add").performClick()
        waitForWatchToHave(listOf(CodeEntry("Pass", content, 0, scanned = true)))
    }

    @Test
    fun `a white on transparent or dark mode code is read`() {
        openDialog()
        viewModel.readImage(photoOf("inverted", dark = Color.WHITE, light = Color.BLACK))
        waitForText("inverted")
        viewModel.readImage(photoOf("see-through", light = Color.TRANSPARENT, background = Color.TRANSPARENT))
        waitForText("see-through")
    }

    @Test
    fun `the icon in the middle of a code is kept, or removed on request`() {
        openDialog()
        viewModel.readImage(photoOf("1234567890", icon = Color.rgb(255, 196, 37)))
        waitForText("1234567890")
        val icon = viewModel.draft.value!!.icon!!
        val bytes = Base64.getDecoder().decode(icon)
        val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(96, image.width)
        assertEquals(96, image.height)
        val center = image.getPixel(20, 48)
        assertTrue(Color.red(center) > 240 && Color.blue(center) < 60)

        enterName("Pass")
        compose.onNodeWithText("Add").performClick()
        waitForWatchToHave(listOf(CodeEntry("Pass", "1234567890", 0, icon, scanned = true)))

        openDialog()
        viewModel.readImage(photoOf("1234567890", icon = Color.rgb(255, 196, 37)))
        waitForText("1234567890")
        viewModel.removeDraftIcon()
        assertNull(viewModel.draft.value!!.icon)
    }

    @Test
    fun `a code without an icon does not get one`() {
        openDialog()
        listOf(
            "1234567890",
            "https://example.com/pass?id=ABC-123&t=9",
            "WIFI:T:WPA;S:Cafe Reseau;P:a-long-password-0123456789;;"
        ).forEach { content ->
            viewModel.readImage(photoOf(content))
            waitForText(content)
            assertNull(viewModel.draft.value!!.icon)
        }
    }

    @Test
    fun `an image without a QR code explains the problem`() {
        openDialog()
        viewModel.readImage(photoOf(null))
        waitForText("No QR code found in that image")
        viewModel.readImage(Uri.parse("file:///missing.png"))
        waitForText("Couldn't open that image")
    }

    @Test
    fun `dragging the handle moves a code and the watch gets the new order`() {
        listOf("First", "Second", "Third").forEach { viewModel.addCode(it, it.lowercase()) }
        waitForText("Third")
        val rowHeight = compose.onAllNodesWithContentDescription("Drag to reorder", useUnmergedTree = true).run {
            this[1].fetchSemanticsNode().positionInRoot.y - this[0].fetchSemanticsNode().positionInRoot.y
        }
        compose.onAllNodesWithContentDescription("Drag to reorder", useUnmergedTree = true)[0].performTouchInput {
            down(center)
            advanceEventTime(800)
            repeat(10) { moveBy(Offset(0f, rowHeight * 0.21f)) }
            up()
        }
        waitForWatchToHave(
            listOf(CodeEntry("Second", "second", 0), CodeEntry("Third", "third", 1), CodeEntry("First", "first", 2))
        )
        compose.onNodeWithText("Delete \"First\"?").assertDoesNotExist()
    }

    @Test
    fun `a typed code can be renamed and its content changed`() {
        addThroughDialog("Gym", "gym-1")
        waitForWatchToHave(listOf(CodeEntry("Gym", "gym-1", 0)))
        waitForText("gym-1")
        compose.onNodeWithText("gym-1").performClick()
        waitForText("Edit QR code")
        compose.onNodeWithText("Scan with camera").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText("Gym")).performTextReplacement("New gym")
        compose.onNode(hasSetTextAction() and hasText("gym-1")).performTextReplacement("gym-2")
        compose.onNodeWithText("Save").performClick()
        waitForWatchToHave(listOf(CodeEntry("New gym", "gym-2", 0)))
    }

    @Test
    fun `a scanned code can only be renamed, and only the chosen copy changes`() {
        cameraResult = QrResult.Found("ticket-42 ", "aWNvbg==")
        repeat(2) {
            viewModel.startDraft()
            viewModel.scanWithCamera()
            compose.waitForIdle()
            viewModel.setDraftName("Ticket")
            viewModel.saveDraft()
            compose.waitForIdle()
        }
        val copy = CodeEntry("Ticket", "ticket-42 ", 0, "aWNvbg==", scanned = true)
        waitForWatchToHave(listOf(copy, copy.copy(sortOrder = 1)))
        compose.waitForIdle()
        compose.onAllNodesWithText("Ticket")[1].performClick()
        waitForText("Scanned codes keep their original content")
        compose.onNode(hasText("ticket-42 ") and hasText("QR content")).assertIsNotEnabled()
        compose.onNode(hasSetTextAction() and hasText("Ticket")).performTextReplacement("Concert")
        compose.onNodeWithText("Save").performClick()
        waitForWatchToHave(listOf(copy, copy.copy(name = "Concert", sortOrder = 1)))
    }

    @Test
    fun `content too long for a QR code cannot be added`() {
        fillDialog("Essay", "a".repeat(3_000))
        compose.onNodeWithText("Too long for a QR code").assertExists()
        compose.onNodeWithText("Add").assertIsNotEnabled()
    }

    @Test
    fun `the list describes codes in plain words and hides the WiFi password`() {
        viewModel.addCode("Home", "WIFI:T:WPA;S:Our house;P:secret-password;;")
        viewModel.addCode("Site", "https://example.com/work")
        waitForText("Network: Our house")
        waitForText("example.com/work")
        compose.onNodeWithText("secret-password", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("WiFi").assertIsDisplayed()
        compose.onNodeWithContentDescription("URL").assertIsDisplayed()
    }

    @Test
    fun `the QR code is previewed while typing, and not when it cannot be made`() {
        openDialog()
        waitForText("Your code appears here as you scan or type")
        enterContent("gym-1")
        waitForPreview()
        compose.onNodeWithText("Your code appears here as you scan or type").assertDoesNotExist()
        viewModel.setDraftContent("a".repeat(3_000))
        compose.waitUntil(5_000) { !preview().exists() }
        compose.onNodeWithText("Too long for a QR code").assertExists()
    }

    @Test
    fun `the previewed code reads back as its content, with its icon in the middle`() {
        val content = "https://example.com/pass?id=ABC-123&t=9"
        openDialog()
        viewModel.readImage(photoOf(content, icon = Color.rgb(255, 196, 37)))
        waitForPreview()
        compose.onNodeWithText("Remove icon").assertIsDisplayed()
        val picture = pictureOfPreview()
        val beside = picture.getPixel((picture.width * 0.45f).toInt(), picture.height / 2)
        assertTrue(Color.red(beside) > 240 && Color.blue(beside) < 90)
        val framed = Bitmap.createBitmap(picture.width + 80, picture.height + 80, Bitmap.Config.ARGB_8888)
        Canvas(framed).apply {
            drawColor(Color.WHITE)
            drawBitmap(picture, 40f, 40f, null)
        }
        val file = File.createTempFile("preview", ".png")
        file.outputStream().use { framed.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals(content, (runBlocking { realSource.fromImage(Uri.fromFile(file)) } as QrResult.Found).content)

        compose.onNodeWithText("Remove icon").performClick()
        assertNull(viewModel.draft.value!!.icon)
        waitForPreview()
    }

    @Test
    fun `cancel closes the sheet without saving`() {
        fillDialog("Gym", "gym-1")
        compose.onNodeWithContentDescription("Cancel").performClick()
        waitForText("No codes yet")
        compose.onNodeWithText("Scan with camera").assertDoesNotExist()
        assertTrue(watch.received.isEmpty())
    }

    @Test
    fun `swiping the sheet away only works while nothing was entered`() {
        fillDialog("Gym", "gym-1")
        compose.onNodeWithText("Add QR code").performTouchInput { swipeDown(endY = bottom + 1_500f) }
        compose.waitForIdle()
        compose.onNodeWithText("Add QR code").assertIsDisplayed()
        assertEquals("gym-1", viewModel.draft.value?.content)

        viewModel.setDraftName("")
        viewModel.setDraftContent("")
        compose.waitForIdle()
        compose.onNodeWithText("Add QR code").performTouchInput { swipeDown(endY = bottom + 1_500f) }
        compose.waitUntil(5_000) { viewModel.draft.value == null }
    }

    @Test
    fun `the back button closes the sheet`() {
        openDialog()
        waitForText("Scan with camera")
        compose.runOnUiThread { ShadowDialog.getLatestDialog().onBackPressed() }
        compose.waitUntil(5_000) { viewModel.draft.value == null }
    }

    @Test
    fun `deleting the last code brings back the empty screen`() {
        waitForText("No codes yet")
        viewModel.addCode("Gym", "gym-1")
        waitForText("gym-1")
        compose.onNodeWithText("No codes yet").assertDoesNotExist()
        viewModel.deleteCode(CodeEntry("Gym", "gym-1", 0))
        waitForText("No codes yet")
    }

    @Test
    fun `scrolling a long list shrinks the header and reaches the last code`() {
        repeat(12) { viewModel.addCode("Code $it", "content-$it") }
        waitForWatchToHave(List(12) { CodeEntry("Code $it", "content-$it", it) })
        waitForText("content-0")
        val list = compose.onNode(hasScrollToIndexAction())
        val top = list.fetchSemanticsNode().boundsInRoot.top
        repeat(6) { list.performTouchInput { swipeUp() } }
        waitForText("content-11")
        assertTrue(list.fetchSemanticsNode().boundsInRoot.top < top)
        compose.onNodeWithContentDescription("Sync to watch").assertIsDisplayed()
    }

    private fun photoOf(
        content: String?,
        dark: Int = Color.BLACK,
        light: Int = Color.WHITE,
        background: Int = Color.LTGRAY,
        icon: Int? = null
    ): Uri {
        val photo = Bitmap.createBitmap(3000, 4000, Bitmap.Config.ARGB_8888).apply { eraseColor(background) }
        val matrix = content?.let { QrEncoder.encode(it)!! }
        if (matrix != null) {
            val module = 30f
            val canvas = Canvas(photo)
            canvas.rotate(7f, 1500f, 2000f)
            val paint = Paint().apply { color = light }
            val left = 900f
            val top = 1400f
            val size = matrix.width * module
            canvas.drawRect(
                left - 4 * module,
                top - 4 * module,
                left + size + 4 * module,
                top + size + 4 * module,
                paint
            )
            paint.color = dark
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    if (matrix[x, y]) {
                        val px = left + x * module
                        val py = top + y * module
                        canvas.drawRect(px, py, px + module, py + module, paint)
                    }
                }
            }
        }
        if (matrix != null && icon != null) {
            val canvas = Canvas(photo)
            canvas.rotate(7f, 1500f, 2000f)
            val middle = matrix.width * 15f
            canvas.drawRect(
                825f + middle,
                1325f + middle,
                975f + middle,
                1475f + middle,
                Paint().apply {
                    color = icon
                }
            )
            canvas.drawCircle(900f + middle, 1400f + middle, 30f, Paint().apply { color = Color.BLUE })
        }
        val file = File.createTempFile("photo", ".png")
        file.outputStream().use { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    private fun openDialog() {
        val firstCode = compose.onNodeWithText("Add your first code")
        val anotherCode = compose.onNodeWithContentDescription("Add QR code")
        compose.waitUntil(5_000) { firstCode.exists() || anotherCode.exists() }
        if (firstCode.exists()) firstCode.performScrollTo().performClick() else anotherCode.performClick()
    }

    private fun SemanticsNodeInteraction.exists() = runCatching { assertExists() }.isSuccess

    private fun enterName(name: String) =
        compose.onNode(hasSetTextAction() and hasText("Name", substring = true)).performTextInput(name)

    private fun fillDialog(name: String, content: String) {
        openDialog()
        enterName(name)
        enterContent(content)
    }

    private fun enterContent(content: String) =
        compose.onNode(hasSetTextAction() and hasText("QR content", substring = true)).performTextInput(content)

    private fun preview() = compose.onNodeWithContentDescription("Preview of the QR code")

    // captureToImage never finishes for windows other than the activity's
    private fun pictureOfPreview(): Bitmap = compose.runOnIdle {
        val window = ShadowDialog.getLatestDialog().window!!.decorView
        val drawn = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        window.draw(Canvas(drawn))
        drawn
    }.let { drawn ->
        val area = preview().fetchSemanticsNode().boundsInWindow
        Bitmap.createBitmap(
            drawn,
            area.left.toInt(),
            area.top.toInt(),
            area.width.toInt(),
            area.height.toInt()
        )
    }

    private fun waitForPreview() = compose.waitUntil(5_000) { preview().exists() }

    private fun addThroughDialog(name: String, content: String) {
        fillDialog(name, content)
        compose.onNodeWithText("Add").performClick()
    }

    private fun waitForWatchToHave(codes: List<CodeEntry>) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        watch.received.lastOrNull() == codes
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isSuccess
    }
}
