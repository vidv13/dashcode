package com.vidv13.dashcode.mobile

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.vidv13.dashcode.mobile.data.PhoneQrCodeStore
import com.vidv13.dashcode.mobile.sync.SyncResult
import com.vidv13.dashcode.mobile.sync.WatchSync
import com.vidv13.dashcode.mobile.ui.QrCodeListScreen
import com.vidv13.dashcode.mobile.ui.QrCodeViewModel
import com.vidv13.dashcode.shared.CodeEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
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
    private lateinit var viewModel: QrCodeViewModel

    @Before
    fun setUp() {
        runBlocking { store.update { emptyList() } }
        viewModel = QrCodeViewModel(store, watch)
        compose.setContent {
            MaterialTheme { QrCodeListScreen(viewModel = viewModel) }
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
    fun `content too long for a QR code cannot be added`() {
        fillDialog("Essay", "a".repeat(3_000))
        compose.onNodeWithText("Too long for a QR code").assertExists()
        compose.onNodeWithText("Add").assertIsNotEnabled()
    }

    private fun fillDialog(name: String, content: String) {
        compose.onNodeWithContentDescription("Add QR code").performClick()
        compose.onNode(hasSetTextAction() and hasText("Name", substring = true)).performTextInput(name)
        compose.onNode(hasSetTextAction() and hasText("QR content", substring = true)).performTextInput(content)
    }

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
