package com.ziadev.morpho.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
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
        // The system splash: the icon on the brand field. Installed before the content is
        // set so it is on screen from the first frame, and it hands over to the app theme
        // on its own once our first frame is drawn.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // The custom splash only belongs to a cold start. A recreate - a language change,
        // for instance - goes straight to the app instead of flashing the name again.
        val coldStart = savedInstanceState == null

        setContent {
            MorphoTheme {
                // The wordmark on spruce, then the app. Nothing under the name.
                var splash by remember { mutableStateOf(coldStart) }
                // The splash is spruce, so the system bar icons go light for it and back
                // to dark once the app's own light surface is underneath.
                LaunchedEffect(splash) {
                    WindowCompat.getInsetsController(window, window.decorView)
                        .isAppearanceLightStatusBars = !splash
                    WindowCompat.getInsetsController(window, window.decorView)
                        .isAppearanceLightNavigationBars = !splash
                }
                LaunchedEffect(Unit) {
                    if (coldStart) {
                        delay(600)
                        splash = false
                    }
                }
                if (splash) SplashScreen() else MorphoApp()
            }
        }
    }
}
