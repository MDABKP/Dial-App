package com.mydialer.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.telephony.TelephonyManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mydialer.app.data.AppSettings
import com.mydialer.app.ui.DialerApp
import com.mydialer.app.ui.DialerTheme
import com.mydialer.app.ui.isDarkTheme
import com.mydialer.app.util.PhoneUtils
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val vm: DialerViewModel by viewModels()
    private var pendingDial by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = AppSettings.get(this)
        enableEdgeToEdge()

        val simCountry = getSystemService(TelephonyManager::class.java)
            ?.simCountryIso?.uppercase(Locale.ROOT)
        if (!simCountry.isNullOrBlank()) PhoneUtils.region = simCountry

        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            // The status/navigation bar icons must follow the app theme, not just the system theme
            val dark = isDarkTheme(settings.theme)
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            DialerTheme(themeMode = settings.theme) {
                DialerApp(
                    vm = vm,
                    pendingDial = pendingDial,
                    onPendingConsumed = { pendingDial = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** tel: links from other apps open the dial pad pre-filled (we never auto-dial from here). */
    private fun handleIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "tel" &&
            (intent.action == Intent.ACTION_DIAL || intent.action == Intent.ACTION_VIEW)
        ) {
            pendingDial = data.schemeSpecificPart
        }
    }
}
