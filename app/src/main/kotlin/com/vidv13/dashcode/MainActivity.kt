package com.vidv13.dashcode

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vidv13.dashcode.ui.codes.CodesRoute
import com.vidv13.dashcode.ui.theme.DashCodeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DashCodeTheme {
                CodesRoute()
            }
        }
    }
}
