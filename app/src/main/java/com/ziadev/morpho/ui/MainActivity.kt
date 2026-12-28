package com.ziadev.morpho.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        // The language chosen in settings, applied before anything is inflated.
        super.attachBaseContext(com.ziadev.morpho.core.Prefs.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MorphoTheme {
                // The wordmark on spruce, then the app. Nothing under the name.
                var splash by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    delay(600)
                    splash = false
                }
                if (splash) SplashScreen() else MorphoApp()
            }
        }
    }
}
