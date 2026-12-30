package com.vidv13.dashcode.mobile

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vidv13.dashcode.mobile.ui.QrCodeListScreen
import com.vidv13.dashcode.mobile.ui.theme.DashCodeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The header is dark in both themes, so the status bar icons are always light
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            DashCodeTheme {
                QrCodeListScreen()
            }
        }
    }
}
