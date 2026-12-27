package com.themarkkbrandoncollective.flipzy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.themarkkbrandoncollective.flipzy.ui.FlipzyApp
import com.themarkkbrandoncollective.flipzy.ui.theme.FlipzyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            FlipzyTheme {
                FlipzyApp()
            }
        }
    }
}
